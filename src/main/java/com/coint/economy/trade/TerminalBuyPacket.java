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
 * Buy one lot. The client only names the opaque {@code lotId} from its own catalog session; the
 * server resolves the real console, validates the tier/price/space and deposits into the buyer's
 * registered console. No coordinates travel over the wire.
 */
public final class TerminalBuyPacket {
    private final BlockPos openedPos;
    private final long lotId;
    private final int quantity;

    public TerminalBuyPacket(BlockPos openedPos, long lotId, int quantity) {
        this.openedPos = openedPos;
        this.lotId = lotId;
        this.quantity = quantity;
    }

    public static void send(BlockPos openedPos, CatalogEntry entry, int quantity) {
        EconomyNetwork.CHANNEL.sendToServer(
                new TerminalBuyPacket(openedPos, entry.lotId(), quantity));
    }

    public static void encode(TerminalBuyPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.openedPos);
        buf.writeVarLong(m.lotId);
        buf.writeVarInt(m.quantity);
    }

    public static TerminalBuyPacket decode(FriendlyByteBuf buf) {
        return new TerminalBuyPacket(buf.readBlockPos(), buf.readVarLong(), buf.readVarInt());
    }

    public static void handle(TerminalBuyPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null || m.quantity <= 0 || m.quantity > 65_536) {
                return;
            }
            if (!PacketGuard.allow(player, "buy", 250L)) {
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

            LotSessions.Ref ref = LotSessions.get(player.getUUID(), m.lotId);
            if (ref == null || ref.buyOrder()) {
                Notices.error(player, "Витрина устарела — обнови её.");
                S2COpenTerminalPacket.refresh(player, openedConsole);
                return;
            }

            ServerLevel sellerLevel = player.getServer() == null ? null
                    : player.getServer().getLevel(
                    ResourceKey.create(Registries.DIMENSION, ref.dimension()));
            if (sellerLevel == null) {
                Notices.error(player, "Измерение продавца недоступно.");
                return;
            }
            BlockEntity seller = sellerLevel.getBlockEntity(ref.pos());
            if (!(seller instanceof ExchangerBlockEntity sellerConsole)) {
                Notices.error(player, "Терминал продавца офлайн.");
                return;
            }

            sellerConsole.buy(player, resolveBuyerConsole(player), ref.index(), m.quantity);
            S2COpenTerminalPacket.refresh(player, openedConsole);
        });
        c.setPacketHandled(true);
    }

    /** The buyer's own console: the only legal deposit target of a ME→ME trade. */
    private static ExchangerBlockEntity resolveBuyerConsole(ServerPlayer player) {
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
