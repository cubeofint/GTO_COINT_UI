package com.coint.economy.trade;

import com.coint.economy.network.EconomyNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Owner actions on a console's buy orders (скупка): publish a want-to-buy order, update it, or
 * cancel it. The item is only a reference — nothing is moved out of the inventory or the ME.
 *
 * <p>Quantity is the hard cap of the order: sellers can never fill more than the owner asked for.
 * Price and tier are validated server-side, and the tier is always raised to the item's own era,
 * so a stone-age item cannot be requested below its era.</p>
 */
public final class TerminalBuyOrderPacket {
    public static final int ADD = 0;
    public static final int UPDATE = 1;
    public static final int REMOVE = 2;

    private final BlockPos pos;
    private final int action;
    private final int index;
    private final long price;
    private final int quantity;
    private final String tier;
    private final ItemStack item;

    public TerminalBuyOrderPacket(BlockPos pos, int action, int index, long price, int quantity,
                                  String tier, ItemStack item) {
        this.pos = pos;
        this.action = action;
        this.index = index;
        this.price = price;
        this.quantity = quantity;
        this.tier = tier == null ? "" : tier;
        this.item = item == null ? ItemStack.EMPTY : item.copyWithCount(1);
    }

    public static void add(BlockPos pos, ItemStack item, long price, String tier, int quantity) {
        send(new TerminalBuyOrderPacket(pos, ADD, -1, price, quantity, tier, item));
    }

    public static void update(BlockPos pos, int index, long price, String tier, int quantity,
                              ItemStack item) {
        send(new TerminalBuyOrderPacket(pos, UPDATE, index, price, quantity, tier, item));
    }

    public static void remove(BlockPos pos, int index, ItemStack item) {
        send(new TerminalBuyOrderPacket(pos, REMOVE, index, 0L, 0, "", item));
    }

    private static void send(TerminalBuyOrderPacket packet) {
        EconomyNetwork.CHANNEL.sendToServer(packet);
    }

    public static void encode(TerminalBuyOrderPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeByte(m.action);
        buf.writeVarInt(Math.max(0, m.index));
        buf.writeVarLong(Math.max(0L, m.price));
        buf.writeVarInt(Math.max(0, m.quantity));
        buf.writeUtf(m.tier, 32);
        buf.writeItem(m.item);
    }

    public static TerminalBuyOrderPacket decode(FriendlyByteBuf buf) {
        return new TerminalBuyOrderPacket(buf.readBlockPos(), buf.readByte(), buf.readVarInt(),
                buf.readVarLong(), buf.readVarInt(), buf.readUtf(32), buf.readItem());
    }

    public static void handle(TerminalBuyOrderPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) {
                return;
            }
            if (!PacketGuard.allow(player, "buyorder", 250L)) {
                return;
            }
            if (player.distanceToSqr(m.pos.getX() + 0.5, m.pos.getY() + 0.5,
                    m.pos.getZ() + 0.5) > 64.0D) {
                return;
            }
            BlockEntity be = player.level().getBlockEntity(m.pos);
            if (!(be instanceof ExchangerBlockEntity console) || !console.canEdit(player)) {
                return;
            }

            switch (m.action) {
                case ADD -> {
                    ExchangerBlockEntity.AddResult result = console.addBuy(player, m.item, m.price,
                            m.tier, m.quantity);
                    switch (result) {
                        case OK -> info(player, "Заявка создана: " + m.quantity + " × "
                                + ItemNames.display(m.item));
                        case NO_ME -> fail(player, "Терминал не подключён к МЭ.");
                        case DUPLICATE -> fail(player, "Такая заявка уже есть.");
                        case FULL -> fail(player, "Лимит заявок для твоей эпохи: "
                                + TradeTiers.maxLots(player) + ".");
                        case BAD_PRICE -> fail(player, "Укажи цену больше нуля.");
                        case BAD_QUANTITY -> fail(player, "Укажи количество больше нуля.");
                        case BAD_ITEM -> fail(player, "Некорректный предмет.");
                        case BELOW_MIN_PRICE -> fail(player, TradeText.minPrice(
                                ExchangerBlockEntity.minimumPrice(m.item)));
                        case BLOCKED_ITEM -> fail(player, "Этот предмет нельзя скупать.");
                        default -> fail(player, "Не удалось создать заявку.");
                    }
                }
                case UPDATE -> {
                    int index = resolveIndex(console, m.index, m.item);
                    if (index < 0) {
                        fail(player, "Заявка не найдена — обнови список.");
                    } else {
                        BuyOrder order = console.buy(index);
                        long min = order == null ? 0L
                                : ExchangerBlockEntity.minimumPrice(order.item());
                        if (min > 0L && m.price < min) {
                            fail(player, TradeText.minPrice(min));
                        } else if (console.updateBuy(index, m.price, m.tier, m.quantity)) {
                            info(player, "Заявка обновлена.");
                        } else {
                            fail(player, "Не удалось обновить заявку.");
                        }
                    }
                }
                case REMOVE -> {
                    int index = resolveIndex(console, m.index, m.item);
                    if (index < 0) {
                        fail(player, "Заявка не найдена — обнови список.");
                    } else if (console.removeBuy(index)) {
                        info(player, "Заявка снята.");
                    }
                }
                default -> {
                }
            }
            S2COpenTerminalPacket.refresh(player, console);
        });
        c.setPacketHandled(true);
    }

    /** Index may be stale after a re-publish; fall back to the item identity. */
    private static int resolveIndex(ExchangerBlockEntity console, int index, ItemStack item) {
        BuyOrder byIndex = console.buy(index);
        if (byIndex != null && (item == null || item.isEmpty() || byIndex.sameItem(item))) {
            return index;
        }
        if (item != null && !item.isEmpty()) {
            var orders = console.buys();
            for (int i = 0; i < orders.size(); i++) {
                if (orders.get(i).sameItem(item)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static void info(ServerPlayer player, String message) {
        Notices.info(player, message);
    }

    private static void fail(ServerPlayer player, String message) {
        Notices.error(player, message);
    }
}
