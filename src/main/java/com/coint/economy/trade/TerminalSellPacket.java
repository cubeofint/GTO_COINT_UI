package com.coint.economy.trade;

import com.coint.economy.network.EconomyNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Sell items into someone's buy order (скупка). The client only names the opaque {@code buyId}
 * from its own session; the server resolves the buyer's console, validates the era gate, the
 * buyer's balance for the full amount and both ME networks before moving anything.
 */
public final class TerminalSellPacket {
    private final BlockPos openedPos;
    private final long buyId;
    private final int quantity;

    public TerminalSellPacket(BlockPos openedPos, long buyId, int quantity) {
        this.openedPos = openedPos;
        this.buyId = buyId;
        this.quantity = quantity;
    }

    public static void send(BlockPos openedPos, BuyOrderEntry entry, int quantity) {
        EconomyNetwork.CHANNEL.sendToServer(
                new TerminalSellPacket(openedPos, entry.buyId(), quantity));
    }

    public static void encode(TerminalSellPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.openedPos);
        buf.writeVarLong(m.buyId);
        buf.writeVarInt(m.quantity);
    }

    public static TerminalSellPacket decode(FriendlyByteBuf buf) {
        return new TerminalSellPacket(buf.readBlockPos(), buf.readVarLong(), buf.readVarInt());
    }

    public static void handle(TerminalSellPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null || m.quantity <= 0 || m.quantity > 65_536) {
                return;
            }
            if (!PacketGuard.allow(player, "sell", 250L)) {
                return;
            }
            if (player.distanceToSqr(m.openedPos.getX() + 0.5, m.openedPos.getY() + 0.5,
                    m.openedPos.getZ() + 0.5) > 64.0D) {
                return;
            }
            BlockEntity opened = player.level().getBlockEntity(m.openedPos);
            if (!(opened instanceof ExchangerBlockEntity openedConsole)) {
                return;
            }

            LotSessions.Ref ref = LotSessions.get(player.getUUID(), m.buyId);
            if (ref == null || !ref.buyOrder()) {
                Notices.error(player, "Список заявок устарел — обнови его.");
                S2COpenTerminalPacket.refresh(player, openedConsole);
                return;
            }

            ServerLevel buyerLevel = player.getServer() == null ? null
                    : player.getServer().getLevel(
                    ResourceKey.create(Registries.DIMENSION, ref.dimension()));
            if (buyerLevel == null) {
                Notices.error(player, "Измерение скупщика недоступно.");
                return;
            }
            BlockEntity buyer = buyerLevel.getBlockEntity(ref.pos());
            if (!(buyer instanceof ExchangerBlockEntity buyerConsole)) {
                Notices.error(player, "Терминал скупщика офлайн.");
                return;
            }

            int index = resolveIndex(buyerConsole, ref);
            if (index < 0) {
                Notices.error(player, "Заявка изменилась — обнови список.");
                S2COpenTerminalPacket.refresh(player, openedConsole);
                return;
            }

            buyerConsole.sellTo(player, ownConsole(player), index, m.quantity);
            S2COpenTerminalPacket.refresh(player, openedConsole);
        });
        c.setPacketHandled(true);
    }

    private static int resolveIndex(ExchangerBlockEntity console, LotSessions.Ref ref) {
        BuyOrder byIndex = console.buy(ref.index());
        if (byIndex != null && byIndex.sameItem(ref.item())) {
            return ref.index();
        }
        var orders = console.buys();
        for (int i = 0; i < orders.size(); i++) {
            if (orders.get(i).sameItem(ref.item())) {
                return i;
            }
        }
        return -1;
    }

    /** The seller's own console — the only legal source of a ME→ME sale. */
    private static ExchangerBlockEntity ownConsole(ServerPlayer player) {
        if (player.getServer() == null) {
            return null;
        }
        ConsoleRegistry.Entry entry = ConsoleRegistry.get(player.serverLevel())
                .consoleOf(player.getUUID());
        if (entry == null) {
            return null;
        }
        ServerLevel level = player.getServer().getLevel(
                ResourceKey.create(Registries.DIMENSION, entry.dimension()));
        if (level == null || !level.hasChunkAt(entry.pos())) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(entry.pos());
        return be instanceof ExchangerBlockEntity console && console.canEdit(player) ? console : null;
    }
}
