package com.coint.economy.trade;

import com.coint.economy.network.EconomyNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Owner actions on a console's lots: publish an item that is already in the ME network, update
 * its price/tier/limit, remove it, or cycle the tier.
 *
 * <p>Items are validated against the owner's live ME stock — a lot can never be created for
 * something the network does not hold. The block itself never receives the stack.</p>
 */
public final class TerminalOfferPacket {
    public static final int ADD = 0;
    public static final int REMOVE = 1;
    public static final int UPDATE = 2;
    public static final int CYCLE_TIER = 3;
    public static final int REFRESH = 4;

    private final BlockPos pos;
    private final int action;
    private final int index;
    private final long price;
    private final int limit;
    private final int source;
    private final String tier;
    private final ItemStack item;

    public TerminalOfferPacket(BlockPos pos, int action, int index, long price, int limit,
                               int source, String tier, ItemStack item) {
        this.pos = pos;
        this.action = action;
        this.index = index;
        this.price = price;
        this.limit = limit;
        this.source = source;
        this.tier = tier == null ? "" : tier;
        this.item = item == null ? ItemStack.EMPTY : item.copyWithCount(1);
    }

    /** {@code source}: 0 = the item already sits in the ME network, 1 = move it from the inventory. */
    public static void add(BlockPos pos, ItemStack item, long price, String tier, int limit,
                           int source) {
        send(new TerminalOfferPacket(pos, ADD, -1, price, limit, source, tier, item));
    }

    public static void remove(BlockPos pos, int index, ItemStack item) {
        send(new TerminalOfferPacket(pos, REMOVE, index, 0L, 0, 0, "", item));
    }

    public static void update(BlockPos pos, int index, long price, String tier, int limit,
                              ItemStack item) {
        send(new TerminalOfferPacket(pos, UPDATE, index, price, limit, 0, tier, item));
    }

    public static void cycleTier(BlockPos pos, int index, int direction, ItemStack item) {
        send(new TerminalOfferPacket(pos, CYCLE_TIER, index, 0L, 0, 0,
                direction < 0 ? "-" : "+", item));
    }

    public static void refresh(BlockPos pos) {
        send(new TerminalOfferPacket(pos, REFRESH, -1, 0L, 0, 0, "", ItemStack.EMPTY));
    }

    private static void send(TerminalOfferPacket packet) {
        EconomyNetwork.CHANNEL.sendToServer(packet);
    }

    public static void encode(TerminalOfferPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeByte(m.action);
        buf.writeVarInt(Math.max(0, m.index));
        buf.writeVarLong(Math.max(0L, m.price));
        buf.writeVarInt(Math.max(0, m.limit));
        buf.writeByte(m.source);
        buf.writeUtf(m.tier, 32);
        buf.writeItem(m.item);
    }

    public static TerminalOfferPacket decode(FriendlyByteBuf buf) {
        return new TerminalOfferPacket(buf.readBlockPos(), buf.readByte(), buf.readVarInt(),
                buf.readVarLong(), buf.readVarInt(), buf.readByte(), buf.readUtf(32),
                buf.readItem());
    }

    public static void handle(TerminalOfferPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) {
                return;
            }
            long cooldown = m.action == REFRESH ? 500L : 250L;
            if (!PacketGuard.allow(player, "offer", cooldown)) {
                return;
            }
            if (player.distanceToSqr(m.pos.getX() + 0.5, m.pos.getY() + 0.5,
                    m.pos.getZ() + 0.5) > 64.0D) {
                return;
            }
            BlockEntity be = player.level().getBlockEntity(m.pos);
            if (!(be instanceof ExchangerBlockEntity console)) {
                return;
            }
            if (m.action == REFRESH) {
                S2COpenTerminalPacket.refresh(player, console);
                return;
            }
            if (!console.canEdit(player)) {
                return;
            }

            switch (m.action) {
                case ADD -> {
                    boolean fromInventory = m.source == 1;
                    ExchangerBlockEntity.AddResult result = fromInventory
                            ? console.addOfferFromInventory(player, m.item, m.price, m.tier, m.limit)
                            : console.addOffer(player, m.item, m.price, m.tier, m.limit);
                    switch (result) {
                        case OK -> info(player, "Лот опубликован: "
                                + ItemNames.display(m.item));
                        case NO_ME -> fail(player, "Терминал не подключён к МЭ.");
                        case NO_STOCK -> fail(player, fromInventory
                                ? "Этого предмета нет в инвентаре."
                                : "Этого предмета нет в твоей МЭ.");
                        case NO_SPACE -> fail(player, "В МЭ нет места под этот стак.");
                        case DUPLICATE -> fail(player, "Этот предмет уже в лотах.");
                        case FULL -> fail(player, "Лимит лотов для твоей эпохи: "
                                + TradeTiers.maxLots(player) + ".");
                        case BAD_PRICE -> fail(player, "Укажи цену больше нуля.");
                        case BAD_QUANTITY -> fail(player, "Укажи количество больше нуля.");
                        case BAD_ITEM -> fail(player, "Некорректный предмет.");
                        case BELOW_MIN_PRICE -> fail(player, TradeText.minPrice(
                                ExchangerBlockEntity.minimumPrice(m.item)));
                        case BLOCKED_ITEM -> fail(player,
                                "Этот предмет нельзя выставлять на продажу.");
                    }
                }
                case REMOVE -> {
                    int index = resolveIndex(console, m.index, m.item);
                    if (index < 0) {
                        fail(player, "Лот не найден — обнови витрину.");
                    } else if (console.removeOffer(index)) {
                        info(player, "Лот снят.");
                    }
                }
                case UPDATE -> {
                    int index = resolveIndex(console, m.index, m.item);
                    if (index < 0) {
                        fail(player, "Лот не найден — обнови витрину.");
                    } else {
                        TradeOffer offer = console.offer(index);
                        long min = offer == null ? 0L
                                : ExchangerBlockEntity.minimumPrice(offer.item());
                        if (min > 0L && m.price < min) {
                            fail(player, TradeText.minPrice(min));
                        } else if (!console.updateOffer(index, m.price, m.tier, m.limit)) {
                            fail(player, "Не удалось обновить лот.");
                        } else {
                            info(player, "Лот обновлён.");
                        }
                    }
                }
                case CYCLE_TIER -> {
                    int index = resolveIndex(console, m.index, m.item);
                    TradeOffer offer = console.offer(index);
                    if (offer == null) {
                        fail(player, "Лот не найден — обнови витрину.");
                    } else {
                        offer.cycleTier("-".equals(m.tier) ? -1 : 1);
                        console.updateOffer(index, offer.price(), offer.tier(), offer.limit());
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
        TradeOffer byIndex = console.offer(index);
        if (byIndex != null && (item == null || item.isEmpty() || byIndex.sameItem(item))) {
            return index;
        }
        if (item != null && !item.isEmpty()) {
            var offers = console.offers();
            for (int i = 0; i < offers.size(); i++) {
                if (offers.get(i).sameItem(item)) {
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
