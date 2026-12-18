package com.coint.economy.network;

import com.coint.economy.CointEconomyMod;
import com.coint.economy.client.ClientEconomyCache;
import com.coint.economy.economy.EconomyManager;
import com.coint.economy.economy.EconomySnapshot;
import com.coint.economy.economy.GluonStore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Forge network channel for the economy mod.
 *
 * <p>Same rules as the other COINT mods: the client never decides anything — every
 * dashboard/action packet is generated server-side after permission checks, and admin
 * screens are opened by the server, not by the client.</p>
 *
 * <ul>
 *   <li>id 0 — S2C local balance</li>
 *   <li>id 1 — S2C open the admin dashboard</li>
 *   <li>id 2 — S2C full dashboard snapshot</li>
 *   <li>id 3 — C2S request a fresh snapshot (permission 2)</li>
 * </ul>
 */
public final class EconomyNetwork {
    private static final String PROTOCOL = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointEconomyMod.MOD_ID, "main"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private EconomyNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(SyncBalancePacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncBalancePacket::encode).decoder(SyncBalancePacket::decode)
                .consumerMainThread(SyncBalancePacket::handle).add();
        CHANNEL.messageBuilder(OpenDashboardPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenDashboardPacket::encode).decoder(OpenDashboardPacket::decode)
                .consumerMainThread(OpenDashboardPacket::handle).add();
        CHANNEL.messageBuilder(EconomySnapshotPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EconomySnapshotPacket::encode).decoder(EconomySnapshotPacket::decode)
                .consumerMainThread(EconomySnapshotPacket::handle).add();
        CHANNEL.messageBuilder(RequestSnapshotPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RequestSnapshotPacket::encode).decoder(RequestSnapshotPacket::decode)
                .consumerMainThread(RequestSnapshotPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.S2COpenTerminalPacket.class, 7, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.S2COpenTerminalPacket::encode)
                .decoder(com.coint.economy.trade.S2COpenTerminalPacket::new)
                .consumerMainThread(com.coint.economy.trade.S2COpenTerminalPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.TerminalBuyPacket.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.coint.economy.trade.TerminalBuyPacket::encode)
                .decoder(com.coint.economy.trade.TerminalBuyPacket::decode)
                .consumerMainThread(com.coint.economy.trade.TerminalBuyPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.TerminalOfferPacket.class, 9, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.coint.economy.trade.TerminalOfferPacket::encode)
                .decoder(com.coint.economy.trade.TerminalOfferPacket::decode)
                .consumerMainThread(com.coint.economy.trade.TerminalOfferPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.TerminalPickPacket.class, 10, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.coint.economy.trade.TerminalPickPacket::encode)
                .decoder(com.coint.economy.trade.TerminalPickPacket::decode)
                .consumerMainThread(com.coint.economy.trade.TerminalPickPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.S2CPickerPacket.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.S2CPickerPacket::encode)
                .decoder(com.coint.economy.trade.S2CPickerPacket::new)
                .consumerMainThread(com.coint.economy.trade.S2CPickerPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.S2CSaleNotificationPacket.class, 12, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.S2CSaleNotificationPacket::encode)
                .decoder(com.coint.economy.trade.S2CSaleNotificationPacket::new)
                .consumerMainThread(com.coint.economy.trade.S2CSaleNotificationPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.S2CBuySoundPacket.class, 13, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.S2CBuySoundPacket::encode)
                .decoder(com.coint.economy.trade.S2CBuySoundPacket::new)
                .consumerMainThread(com.coint.economy.trade.S2CBuySoundPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.TerminalAdminRemovePacket.class, 14, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.coint.economy.trade.TerminalAdminRemovePacket::encode)
                .decoder(com.coint.economy.trade.TerminalAdminRemovePacket::decode)
                .consumerMainThread(com.coint.economy.trade.TerminalAdminRemovePacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.S2CNoticePacket.class, 15, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.S2CNoticePacket::encode)
                .decoder(com.coint.economy.trade.S2CNoticePacket::new)
                .consumerMainThread(com.coint.economy.trade.S2CNoticePacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.S2CPurchasePopupPacket.class, 16, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.S2CPurchasePopupPacket::encode)
                .decoder(com.coint.economy.trade.S2CPurchasePopupPacket::new)
                .consumerMainThread(com.coint.economy.trade.S2CPurchasePopupPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.TerminalBuyOrderPacket.class, 17, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.coint.economy.trade.TerminalBuyOrderPacket::encode)
                .decoder(com.coint.economy.trade.TerminalBuyOrderPacket::decode)
                .consumerMainThread(com.coint.economy.trade.TerminalBuyOrderPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.TerminalSellPacket.class, 18, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.coint.economy.trade.TerminalSellPacket::encode)
                .decoder(com.coint.economy.trade.TerminalSellPacket::decode)
                .consumerMainThread(com.coint.economy.trade.TerminalSellPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.economy.trade.OpenBoardDebugPacket.class, 19, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.economy.trade.OpenBoardDebugPacket::encode)
                .decoder(com.coint.economy.trade.OpenBoardDebugPacket::decode)
                .consumerMainThread(com.coint.economy.trade.OpenBoardDebugPacket::handle).add();
    }

    /** Opens the board placement debugger on the player's client. */
    public static void openBoardDebug(ServerPlayer player) {
        if (player == null) return;
        com.coint.economy.trade.TradeBoardGizmo.Data d = com.coint.economy.trade.TradeBoardGizmo.get();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new com.coint.economy.trade.OpenBoardDebugPacket(
                        d.right, d.front, d.up, d.width, d.height));
    }

    /** Pushes the current gluon balance of one player to their client. */
    public static void syncBalance(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncBalancePacket(GluonStore.balanceOf(player.getUUID())));
    }

    /** Sends the whole dashboard aggregate to one client. */
    public static void pushSnapshot(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new EconomySnapshotPacket(EconomyManager.build(server)));
    }

    /** Snapshot first, then the open packet — the client screen never renders empty data. */
    public static void openDashboard(ServerPlayer player) {
        pushSnapshot(player);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenDashboardPacket());
    }

    // ---- S2C: current balance -------------------------------------------------
    public static final class SyncBalancePacket {
        private final long balance;

        public SyncBalancePacket(long balance) { this.balance = balance; }

        static void encode(SyncBalancePacket m, FriendlyByteBuf buf) { buf.writeLong(m.balance); }
        static SyncBalancePacket decode(FriendlyByteBuf buf) { return new SyncBalancePacket(buf.readLong()); }

        static void handle(SyncBalancePacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            ClientEconomyCache.update(m.balance);
            ctx.get().setPacketHandled(true);
        }
    }

    // ---- S2C: open the admin dashboard ----------------------------------------
    public static final class OpenDashboardPacket {
        public OpenDashboardPacket() {}

        static void encode(OpenDashboardPacket m, FriendlyByteBuf buf) { }
        static OpenDashboardPacket decode(FriendlyByteBuf buf) { return new OpenDashboardPacket(); }

        static void handle(OpenDashboardPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.economy.client.mui.EconomyDashboard.open();
            ctx.get().setPacketHandled(true);
        }
    }

    // ---- S2C: full dashboard snapshot -----------------------------------------
    public static final class EconomySnapshotPacket {
        private final EconomySnapshot snapshot;

        public EconomySnapshotPacket(EconomySnapshot snapshot) { this.snapshot = snapshot; }

        static void encode(EconomySnapshotPacket m, FriendlyByteBuf buf) {
            EconomySnapshot s = m.snapshot;
            buf.writeLong(s.moneySupply());
            buf.writeLong(s.circulating());
            buf.writeLong(s.volume24h());
            buf.writeLong(s.minted24h());
            buf.writeLong(s.burned24h());
            buf.writeLong(s.transferred24h());
            buf.writeVarInt(s.accounts());
            buf.writeVarInt(s.ledgerSize());
            buf.writeLong(s.generatedAt());
            buf.writeDouble(s.supplyTrend());
            buf.writeDouble(s.circulatingTrend());
            buf.writeDouble(s.volumeTrend());
            buf.writeDouble(s.playersTrend());
            buf.writeVarInt(s.priceCount());
            buf.writeUtf(s.priceSource(), 16);

            long[] chart = s.chart();
            buf.writeVarInt(chart.length);
            for (long v : chart) buf.writeLong(v);

            buf.writeVarInt(s.top().size());
            for (EconomySnapshot.TopPlayer p : s.top()) {
                buf.writeUtf(p.name(), 32);
                buf.writeLong(p.balance());
                buf.writeDouble(p.share());
            }

            buf.writeVarInt(s.transactions().size());
            for (EconomySnapshot.Transaction t : s.transactions()) {
                buf.writeUtf(t.type(), 16);
                buf.writeUtf(t.from(), 32);
                buf.writeUtf(t.to(), 32);
                buf.writeLong(t.amount());
                buf.writeUtf(t.reason(), 128);
                buf.writeLong(t.time());
            }

            buf.writeVarInt(s.prices().size());
            for (EconomySnapshot.PriceRow p : s.prices()) {
                buf.writeUtf(p.itemId(), 160);
                buf.writeLong(p.price());
                buf.writeUtf(p.source(), 16);
                buf.writeUtf(p.recipe(), 200);
            }
        }

        static EconomySnapshotPacket decode(FriendlyByteBuf buf) {
            long supply = buf.readLong();
            long circulating = buf.readLong();
            long volume = buf.readLong();
            long minted = buf.readLong();
            long burned = buf.readLong();
            long transferred = buf.readLong();
            int accounts = buf.readVarInt();
            int ledgerSize = buf.readVarInt();
            long generatedAt = buf.readLong();
            double supplyTrend = buf.readDouble();
            double circulatingTrend = buf.readDouble();
            double volumeTrend = buf.readDouble();
            double playersTrend = buf.readDouble();
            int priceCount = buf.readVarInt();
            String priceSource = buf.readUtf(16);

            int chartLen = Math.max(0, Math.min(buf.readVarInt(), EconomySnapshot.CHART_POINTS));
            long[] chart = new long[chartLen];
            for (int i = 0; i < chartLen; i++) chart[i] = buf.readLong();

            int topLen = Math.max(0, Math.min(buf.readVarInt(), 256));
            List<EconomySnapshot.TopPlayer> top = new ArrayList<>(topLen);
            for (int i = 0; i < topLen; i++) {
                top.add(new EconomySnapshot.TopPlayer(buf.readUtf(32), buf.readLong(), buf.readDouble()));
            }

            int txLen = Math.max(0, Math.min(buf.readVarInt(), 256));
            List<EconomySnapshot.Transaction> tx = new ArrayList<>(txLen);
            for (int i = 0; i < txLen; i++) {
                tx.add(new EconomySnapshot.Transaction(buf.readUtf(16), buf.readUtf(32),
                        buf.readUtf(32), buf.readLong(), buf.readUtf(128), buf.readLong()));
            }

            int priceLen = Math.max(0, Math.min(buf.readVarInt(), 512));
            List<EconomySnapshot.PriceRow> prices = new ArrayList<>(priceLen);
            for (int i = 0; i < priceLen; i++) {
                prices.add(new EconomySnapshot.PriceRow(buf.readUtf(160), buf.readLong(),
                        buf.readUtf(16), buf.readUtf(200)));
            }

            return new EconomySnapshotPacket(new EconomySnapshot(supply, circulating, volume,
                    minted, burned, transferred, accounts, ledgerSize, generatedAt,
                    supplyTrend, circulatingTrend, volumeTrend, playersTrend,
                    priceCount, priceSource,
                    chart, top, tx, prices));
        }

        static void handle(EconomySnapshotPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            ClientEconomyCache.setSnapshot(m.snapshot);
            com.coint.economy.client.mui.EconomyFragment.onSnapshotUpdated();
            ctx.get().setPacketHandled(true);
        }
    }

    // ---- C2S: request a fresh snapshot ----------------------------------------
    public static final class RequestSnapshotPacket {
        public RequestSnapshotPacket() {}

        static void encode(RequestSnapshotPacket m, FriendlyByteBuf buf) { }
        static RequestSnapshotPacket decode(FriendlyByteBuf buf) { return new RequestSnapshotPacket(); }

        static void handle(RequestSnapshotPacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer player = c.getSender();
            if (player == null) {
                c.setPacketHandled(true);
                return;
            }
            if (!player.hasPermissions(2)) {
                c.setPacketHandled(true);
                return;
            }
            pushSnapshot(player);
            c.setPacketHandled(true);
        }
    }

    /** Client helper for the dashboard "Refresh" button. */
    public static void requestSnapshot() {
        try {
            if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
            CHANNEL.sendToServer(new RequestSnapshotPacket());
        } catch (Throwable t) {
            CointEconomyMod.LOGGER.warn("[ECO] cannot request snapshot: {}", t.toString());
        }
    }
}
