package com.coint.ui.network;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientBpCache;
import com.coint.ui.data.BpData;
import com.coint.ui.data.BpReward;
import com.coint.ui.data.BpRewards;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Forge network channel for battle-pass sync and reward claiming. */
public final class BpNetwork {
    private static final String PROTOCOL = "15";  // + season dates in RewardsPacket
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "main"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private BpNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(SyncPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncPacket::encode).decoder(SyncPacket::decode)
                .consumerMainThread(SyncPacket::handle).add();
        CHANNEL.messageBuilder(ClaimPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ClaimPacket::encode).decoder(ClaimPacket::decode)
                .consumerMainThread(ClaimPacket::handle).add();
        CHANNEL.messageBuilder(FxPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode)
                .consumerMainThread(FxPacket::handle).add();
        CHANNEL.messageBuilder(RewardsPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RewardsPacket::encode).decoder(RewardsPacket::decode)
                .consumerMainThread(RewardsPacket::handle).add();
        CHANNEL.messageBuilder(OpenUiPacket.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenUiPacket::encode).decoder(OpenUiPacket::decode)
                .consumerMainThread(OpenUiPacket::handle).add();
        CHANNEL.messageBuilder(OpenCosmeticsPacket.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OpenCosmeticsPacket::encode).decoder(OpenCosmeticsPacket::decode)
                .consumerMainThread(OpenCosmeticsPacket::handle).add();
        CHANNEL.messageBuilder(QuestSyncPacket.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestSyncPacket::encode).decoder(QuestSyncPacket::decode)
                .consumerMainThread(QuestSyncPacket::handle).add();
        CHANNEL.messageBuilder(QuestDonePacket.class, 7, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestDonePacket::encode).decoder(QuestDonePacket::decode)
                .consumerMainThread(QuestDonePacket::handle).add();
        CHANNEL.messageBuilder(NotificationPacket.class, 8, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(NotificationPacket::encode).decoder(NotificationPacket::decode)
                .consumerMainThread(NotificationPacket::handle).add();
        CHANNEL.messageBuilder(ClaimDeniedPacket.class, 9, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ClaimDeniedPacket::encode).decoder(ClaimDeniedPacket::decode)
                .consumerMainThread(ClaimDeniedPacket::handle).add();
        CHANNEL.messageBuilder(StatsPacket.class, 10, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StatsPacket::encode).decoder(StatsPacket::decode)
                .consumerMainThread(StatsPacket::handle).add();
        CHANNEL.messageBuilder(AchievementsPacket.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AchievementsPacket::encode).decoder(AchievementsPacket::decode)
                .consumerMainThread(AchievementsPacket::handle).add();
        CHANNEL.messageBuilder(AchievementUnlockedPacket.class, 12, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AchievementUnlockedPacket::encode).decoder(AchievementUnlockedPacket::decode)
                .consumerMainThread(AchievementUnlockedPacket::handle).add();
        CHANNEL.messageBuilder(TradeRequestPacket.class, 13, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeRequestPacket::encode).decoder(TradeRequestPacket::decode)
                .consumerMainThread(TradeRequestPacket::handle).add();
        CHANNEL.messageBuilder(TradeAnswerPacket.class, 14, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeAnswerPacket::encode).decoder(TradeAnswerPacket::decode)
                .consumerMainThread(TradeAnswerPacket::handle).add();
        CHANNEL.messageBuilder(TradeSentPacket.class, 15, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeSentPacket::encode).decoder(TradeSentPacket::decode)
                .consumerMainThread(TradeSentPacket::handle).add();
        CHANNEL.messageBuilder(TradeIncomingPacket.class, 16, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeIncomingPacket::encode).decoder(TradeIncomingPacket::decode)
                .consumerMainThread(TradeIncomingPacket::handle).add();
        CHANNEL.messageBuilder(TradeResultPacket.class, 17, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeResultPacket::encode).decoder(TradeResultPacket::decode)
                .consumerMainThread(TradeResultPacket::handle).add();
        CHANNEL.messageBuilder(OnlinePlayersPacket.class, 18, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OnlinePlayersPacket::encode).decoder(OnlinePlayersPacket::decode)
                .consumerMainThread(OnlinePlayersPacket::handle).add();
        CHANNEL.messageBuilder(ClaimAllPacket.class, 19, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ClaimAllPacket::encode).decoder(ClaimAllPacket::decode)
                .consumerMainThread(ClaimAllPacket::handle).add();
        CHANNEL.messageBuilder(TradeOfferPacket.class, 20, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeOfferPacket::encode).decoder(TradeOfferPacket::decode)
                .consumerMainThread(TradeOfferPacket::handle).add();
        CHANNEL.messageBuilder(TradeConfirmPacket.class, 21, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeConfirmPacket::encode).decoder(TradeConfirmPacket::decode)
                .consumerMainThread(TradeConfirmPacket::handle).add();
        CHANNEL.messageBuilder(TradeCancelPacket.class, 22, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeCancelPacket::encode).decoder(TradeCancelPacket::decode)
                .consumerMainThread(TradeCancelPacket::handle).add();
        CHANNEL.messageBuilder(TradeOpenPacket.class, 23, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeOpenPacket::encode).decoder(TradeOpenPacket::decode)
                .consumerMainThread(TradeOpenPacket::handle).add();
        CHANNEL.messageBuilder(TradeStatePacket.class, 24, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeStatePacket::encode).decoder(TradeStatePacket::decode)
                .consumerMainThread(TradeStatePacket::handle).add();
        CHANNEL.messageBuilder(TradeClosedPacket.class, 25, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeClosedPacket::encode).decoder(TradeClosedPacket::decode)
                .consumerMainThread(TradeClosedPacket::handle).add();
        CHANNEL.messageBuilder(TradeChatSendPacket.class, 26, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TradeChatSendPacket::encode).decoder(TradeChatSendPacket::decode)
                .consumerMainThread(TradeChatSendPacket::handle).add();
        CHANNEL.messageBuilder(TradeChatPacket.class, 27, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TradeChatPacket::encode).decoder(TradeChatPacket::decode)
                .consumerMainThread(TradeChatPacket::handle).add();
        CHANNEL.messageBuilder(WalletRequestPacket.class, 28, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WalletRequestPacket::encode).decoder(WalletRequestPacket::decode)
                .consumerMainThread(WalletRequestPacket::handle).add();
        CHANNEL.messageBuilder(WalletTransferPacket.class, 29, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WalletTransferPacket::encode).decoder(WalletTransferPacket::decode)
                .consumerMainThread(WalletTransferPacket::handle).add();
        CHANNEL.messageBuilder(WalletStatePacket.class, 30, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WalletStatePacket::encode).decoder(WalletStatePacket::decode)
                .consumerMainThread(WalletStatePacket::handle).add();
        CHANNEL.messageBuilder(WalletBalancePacket.class, 31, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WalletBalancePacket::encode).decoder(WalletBalancePacket::decode)
                .consumerMainThread(WalletBalancePacket::handle).add();
        CHANNEL.messageBuilder(WalletResultPacket.class, 32, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WalletResultPacket::encode).decoder(WalletResultPacket::decode)
                .consumerMainThread(WalletResultPacket::handle).add();
        CHANNEL.messageBuilder(ReputationPacket.class, 33, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ReputationPacket::encode).decoder(ReputationPacket::decode)
                .consumerMainThread(ReputationPacket::handle).add();
        CHANNEL.messageBuilder(BoardSelfPacket.class, 34, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BoardSelfPacket::encode).decoder(BoardSelfPacket::decode)
                .consumerMainThread(BoardSelfPacket::handle).add();
        CHANNEL.messageBuilder(CardRequestPacket.class, 35, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CardRequestPacket::encode).decoder(CardRequestPacket::decode)
                .consumerMainThread(CardRequestPacket::handle).add();
        CHANNEL.messageBuilder(PlayRewardsRequestPacket.class, 37, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PlayRewardsRequestPacket::encode).decoder(PlayRewardsRequestPacket::decode)
                .consumerMainThread(PlayRewardsRequestPacket::handle).add();
        CHANNEL.messageBuilder(PlayRewardsPacket.class, 38, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PlayRewardsPacket::encode).decoder(PlayRewardsPacket::decode)
                .consumerMainThread(PlayRewardsPacket::handle).add();
        CHANNEL.messageBuilder(PlayRewardsClaimPacket.class, 39, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PlayRewardsClaimPacket::encode).decoder(PlayRewardsClaimPacket::decode)
                .consumerMainThread(PlayRewardsClaimPacket::handle).add();
        CHANNEL.messageBuilder(HologramsPacket.class, 40, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HologramsPacket::encode).decoder(HologramsPacket::decode)
                .consumerMainThread(HologramsPacket::handle).add();
        CHANNEL.messageBuilder(HideBlocksPacket.class, 41, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HideBlocksPacket::encode).decoder(HideBlocksPacket::decode)
                .consumerMainThread(HideBlocksPacket::handle).add();
        CHANNEL.messageBuilder(PlayerCardPacket.class, 36, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PlayerCardPacket::encode).decoder(PlayerCardPacket::decode)
                .consumerMainThread(PlayerCardPacket::handle).add();
        CHANNEL.messageBuilder(com.coint.ui.branding.BrandingPacket.class, 42, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.coint.ui.branding.BrandingPacket::encode)
                .decoder(com.coint.ui.branding.BrandingPacket::decode)
                .consumerMainThread(com.coint.ui.branding.BrandingPacket::handle).add();
        CHANNEL.messageBuilder(TitleEditPackets.RequestPacket.class, 43, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TitleEditPackets.RequestPacket::encode)
                .decoder(TitleEditPackets.RequestPacket::decode)
                .consumerMainThread(TitleEditPackets.RequestPacket::handle).add();
        CHANNEL.messageBuilder(TitleEditPackets.OpenPacket.class, 44, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TitleEditPackets.OpenPacket::encode)
                .decoder(TitleEditPackets.OpenPacket::decode)
                .consumerMainThread(TitleEditPackets.OpenPacket::handle).add();
        CHANNEL.messageBuilder(TitleEditPackets.SavePacket.class, 45, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TitleEditPackets.SavePacket::encode)
                .decoder(TitleEditPackets.SavePacket::decode)
                .consumerMainThread(TitleEditPackets.SavePacket::handle).add();
        CHANNEL.messageBuilder(TitleEditPackets.DeletePacket.class, 46, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TitleEditPackets.DeletePacket::encode)
                .decoder(TitleEditPackets.DeletePacket::decode)
                .consumerMainThread(TitleEditPackets.DeletePacket::handle).add();
    }

    /** C2S helper: on a server without COINT UI packets are silently dropped. */
    public static <MSG> void sendToServer(MSG msg) {
        if (msg == null || !com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(msg);
    }

    /* ------------------------------------------------------------ player card */

    /** S2C: one player's card, or {@code null} when the name is unknown. */
    public static void sendCard(ServerPlayer player, com.coint.ui.playerinfo.PlayerCardData card) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PlayerCardPacket(card));
    }

    /** C2S: "show me this player's card". */
    public static void requestCard(String name) {
        sendToServer(new CardRequestPacket(name));
    }

    public static final class CardRequestPacket {        private final String name;

        public CardRequestPacket(String name) {
            this.name = name == null ? "" : name;
        }

        static void encode(CardRequestPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.name, 32);
        }

        static CardRequestPacket decode(FriendlyByteBuf buf) {
            return new CardRequestPacket(buf.readUtf(32));
        }

        static void handle(CardRequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                com.coint.ui.playerinfo.PlayerCardData card =
                        com.coint.ui.playerinfo.PlayerCardData.build(player.getServer(), m.name);
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new PlayerCardPacket(card));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: all decorative holograms (positions are camera-relative on the client). */
    public static final class HologramsPacket {
        private final List<com.coint.ui.hologram.Holograms.Entry> entries;

        public HologramsPacket(List<com.coint.ui.hologram.Holograms.Entry> entries) {
            this.entries = entries == null ? List.of() : List.copyOf(entries);
        }

        static void encode(HologramsPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entries.size());
            for (com.coint.ui.hologram.Holograms.Entry entry : m.entries) {
                buf.writeUtf(entry.dimension(), 96);
                buf.writeDouble(entry.x());
                buf.writeDouble(entry.y());
                buf.writeDouble(entry.z());
                buf.writeFloat(entry.scale());
                buf.writeFloat(entry.yaw());
            }
        }

        static HologramsPacket decode(FriendlyByteBuf buf) {
            int count = buf.readVarInt();
            if (count < 0 || count > 128) throw new IllegalArgumentException("bad hologram count: " + count);
            List<com.coint.ui.hologram.Holograms.Entry> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                list.add(new com.coint.ui.hologram.Holograms.Entry(
                        buf.readUtf(96), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readFloat(), buf.readFloat()));
            }
            return new HologramsPacket(list);
        }

        static void handle(HologramsPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.coint.ui.client.hologram.ClientHolograms.apply(m.entries));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void broadcastHolograms(net.minecraft.server.MinecraftServer server) {
        if (server == null) return;
        CHANNEL.send(PacketDistributor.ALL.noArg(),
                new HologramsPacket(com.coint.ui.hologram.Holograms.get(server).entries()));
    }

    public static void sendHolograms(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new HologramsPacket(com.coint.ui.hologram.Holograms
                        .get(player.getServer()).entries()));
    }

    /** S2C: hide or reveal the given positions on the client; the server blocks never change. */
    public static final class HideBlocksPacket {
        private final boolean hide;
        private final List<net.minecraft.core.BlockPos> positions;
        private final List<net.minecraft.world.level.block.state.BlockState> states;

        /** Server-side constructor: captures the real states that the client must restore later. */
        public HideBlocksPacket(boolean hide, List<net.minecraft.core.BlockPos> positions,
                                net.minecraft.world.level.Level level) {
            this.hide = hide;
            this.positions = positions == null ? List.of() : List.copyOf(positions);
            List<net.minecraft.world.level.block.state.BlockState> captured =
                    new ArrayList<>(this.positions.size());
            for (net.minecraft.core.BlockPos pos : this.positions) {
                captured.add(level == null
                        ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                        : level.getBlockState(pos));
            }
            this.states = captured;
        }

        private HideBlocksPacket(boolean hide, List<net.minecraft.core.BlockPos> positions,
                                 List<net.minecraft.world.level.block.state.BlockState> states) {
            this.hide = hide;
            this.positions = positions;
            this.states = states;
        }

        static void encode(HideBlocksPacket m, FriendlyByteBuf buf) {
            buf.writeBoolean(m.hide);
            buf.writeVarInt(m.positions.size());
            for (int i = 0; i < m.positions.size(); i++) {
                buf.writeBlockPos(m.positions.get(i));
                buf.writeVarInt(net.minecraft.world.level.block.Block.getId(m.states.get(i)));
            }
        }

        static HideBlocksPacket decode(FriendlyByteBuf buf) {
            boolean hide = buf.readBoolean();
            int count = buf.readVarInt();
            if (count < 0 || count > 4096) throw new IllegalArgumentException("bad hidden block count: " + count);
            List<net.minecraft.core.BlockPos> positions = new ArrayList<>(count);
            List<net.minecraft.world.level.block.state.BlockState> states =
                    new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                positions.add(buf.readBlockPos());
                states.add(net.minecraft.world.level.block.Block.stateById(buf.readVarInt()));
            }
            return new HideBlocksPacket(hide, positions, states);
        }

        static void handle(HideBlocksPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            ctx.get().enqueueWork(() -> {
                if (m.hide) {
                    com.coint.blocks.stargate.client.StargateClientHiding.hide(m.positions, m.states);
                } else {
                    com.coint.blocks.stargate.client.StargateClientHiding.show(m.positions, m.states);
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    public static void sendHideBlocks(net.minecraft.server.level.ServerLevel level,
                                      List<net.minecraft.core.BlockPos> positions) {
        sendStructureVisibility(level, true, positions);
    }

    public static void sendShowBlocks(net.minecraft.server.level.ServerLevel level,
                                      List<net.minecraft.core.BlockPos> positions) {
        sendStructureVisibility(level, false, positions);
    }

    private static void sendStructureVisibility(net.minecraft.server.level.ServerLevel level,
                                                boolean hide,
                                                List<net.minecraft.core.BlockPos> positions) {
        if (level == null || positions.isEmpty()) return;
        HideBlocksPacket packet = new HideBlocksPacket(hide, positions, level);
        for (ServerPlayer player : level.players()) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    }

    public static final class PlayerCardPacket {
        private final com.coint.ui.playerinfo.PlayerCardData card;

        public PlayerCardPacket(com.coint.ui.playerinfo.PlayerCardData card) {
            this.card = card;
        }

        static void encode(PlayerCardPacket m, FriendlyByteBuf buf) {
            var c = m.card;
            buf.writeBoolean(c != null);
            if (c == null) return;
            buf.writeUtf(c.uuid, 64);
            buf.writeUtf(c.name, 64);
            buf.writeBoolean(c.online);
            buf.writeBoolean(c.premium);
            buf.writeVarInt(c.level);
            buf.writeLong(c.firstJoin);
            buf.writeVarLong(c.playSeconds);
            buf.writeVarLong(c.gluons);
            buf.writeVarInt(c.repUp);
            buf.writeVarInt(c.repDown);
            buf.writeUtf(c.privilege == null ? "" : c.privilege, 32);
            buf.writeInt(c.privilegeColor);
            buf.writeVarInt(c.rankCombined);
            buf.writeVarLong(c.scoreCombined);
            buf.writeVarInt(c.rankWealth);
            buf.writeVarLong(c.scoreWealth);
            buf.writeVarInt(c.rankOnline);
            buf.writeVarLong(c.scoreOnline);
        }

        static PlayerCardPacket decode(FriendlyByteBuf buf) {
            if (!buf.readBoolean()) return new PlayerCardPacket(null);
            com.coint.ui.playerinfo.PlayerCardData c = new com.coint.ui.playerinfo.PlayerCardData();
            c.uuid = buf.readUtf(64);
            c.name = buf.readUtf(64);
            c.online = buf.readBoolean();
            c.premium = buf.readBoolean();
            c.level = buf.readVarInt();
            c.firstJoin = buf.readLong();
            c.playSeconds = buf.readVarLong();
            c.gluons = buf.readVarLong();
            c.repUp = buf.readVarInt();
            c.repDown = buf.readVarInt();
            c.privilege = buf.readUtf(32);
            c.privilegeColor = buf.readInt();
            c.rankCombined = buf.readVarInt();
            c.scoreCombined = buf.readVarLong();
            c.rankWealth = buf.readVarInt();
            c.scoreWealth = buf.readVarLong();
            c.rankOnline = buf.readVarInt();
            c.scoreOnline = buf.readVarLong();
            return new PlayerCardPacket(c);
        }

        static void handle(PlayerCardPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientPlayerCard.receive(m.card);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class PlayRewardsRequestPacket {
        public PlayRewardsRequestPacket() {}

        static void encode(PlayRewardsRequestPacket m, FriendlyByteBuf buf) { }
        static PlayRewardsRequestPacket decode(FriendlyByteBuf buf) {
            return new PlayRewardsRequestPacket();
        }

        static void handle(PlayRewardsRequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                sendPlayRewards(player,
                        com.coint.ui.event.PlayRewards.snapshot(player.getServer(), player.getUUID()));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class PlayRewardsPacket {
        private final int hourSeconds;
        private final int hourTotal;
        private final int dailySeconds;
        private final int cases;
        private final boolean claimed;
        private final int maxCases;
        private final String caseId;
        private final String caseName;
        private final int hourReward;

        public PlayRewardsPacket(int hourSeconds, int hourTotal, int dailySeconds, int cases,
                                 boolean claimed, int maxCases, String caseId, String caseName,
                                 int hourReward) {
            this.hourSeconds = hourSeconds;
            this.hourTotal = hourTotal;
            this.dailySeconds = dailySeconds;
            this.cases = cases;
            this.claimed = claimed;
            this.maxCases = maxCases;
            this.caseId = caseId == null ? "" : caseId;
            this.caseName = caseName == null ? "" : caseName;
            this.hourReward = hourReward;
        }

        static void encode(PlayRewardsPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.hourSeconds);
            buf.writeVarInt(m.hourTotal);
            buf.writeVarInt(m.dailySeconds);
            buf.writeVarInt(m.cases);
            buf.writeBoolean(m.claimed);
            buf.writeVarInt(m.maxCases);
            buf.writeUtf(m.caseId, 32);
            buf.writeUtf(m.caseName, 64);
            buf.writeVarInt(m.hourReward);
        }

        static PlayRewardsPacket decode(FriendlyByteBuf buf) {
            return new PlayRewardsPacket(buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
                    buf.readUtf(32), buf.readUtf(64), buf.readVarInt());
        }

        static void handle(PlayRewardsPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientPlayRewards.apply(
                    new com.coint.ui.client.ClientPlayRewards.Data(m.hourSeconds, m.hourTotal,
                            m.dailySeconds, m.cases, m.claimed, m.maxCases,
                            m.caseId, m.caseName, m.hourReward));
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: the player clicked the daily case in the pause menu. */
    public static final class PlayRewardsClaimPacket {
        public PlayRewardsClaimPacket() {}

        static void encode(PlayRewardsClaimPacket m, FriendlyByteBuf buf) { }
        static PlayRewardsClaimPacket decode(FriendlyByteBuf buf) {
            return new PlayRewardsClaimPacket();
        }

        static void handle(PlayRewardsClaimPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && player.getServer() != null) {
                com.coint.ui.event.PlayRewards.claim(player.getServer(), player.getUUID());
                sendPlayRewards(player,
                        com.coint.ui.event.PlayRewards.snapshot(player.getServer(), player.getUUID()));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static void sendPlayRewards(ServerPlayer player,
                                       com.coint.ui.event.PlayRewards.Snapshot s) {
        if (player == null || s == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new PlayRewardsPacket(s.hourSeconds(), s.hourTotal(), s.dailySeconds(), s.cases(),
                        s.claimed(), s.maxCases(), s.caseId(), s.caseName(), s.hourReward()));
    }

    /** Client: ask the server for the current online-time rewards state. */
    public static void requestPlayRewards() {
        sendToServer(new PlayRewardsRequestPacket());
    }

    /** Client: claim the ready daily case shown in the pause menu. */
    public static void claimPlayRewards() {
        sendToServer(new PlayRewardsClaimPacket());
    }

    /** S2C: the viewer's own place in the three leaderboards. */
    public static void sendBoardSelf(ServerPlayer player,
                                     com.coint.ui.leaderboard.LeaderboardService.Self self) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new BoardSelfPacket(self.rankCombined, self.scoreCombined,
                        self.rankWealth, self.scoreWealth,
                        self.rankOnline, self.scoreOnline));
    }

    public static final class BoardSelfPacket {
        private final int rankCombined, rankWealth, rankOnline;
        private final long scoreCombined, scoreWealth, scoreOnline;

        public BoardSelfPacket(int rankCombined, long scoreCombined,
                               int rankWealth, long scoreWealth,
                               int rankOnline, long scoreOnline) {
            this.rankCombined = rankCombined;
            this.scoreCombined = scoreCombined;
            this.rankWealth = rankWealth;
            this.scoreWealth = scoreWealth;
            this.rankOnline = rankOnline;
            this.scoreOnline = scoreOnline;
        }

        static void encode(BoardSelfPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.rankCombined);
            buf.writeVarLong(m.scoreCombined);
            buf.writeVarInt(m.rankWealth);
            buf.writeVarLong(m.scoreWealth);
            buf.writeVarInt(m.rankOnline);
            buf.writeVarLong(m.scoreOnline);
        }

        static BoardSelfPacket decode(FriendlyByteBuf buf) {
            return new BoardSelfPacket(buf.readVarInt(), buf.readVarLong(),
                    buf.readVarInt(), buf.readVarLong(),
                    buf.readVarInt(), buf.readVarLong());
        }

        static void handle(BoardSelfPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.leaderboard.LeaderboardClient.update(
                    m.rankCombined, m.scoreCombined,
                    m.rankWealth, m.scoreWealth,
                    m.rankOnline, m.scoreOnline);
            ctx.get().setPacketHandled(true);
        }
    }

    /* ---------------------------------------------------------------- wallet */

    public static void walletState(ServerPlayer player, long balance,
                                   java.util.List<com.coint.ui.client.ClientWallet.Entry> rows,
                                   boolean available) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new WalletStatePacket(balance, rows, available));
    }

    public static void walletBalance(ServerPlayer player, long balance) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new WalletBalancePacket(balance));
    }

    public static void walletResult(ServerPlayer player, int code) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new WalletResultPacket(code));
    }

    public static final class WalletRequestPacket {
        public WalletRequestPacket() {}

        static void encode(WalletRequestPacket m, FriendlyByteBuf buf) { }
        static WalletRequestPacket decode(FriendlyByteBuf buf) { return new WalletRequestPacket(); }

        static void handle(WalletRequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.Wallet.request(player);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class WalletTransferPacket {
        private final String target;
        private final long units;

        public WalletTransferPacket(String target, long units) {
            this.target = target;
            this.units = units;
        }

        static void encode(WalletTransferPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.target == null ? "" : m.target, 32);
            buf.writeVarLong(m.units);
        }

        static WalletTransferPacket decode(FriendlyByteBuf buf) {
            return new WalletTransferPacket(buf.readUtf(32), buf.readVarLong());
        }

        static void handle(WalletTransferPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.Wallet.transfer(player, m.target, m.units);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class WalletStatePacket {
        private final long balance;
        private final java.util.List<com.coint.ui.client.ClientWallet.Entry> rows;
        private final boolean available;

        public WalletStatePacket(long balance,
                                 java.util.List<com.coint.ui.client.ClientWallet.Entry> rows,
                                 boolean available) {
            this.balance = balance;
            this.rows = rows;
            this.available = available;
        }

        static void encode(WalletStatePacket m, FriendlyByteBuf buf) {
            buf.writeLong(m.balance);
            buf.writeBoolean(m.available);
            int size = m.rows == null ? 0 : Math.min(m.rows.size(), com.coint.economy.trade.Wallet.HISTORY_LIMIT);
            buf.writeVarInt(size);
            for (int i = 0; i < size; i++) {
                com.coint.ui.client.ClientWallet.Entry row = m.rows.get(i);
                buf.writeLong(row.time());
                buf.writeUtf(row.type() == null ? "" : row.type(), 16);
                buf.writeUtf(row.direction() == null ? "" : row.direction(), 8);
                buf.writeUtf(row.counterparty() == null ? "" : row.counterparty(), 32);
                buf.writeVarLong(row.amount());
                buf.writeUtf(row.reason() == null ? "" : row.reason(), 64);
            }
        }

        static WalletStatePacket decode(FriendlyByteBuf buf) {
            long balance = buf.readLong();
            boolean available = buf.readBoolean();
            int rawSize = buf.readVarInt();
            if (rawSize < 0) rawSize = 0;
            int size = Math.min(rawSize, com.coint.economy.trade.Wallet.HISTORY_LIMIT);
            java.util.List<com.coint.ui.client.ClientWallet.Entry> rows = new java.util.ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                rows.add(new com.coint.ui.client.ClientWallet.Entry(
                        buf.readLong(), buf.readUtf(16), buf.readUtf(8),
                        buf.readUtf(32), buf.readVarLong(), buf.readUtf(64)));
            }
            return new WalletStatePacket(balance, rows, available);
        }

        static void handle(WalletStatePacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.ui.client.ClientWallet.setState(m.balance, m.rows, m.available);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class WalletBalancePacket {
        private final long balance;

        public WalletBalancePacket(long balance) { this.balance = balance; }

        static void encode(WalletBalancePacket m, FriendlyByteBuf buf) { buf.writeLong(m.balance); }
        static WalletBalancePacket decode(FriendlyByteBuf buf) { return new WalletBalancePacket(buf.readLong()); }

        static void handle(WalletBalancePacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.ui.client.ClientWallet.setBalance(m.balance);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class WalletResultPacket {
        private final int code;

        public WalletResultPacket(int code) { this.code = code; }

        static void encode(WalletResultPacket m, FriendlyByteBuf buf) { buf.writeVarInt(m.code); }
        static WalletResultPacket decode(FriendlyByteBuf buf) { return new WalletResultPacket(buf.readVarInt()); }

        static void handle(WalletResultPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.ui.client.ClientWallet.result(m.code);
            ctx.get().setPacketHandled(true);
        }
    }

    /* ---------------------------------------------------------- trade window */

    public static void tradeOpen(ServerPlayer player, String opponent) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new TradeOpenPacket(opponent));
    }

    public static void tradeClosed(ServerPlayer player, String reason, boolean success) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new TradeClosedPacket(reason, success));
    }

    public static void tradeState(ServerPlayer player, String me, String opponent,
                                  ItemStack[] mine, ItemStack[] theirs,
                                  boolean myConfirm, boolean theirConfirm, int countdown,
                                  long myCoins, long theirCoins,
                                  long myRev, int[] mySlots, int[] myCounts) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new TradeStatePacket(me, opponent, mine, theirs, myConfirm, theirConfirm,
                        countdown, myCoins, theirCoins, myRev, mySlots, myCounts));
    }

    /**
     * Client-only packets are registered for both directions by Forge. A malicious client can
     * send one to the server; without this guard the handler would load client classes there.
     */
    private static boolean clientbound(NetworkEvent.Context ctx) {
        if (ctx.getDirection().getReceptionSide().isClient()) return true;
        ctx.setPacketHandled(true);
        return false;
    }

    public static final class TradeOfferPacket {
        private final int[] slots;
        private final int[] counts;
        private final long coins;
        /** opaque client revision; echoed back so the client can trust the server's clamp */
        private final long rev;

        public TradeOfferPacket(int[] slots, int[] counts, long coins, long rev) {
            this.slots = slots;
            this.counts = counts;
            this.coins = coins;
            this.rev = rev;
        }

        static void encode(TradeOfferPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.slots.length);
            for (int i = 0; i < m.slots.length; i++) {
                buf.writeByte(m.slots[i]);
                buf.writeVarInt(m.counts != null && i < m.counts.length ? m.counts[i] : 1);
            }
            buf.writeVarLong(m.coins);
            buf.writeVarLong(m.rev);
        }

        static TradeOfferPacket decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            // never trust a length from the wire: a huge n would allocate before any read fails
            if (n < 0 || n > com.coint.economy.trade.TradeSessions.OFFER_SLOTS) {
                throw new IllegalArgumentException("bad trade offer size: " + n);
            }
            int[] slots = new int[n];
            int[] counts = new int[n];
            for (int i = 0; i < n; i++) {
                slots[i] = buf.readByte();
                counts[i] = buf.readVarInt();
            }
            return new TradeOfferPacket(slots, counts, buf.readVarLong(), buf.readVarLong());
        }

        static void handle(TradeOfferPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                com.coint.economy.trade.TradeSessions.offer(player, m.slots, m.counts, m.coins, m.rev);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeConfirmPacket {
        public TradeConfirmPacket() {}

        static void encode(TradeConfirmPacket m, FriendlyByteBuf buf) { }

        static TradeConfirmPacket decode(FriendlyByteBuf buf) { return new TradeConfirmPacket(); }

        static void handle(TradeConfirmPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.TradeSessions.confirm(player);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeCancelPacket {
        public TradeCancelPacket() {}

        static void encode(TradeCancelPacket m, FriendlyByteBuf buf) { }

        static TradeCancelPacket decode(FriendlyByteBuf buf) { return new TradeCancelPacket(); }

        static void handle(TradeCancelPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.TradeSessions.cancel(player);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeOpenPacket {
        private final String opponent;

        public TradeOpenPacket(String opponent) { this.opponent = opponent; }

        static void encode(TradeOpenPacket m, FriendlyByteBuf buf) { buf.writeUtf(m.opponent, 64); }

        static TradeOpenPacket decode(FriendlyByteBuf buf) {
            return new TradeOpenPacket(buf.readUtf(64));
        }

        static void handle(TradeOpenPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.ui.client.ClientTradeScreen.open(m.opponent);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeStatePacket {
        private final String me, opponent;
        private final ItemStack[] mine, theirs;
        private final boolean myConfirm, theirConfirm;
        private final int countdown;
        private final long myCoins, theirCoins;
        /** acknowledged offer revision plus the server's own view of my offer (ids + counts) */
        private final long myRev;
        private final int[] mySlots, myCounts;

        public TradeStatePacket(String me, String opponent, ItemStack[] mine, ItemStack[] theirs,
                                boolean myConfirm, boolean theirConfirm, int countdown,
                                long myCoins, long theirCoins,
                                long myRev, int[] mySlots, int[] myCounts) {
            this.me = me;
            this.opponent = opponent;
            this.mine = mine;
            this.theirs = theirs;
            this.myConfirm = myConfirm;
            this.theirConfirm = theirConfirm;
            this.countdown = countdown;
            this.myCoins = myCoins;
            this.theirCoins = theirCoins;
            this.myRev = myRev;
            this.mySlots = mySlots;
            this.myCounts = myCounts;
        }

        static void encode(TradeStatePacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.opponent, 64);
            for (ItemStack stack : m.mine) buf.writeItem(stack);
            for (ItemStack stack : m.theirs) buf.writeItem(stack);
            buf.writeBoolean(m.myConfirm);
            buf.writeBoolean(m.theirConfirm);
            buf.writeVarInt(m.countdown);
            buf.writeVarLong(m.myCoins);
            buf.writeVarLong(m.theirCoins);
            buf.writeVarLong(m.myRev);
            for (int i = 0; i < com.coint.economy.trade.TradeSessions.OFFER_SLOTS; i++) {
                buf.writeByte(m.mySlots != null && i < m.mySlots.length ? m.mySlots[i] : -1);
                buf.writeVarInt(m.myCounts != null && i < m.myCounts.length ? m.myCounts[i] : 1);
            }
        }

        static TradeStatePacket decode(FriendlyByteBuf buf) {
            String opponent = buf.readUtf(64);
            ItemStack[] mine = new ItemStack[com.coint.economy.trade.TradeSessions.OFFER_SLOTS];
            ItemStack[] theirs = new ItemStack[com.coint.economy.trade.TradeSessions.OFFER_SLOTS];
            for (int i = 0; i < mine.length; i++) mine[i] = buf.readItem();
            for (int i = 0; i < theirs.length; i++) theirs[i] = buf.readItem();
            boolean myConfirm = buf.readBoolean();
            boolean theirConfirm = buf.readBoolean();
            int countdown = buf.readVarInt();
            long myCoins = buf.readVarLong();
            long theirCoins = buf.readVarLong();
            long myRev = buf.readVarLong();
            int[] mySlots = new int[com.coint.economy.trade.TradeSessions.OFFER_SLOTS];
            int[] myCounts = new int[com.coint.economy.trade.TradeSessions.OFFER_SLOTS];
            for (int i = 0; i < mySlots.length; i++) {
                mySlots[i] = buf.readByte();
                myCounts[i] = buf.readVarInt();
            }
            return new TradeStatePacket("", opponent, mine, theirs, myConfirm, theirConfirm,
                    countdown, myCoins, theirCoins, myRev, mySlots, myCounts);
        }

        static void handle(TradeStatePacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.ui.client.ClientTradeScreen.update(m.opponent, m.mine, m.theirs,
                    m.myConfirm, m.theirConfirm, m.countdown, m.myCoins, m.theirCoins,
                    m.myRev, m.mySlots, m.myCounts);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeClosedPacket {
        private final String reason;
        private final boolean success;

        public TradeClosedPacket(String reason, boolean success) {
            this.reason = reason;
            this.success = success;
        }

        static void encode(TradeClosedPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.reason, 128);
            buf.writeBoolean(m.success);
        }

        static TradeClosedPacket decode(FriendlyByteBuf buf) {
            return new TradeClosedPacket(buf.readUtf(128), buf.readBoolean());
        }

        static void handle(TradeClosedPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            com.coint.ui.client.ClientTradeScreen.closed(m.reason, m.success);
            ctx.get().setPacketHandled(true);
        }
    }

    public static void tradeChat(ServerPlayer player, String name, String text) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new TradeChatPacket(name, text));
    }

    public static final class TradeChatSendPacket {
        private final String text;

        public TradeChatSendPacket(String text) { this.text = text; }

        static void encode(TradeChatSendPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.text, 256);
        }

        static TradeChatSendPacket decode(FriendlyByteBuf buf) {
            return new TradeChatSendPacket(buf.readUtf(256));
        }

        static void handle(TradeChatSendPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.TradeSessions.chat(player, m.text);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeChatPacket {
        private final String name;
        private final String text;

        public TradeChatPacket(String name, String text) {
            this.name = name;
            this.text = text;
        }

        static void encode(TradeChatPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.name == null ? "" : m.name, 64);
            buf.writeUtf(m.text, 256);
        }

        static TradeChatPacket decode(FriendlyByteBuf buf) {
            return new TradeChatPacket(buf.readUtf(64), buf.readUtf(256));
        }

        static void handle(TradeChatPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientTradeChat.add(m.name, m.text);
            ctx.get().setPacketHandled(true);
        }
    }

    /** C2S: claim every available reward that fits into the inventory. */
    public static final class ClaimAllPacket {
        public ClaimAllPacket() {}

        static void encode(ClaimAllPacket m, FriendlyByteBuf buf) { }

        static ClaimAllPacket decode(FriendlyByteBuf buf) { return new ClaimAllPacket(); }

        static void handle(ClaimAllPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) claimAll(player);
            ctx.get().setPacketHandled(true);
        }
    }

    private static void claimAll(ServerPlayer player) {
        int claimed = 0;
        boolean full = false;
        boolean economyDown = false;

        for (int tier = 1; tier <= BpRewards.MAX_TIER; tier++) {
            for (boolean premium : new boolean[]{false, true}) {
                if (premium && !BpData.isPremium(player)) continue;
                if (BpData.getLevel(player) < tier) continue;
                if (BpData.isClaimed(player, tier, premium)) continue;

                BpReward reward = rewardFor(tier, premium);
                if (reward.isEmpty()) continue;

                // Money needs no inventory space: pay it straight into the wallet.
                if (reward.isGluons()) {
                    if (creditGluons(player, tier, premium, reward.units())) {
                        BpData.setClaimed(player, tier, premium);
                        claimed++;
                    } else {
                        economyDown = true;
                    }
                    continue;
                }

                if (reward.isCase()) {
                    com.coint.ui.cases.CaseInventory.add(player, reward.caseId(), reward.caseCount());
                    com.coint.ui.network.CaseNetwork.sync(player);
                    BpData.setClaimed(player, tier, premium);
                    claimed++;
                    continue;
                }

                ItemStack stack = reward.stack();
                String cosmeticId = com.coint.integration.CosmeticGrants.available()
                        ? com.coint.integration.CosmeticGrants.cosmeticIdOf(stack) : null;
                if (cosmeticId != null) {
                    com.coint.integration.CosmeticGrants.unlock(player, cosmeticId, "Боевой пропуск");
                    BpData.setClaimed(player, tier, premium);
                    claimed++;
                    continue;
                }
                if (!hasRoom(player, stack)) {
                    full = true;
                    continue;
                }
                player.getInventory().add(stack);
                BpData.setClaimed(player, tier, premium);
                claimed++;
            }
        }

        if (claimed > 0) {
            player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
            sync(player);
            notify(player, "Забрано наград: " + claimed);
        }
        if (full) denyClaim(player);
        if (economyDown) notify(player, "Экономика недоступна — денежные награды остались в пропуске");
    }

    /** Reward for one tier, using the chest pool when configured. */
    private static BpReward rewardFor(int tier, boolean premium) {
        if (com.coint.ui.data.RewardPools.isConfigured()) {
            return premium ? com.coint.ui.data.RewardPools.premium(tier)
                    : com.coint.ui.data.RewardPools.free(tier);
        }
        net.minecraft.world.item.Item item = premium ? BpRewards.premium(tier) : BpRewards.free(tier);
        return BpReward.item(new ItemStack(item, BpRewards.count(tier)));
    }

    /** Public read-only view of one tier's reward (used by the admin command). */
    public static BpReward rewardOf(int tier, boolean premium) {
        return rewardFor(tier, premium);
    }

    /**
     * Pays a money reward into the wallet. Returns {@code false} when the economy is not loaded -
     * the caller must then leave the tier claimable instead of marking it as taken.
     */
    private static boolean creditGluons(ServerPlayer player, int tier, boolean premium, long units) {
        String reason = "Боевой пропуск: " + tier + " ур." + (premium ? " (premium)" : " (free)");
        boolean ok = com.coint.integration.EconomyBridge.credit(player.getUUID(), units, reason);
        // Refresh the wallet chip and the history row right away, the player is still in the pass.
        if (ok) com.coint.economy.trade.Wallet.sendState(player);
        return ok;
    }

    /** Outcome of one tier grant, shared by the menu claim and the admin command. */
    public enum AwardResult {
        /** Reward delivered (inventory, wallet or cosmetics) and the tier is now marked claimed. */
        OK,
        /** Tier was already claimed; only {@code force} can grant it again. */
        ALREADY_CLAIMED,
        /** The configured pool has no reward in that slot. */
        NO_REWARD,
        /** Inventory is full - nothing was granted and the tier stays claimable. */
        NO_ROOM,
        /** Money reward, but the economy mod is not loaded - nothing was granted. */
        NO_ECONOMY,
        /** Tier outside the configured pass length. */
        OUT_OF_RANGE
    }

    /**
     * Grants one tier reward exactly like a normal claim: cosmetics are unlocked, items go to the
     * inventory, money is credited to the wallet, the tier is marked claimed, the pickup sound
     * plays and the client is re-synced.
     *
     * <p>Nothing is marked claimed when the delivery failed, so a support grant can simply be
     * repeated after the player clears inventory space (or the economy comes back).</p>
     *
     * @param force grant even when the tier is already marked as claimed (support compensation)
     */
    public static AwardResult grantTier(ServerPlayer player, int tier, boolean premium, boolean force) {
        int max = com.coint.ui.data.RewardPools.isConfigured()
                ? com.coint.ui.data.RewardPools.maxTier() : BpRewards.MAX_TIER;
        if (tier < 1 || tier > Math.min(BpRewards.MAX_TIER, max)) return AwardResult.OUT_OF_RANGE;
        if (!force && BpData.isClaimed(player, tier, premium)) return AwardResult.ALREADY_CLAIMED;

        BpReward reward = rewardFor(tier, premium);
        if (reward.isEmpty()) return AwardResult.NO_REWARD;

        if (reward.isGluons()) {
            if (!creditGluons(player, tier, premium, reward.units())) return AwardResult.NO_ECONOMY;
            player.sendSystemMessage(net.minecraft.network.chat.Component
                    .literal("[COINT] Начислено на кошелёк: " + BpReward.money(reward.units()))
                    .withStyle(net.minecraft.ChatFormatting.GREEN));
            BpData.setClaimed(player, tier, premium);
            player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
            sync(player);
            return AwardResult.OK;
        }

        if (reward.isCase()) {
            com.coint.ui.cases.CaseInventory.add(player, reward.caseId(), reward.caseCount());
            com.coint.ui.network.CaseNetwork.sync(player);
            player.sendSystemMessage(net.minecraft.network.chat.Component
                    .literal("[COINT] Получены кейсы: " + reward.display())
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
            BpData.setClaimed(player, tier, premium);
            player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
            sync(player);
            return AwardResult.OK;
        }

        ItemStack item = reward.stack();
        String cosmeticId = com.coint.integration.CosmeticGrants.available()
                ? com.coint.integration.CosmeticGrants.cosmeticIdOf(item) : null;
        if (cosmeticId != null) {
            com.coint.integration.CosmeticGrants.unlock(player, cosmeticId, "Боевой пропуск");
            player.sendSystemMessage(net.minecraft.network.chat.Component
                    .literal("[COINT] Косметика разблокирована: " + cosmeticId)
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        } else if (!hasRoom(player, item)) {
            denyClaim(player);
            return AwardResult.NO_ROOM;
        } else {
            player.getInventory().add(item);
        }

        BpData.setClaimed(player, tier, premium);
        player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
        sync(player);
        return AwardResult.OK;
    }

    /* ------------------------------------------------------------- trading */

    public static void tradeSent(ServerPlayer player, String target, int seconds) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new TradeSentPacket(target, seconds));
    }

    public static void tradeIncoming(ServerPlayer player, String from) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new TradeIncomingPacket(from));
    }

    public static void tradeResult(ServerPlayer player, String text, boolean ok) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new TradeResultPacket(text, ok));
    }

    public static void sendOnline(ServerPlayer player, java.util.List<String> names) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OnlinePlayersPacket(names));
    }

    public static final class TradeRequestPacket {
        private final String target;

        public TradeRequestPacket(String target) { this.target = target; }

        static void encode(TradeRequestPacket m, FriendlyByteBuf buf) { buf.writeUtf(m.target, 64); }

        static TradeRequestPacket decode(FriendlyByteBuf buf) {
            return new TradeRequestPacket(buf.readUtf(64));
        }

        static void handle(TradeRequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.TradeRequests.request(player, m.target);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeAnswerPacket {
        private final String from;
        private final boolean accept;

        public TradeAnswerPacket(String from, boolean accept) {
            this.from = from;
            this.accept = accept;
        }

        static void encode(TradeAnswerPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.from, 64);
            buf.writeBoolean(m.accept);
        }

        static TradeAnswerPacket decode(FriendlyByteBuf buf) {
            return new TradeAnswerPacket(buf.readUtf(64), buf.readBoolean());
        }

        static void handle(TradeAnswerPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) com.coint.economy.trade.TradeRequests.answer(player, m.from, m.accept);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeSentPacket {
        private final String target;
        private final int seconds;

        public TradeSentPacket(String target, int seconds) {
            this.target = target;
            this.seconds = seconds;
        }

        static void encode(TradeSentPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.target, 64);
            buf.writeVarInt(m.seconds);
        }

        static TradeSentPacket decode(FriendlyByteBuf buf) {
            return new TradeSentPacket(buf.readUtf(64), buf.readVarInt());
        }

        static void handle(TradeSentPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientTrade.sent(m.target, m.seconds);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeIncomingPacket {
        private final String from;

        public TradeIncomingPacket(String from) { this.from = from; }

        static void encode(TradeIncomingPacket m, FriendlyByteBuf buf) { buf.writeUtf(m.from, 64); }

        static TradeIncomingPacket decode(FriendlyByteBuf buf) {
            return new TradeIncomingPacket(buf.readUtf(64));
        }

        static void handle(TradeIncomingPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientTrade.incoming(m.from);
            com.coint.ui.client.UiSounds.notice();
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class TradeResultPacket {
        private final String text;
        private final boolean ok;

        public TradeResultPacket(String text, boolean ok) {
            this.text = text;
            this.ok = ok;
        }

        static void encode(TradeResultPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.text, 128);
            buf.writeBoolean(m.ok);
        }

        static TradeResultPacket decode(FriendlyByteBuf buf) {
            return new TradeResultPacket(buf.readUtf(128), buf.readBoolean());
        }

        static void handle(TradeResultPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientTrade.result(m.text, m.ok);
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class OnlinePlayersPacket {
        private final java.util.List<String> names;

        public OnlinePlayersPacket(java.util.List<String> names) { this.names = names; }

        static void encode(OnlinePlayersPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.names.size());
            for (String n : m.names) buf.writeUtf(n, 32);
        }

        static OnlinePlayersPacket decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            // a client can send any registered packet; never allocate a client-supplied size
            if (n < 0 || n > 1024) throw new IllegalArgumentException("bad online list: " + n);
            java.util.List<String> out = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(buf.readUtf(32));
            return new OnlinePlayersPacket(out);
        }

        static void handle(OnlinePlayersPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientTrade.setOnline(m.names);
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: a tier was just unlocked — show the dedicated achievement popup. */
    public static void achievement(ServerPlayer player, String id, int tier) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new AchievementUnlockedPacket(id, tier));
    }

    public static final class AchievementUnlockedPacket {
        private final String id;
        private final int tier;

        public AchievementUnlockedPacket(String id, int tier) {
            this.id = id;
            this.tier = tier;
        }

        static void encode(AchievementUnlockedPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.id);
            buf.writeByte(m.tier);
        }

        static AchievementUnlockedPacket decode(FriendlyByteBuf buf) {
            return new AchievementUnlockedPacket(buf.readUtf(), buf.readByte());
        }

        static void handle(AchievementUnlockedPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.HudToasts.push(com.coint.ui.client.AchievementToast.DURATION,
                    () -> {
                        com.coint.ui.client.UiSounds.achievement();
                        com.coint.ui.client.AchievementToast.show(m.id, m.tier);
                    });
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: lifetime achievement counters. */
    public static void sendAchievements(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new AchievementsPacket(com.coint.ui.data.Achievements.snapshot(player)));
    }

    public static final class AchievementsPacket {
        private final java.util.List<com.coint.ui.data.Achievements.Entry> entries;

        public AchievementsPacket(java.util.List<com.coint.ui.data.Achievements.Entry> entries) {
            this.entries = entries;
        }

        static void encode(AchievementsPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entries.size());
            for (com.coint.ui.data.Achievements.Entry e : m.entries) {
                buf.writeUtf(e.id());
                buf.writeVarInt(e.value());
                buf.writeByte(e.tier());
            }
        }

        static AchievementsPacket decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            if (n < 0 || n > 256) throw new IllegalArgumentException("bad achievements: " + n);
            java.util.List<com.coint.ui.data.Achievements.Entry> out = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                out.add(new com.coint.ui.data.Achievements.Entry(buf.readUtf(64), buf.readVarInt(),
                        buf.readByte()));
            }
            return new AchievementsPacket(out);
        }

        static void handle(AchievementsPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientAchievements.update(m.entries);
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: profile statistics straight from the vanilla scoreboard counters. */
    public static void sendStats(ServerPlayer player) {
        var stats = player.getStats();
        int kills = stats.getValue(net.minecraft.stats.Stats.CUSTOM.get(
                net.minecraft.stats.Stats.PLAYER_KILLS));
        int deaths = stats.getValue(net.minecraft.stats.Stats.CUSTOM.get(
                net.minecraft.stats.Stats.DEATHS));
        int play = stats.getValue(net.minecraft.stats.Stats.CUSTOM.get(
                net.minecraft.stats.Stats.PLAY_TIME));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new StatsPacket(kills, deaths, play, com.coint.ui.data.BpData.getFirstJoin(player)));
    }

    public static final class StatsPacket {
        private final int kills, deaths, playTicks;
        private final long firstJoin;

        public StatsPacket(int kills, int deaths, int playTicks, long firstJoin) {
            this.kills = kills;
            this.deaths = deaths;
            this.playTicks = playTicks;
            this.firstJoin = firstJoin;
        }

        static void encode(StatsPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.kills);
            buf.writeVarInt(m.deaths);
            buf.writeVarInt(m.playTicks);
            buf.writeLong(m.firstJoin);
        }

        static StatsPacket decode(FriendlyByteBuf buf) {
            return new StatsPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readLong());
        }

        static void handle(StatsPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientStats.update(m.kills, m.deaths, m.playTicks, m.firstJoin);
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: the claim was refused because the inventory is full. */
    public static void denyClaim(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ClaimDeniedPacket());
    }

    public static final class ClaimDeniedPacket {
        public ClaimDeniedPacket() {}

        static void encode(ClaimDeniedPacket m, FriendlyByteBuf buf) { }

        static ClaimDeniedPacket decode(FriendlyByteBuf buf) { return new ClaimDeniedPacket(); }

        static void handle(ClaimDeniedPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientPopups.fireClaimDenied();
            ctx.get().setPacketHandled(true);
        }
    }

    /** Notification categories shared by the toast, the bell inbox and the poll module. */
    public static final int NOTIFY_NOTICE = 0;
    public static final int NOTIFY_ACHIEVEMENT = 1;
    public static final int NOTIFY_TRADE = 2;
    public static final int NOTIFY_PREMIUM = 3;
    public static final int NOTIFY_POLL = 4;
    public static final int NOTIFY_REWARD = 5;
    public static final int NOTIFY_SOUND_NONE = 2;

    /** S2C: free-form admin notification shown in the left zone and stored in the bell inbox. */
    public static void notify(ServerPlayer player, String text) {
        notify(player, text, NOTIFY_NOTICE);
    }

    public static void notify(ServerPlayer player, String text, int kind) {
        if (player == null || text == null || text.isBlank()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new NotificationPacket(text, 0, kind));
    }

    /** Same notification card, but silent (no notice chime). */
    public static void notifySilent(ServerPlayer player, String text, int kind) {
        if (player == null || text == null || text.isBlank()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new NotificationPacket(text, NOTIFY_SOUND_NONE, kind));
    }

    /** Achievement unlocked: same card, but with the achievement chime. */
    public static void notifyAchievement(ServerPlayer player, String text) {
        if (player == null || text == null || text.isBlank()) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new NotificationPacket(text, 1, NOTIFY_ACHIEVEMENT));
    }

    /** Same notification to everyone online. */
    public static void notifyAll(String text) {
        notifyAll(text, NOTIFY_NOTICE);
    }

    public static void notifyAll(String text, int kind) {
        if (text == null || text.isBlank()) return;
        CHANNEL.send(PacketDistributor.ALL.noArg(), new NotificationPacket(text, 0, kind));
    }

    public static final class NotificationPacket {
        private final String text;
        private final int sound;   // 0 = notice chime, 1 = achievement chime
        private final int kind;    // inbox category

        public NotificationPacket(String text, int sound, int kind) {
            this.text = text;
            this.sound = sound;
            this.kind = kind;
        }

        static void encode(NotificationPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.text, 512);
            buf.writeByte(m.sound);
            buf.writeByte(m.kind);
        }

        static NotificationPacket decode(FriendlyByteBuf buf) {
            return new NotificationPacket(buf.readUtf(512), buf.readByte(), buf.readByte());
        }

        static void handle(NotificationPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientNotifications.add(m.kind, m.text);
            com.coint.ui.client.NotificationToast.show(m.text, m.sound);
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: the player's own trade reputation counters. */
    public static void sendReputation(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        int[] scores = com.coint.ui.reputation.Reputation.get(player.getServer())
                .scores(player.getUUID());
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ReputationPacket(scores[0], scores[1]));
    }

    public static final class ReputationPacket {
        private final int up;
        private final int down;

        public ReputationPacket(int up, int down) {
            this.up = up;
            this.down = down;
        }

        static void encode(ReputationPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.up);
            buf.writeVarInt(m.down);
        }

        static ReputationPacket decode(FriendlyByteBuf buf) {
            return new ReputationPacket(buf.readVarInt(), buf.readVarInt());
        }

        static void handle(ReputationPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientReputation.update(m.up, m.down);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Ask the client to open the COINT menu. */
    public static void openUi(net.minecraft.server.level.ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenUiPacket());
    }

    /** S2C: open the ModernUI menu on the client. */
    public static final class OpenUiPacket {
        public OpenUiPacket() {}

        static void encode(OpenUiPacket m, FriendlyByteBuf buf) { }
        static OpenUiPacket decode(FriendlyByteBuf buf) { return new OpenUiPacket(); }

        static void handle(OpenUiPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.mui.MuiDashboard.open();
            ctx.get().setPacketHandled(true);
        }
    }

    // ---- C2S: ask the server to open the cosmetics menu --------------------
    /**
     * The cosmetics menu is server driven: its open packet carries the per-player access lists,
     * so the client cannot fake which cosmetics it may equip.
     */
    public static final class OpenCosmeticsPacket {
        public OpenCosmeticsPacket() {}

        static void encode(OpenCosmeticsPacket m, FriendlyByteBuf buf) {}

        static OpenCosmeticsPacket decode(FriendlyByteBuf buf) {
            return new OpenCosmeticsPacket();
        }

        static void handle(OpenCosmeticsPacket m, Supplier<NetworkEvent.Context> ctx) {
            // C2S packet: it is handled on the server, so no clientbound guard here.
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                boolean ok = com.coint.integration.CosmeticMenuLink.open(player);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: one quest just completed — the client shows a toast and plays the chime. */
    public static void questDone(ServerPlayer player, com.coint.ui.data.Quests.Done done) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new QuestDonePacket(done.metric(), done.xp(), done.weekly()));
    }

    public static final class QuestDonePacket {
        private final String metric;
        private final int xp;
        private final boolean weekly;

        public QuestDonePacket(String metric, int xp, boolean weekly) {
            this.metric = metric;
            this.xp = xp;
            this.weekly = weekly;
        }

        static void encode(QuestDonePacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.metric);
            buf.writeVarInt(m.xp);
            buf.writeBoolean(m.weekly);
        }

        static QuestDonePacket decode(FriendlyByteBuf buf) {
            return new QuestDonePacket(buf.readUtf(), buf.readVarInt(), buf.readBoolean());
        }

        static void handle(QuestDonePacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.HudToasts.push(com.coint.ui.client.QuestToast.DURATION,
                    () -> {
                        com.coint.ui.client.UiSounds.questComplete();
                        com.coint.ui.client.QuestToast.show(m.metric, m.xp);
                    });
            com.coint.ui.client.UiSounds.questComplete();
            com.coint.ui.client.ClientQuestEvents.fire(m.metric, m.xp, m.weekly);
            ctx.get().setPacketHandled(true);
        }
    }

    /** S2C: daily / weekly quest snapshot. */
    public static void sendQuests(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                QuestSyncPacket.of(com.coint.ui.data.Quests.snapshot(player)));
    }

    public static final class QuestSyncPacket {
        private final String day, week;
        private final int dailySeconds, weeklySeconds;
        private final java.util.List<com.coint.ui.data.Quests.Entry> daily, weekly;

        private QuestSyncPacket(String day, String week, int dailySeconds, int weeklySeconds,
                                java.util.List<com.coint.ui.data.Quests.Entry> daily,
                                java.util.List<com.coint.ui.data.Quests.Entry> weekly) {
            this.day = day; this.week = week;
            this.dailySeconds = dailySeconds; this.weeklySeconds = weeklySeconds;
            this.daily = daily; this.weekly = weekly;
        }

        static QuestSyncPacket of(com.coint.ui.data.Quests.Snapshot snap) {
            return new QuestSyncPacket(snap.day(), snap.week(), snap.dailySeconds(),
                    snap.weeklySeconds(), snap.daily(), snap.weekly());
        }

        static void encode(QuestSyncPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.day);
            buf.writeUtf(m.week);
            buf.writeVarInt(m.dailySeconds);
            buf.writeVarInt(m.weeklySeconds);
            writeEntries(buf, m.daily);
            writeEntries(buf, m.weekly);
        }

        private static void writeEntries(FriendlyByteBuf buf,
                                         java.util.List<com.coint.ui.data.Quests.Entry> list) {
            buf.writeVarInt(list.size());
            for (com.coint.ui.data.Quests.Entry e : list) {
                buf.writeUtf(e.id());
                buf.writeUtf(e.metric());
                buf.writeVarInt(e.target());
                buf.writeVarInt(e.progress());
                buf.writeBoolean(e.done());
            }
        }

        private static java.util.List<com.coint.ui.data.Quests.Entry> readEntries(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            if (n < 0 || n > 256) throw new IllegalArgumentException("bad quest list: " + n);
            java.util.List<com.coint.ui.data.Quests.Entry> out = new java.util.ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                out.add(new com.coint.ui.data.Quests.Entry(buf.readUtf(64), buf.readUtf(64),
                        buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
            }
            return out;
        }

        static QuestSyncPacket decode(FriendlyByteBuf buf) {
            String day = buf.readUtf();
            String week = buf.readUtf();
            int d = buf.readVarInt();
            int w = buf.readVarInt();
            java.util.List<com.coint.ui.data.Quests.Entry> daily = readEntries(buf);
            java.util.List<com.coint.ui.data.Quests.Entry> weekly = readEntries(buf);
            return new QuestSyncPacket(day, week, d, w, daily, weekly);
        }

        static void handle(QuestSyncPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.client.ClientQuests.update(m.day, m.week, m.dailySeconds,
                    m.weeklySeconds, m.daily, m.weekly);
            ctx.get().setPacketHandled(true);
        }
    }

    /** Push the current chest-defined reward pools to one player. */
    public static void sendRewards(net.minecraft.server.level.ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RewardsPacket());
    }

    /** Push the reward pools to everyone (after /cointbp create_*). */
    public static void broadcastRewards() {
        CHANNEL.send(PacketDistributor.ALL.noArg(), new RewardsPacket());
    }

    /** Event kinds sent to the client for sounds / popups. */
    public static final int FX_LEVEL_UP = 0;
    public static final int FX_PREMIUM = 1;
    public static final int FX_QUEST = 2;

    public static void fx(net.minecraft.server.level.ServerPlayer player, int kind) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FxPacket(kind));
    }

    /** S2C: play a sound and/or show a popup on the client. */
    public static final class FxPacket {
        private final int kind;

        public FxPacket(int kind) { this.kind = kind; }

        static void encode(FxPacket m, FriendlyByteBuf buf) { buf.writeInt(m.kind); }
        static FxPacket decode(FriendlyByteBuf buf) { return new FxPacket(buf.readInt()); }

        static void handle(FxPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            if (m.kind == FX_LEVEL_UP) {
                com.coint.ui.client.UiSounds.levelUp();
            } else if (m.kind == FX_PREMIUM) {
                com.coint.ui.client.HudToasts.push(com.coint.ui.client.PremiumToast.DURATION,
                        () -> {
                            com.coint.ui.client.UiSounds.premiumActivated();
                            com.coint.ui.client.PremiumToast.show();
                        });
            } else if (m.kind == FX_QUEST) {
                com.coint.ui.client.UiSounds.questComplete();
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static void sync(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncPacket(BpData.getLevel(player), BpData.getXp(player),
                        BpData.isPremium(player),
                        BpData.getClaimedTiers(player, false),
                        BpData.getClaimedTiers(player, true),
                        BpData.passiveXpToday(player), BpData.PASSIVE_DAY_CAP,
                        BpData.weekXp(player), BpData.WEEKLY_XP_SOFT_CAP));
    }

    // ---- S2C: full progress snapshot --------------------------------------
    public static final class SyncPacket {
        private final int level, xp;
        private final boolean premium;
        private final int[] claimedFree, claimedPrem;
        private final int passiveXp, passiveCap, weekXp, weekCap;

        public SyncPacket(int level, int xp, boolean premium,
                          int[] claimedFree, int[] claimedPrem,
                          int passiveXp, int passiveCap, int weekXp, int weekCap) {
            this.level = level; this.xp = xp; this.premium = premium;
            this.claimedFree = claimedFree; this.claimedPrem = claimedPrem;
            this.passiveXp = passiveXp; this.passiveCap = passiveCap;
            this.weekXp = weekXp; this.weekCap = weekCap;
        }

        static void encode(SyncPacket m, FriendlyByteBuf buf) {
            buf.writeInt(m.level); buf.writeInt(m.xp);
            buf.writeBoolean(m.premium);
            writeTiers(buf, m.claimedFree);
            writeTiers(buf, m.claimedPrem);
            buf.writeInt(m.passiveXp); buf.writeInt(m.passiveCap);
            buf.writeInt(m.weekXp); buf.writeInt(m.weekCap);
        }

        private static void writeTiers(FriendlyByteBuf buf, int[] tiers) {
            int[] src = tiers == null ? new int[0] : tiers;
            buf.writeVarInt(src.length);
            for (int tier : src) buf.writeVarInt(tier);
        }

        private static int[] readTiers(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            if (n < 0 || n > BpRewards.MAX_TIER) {
                throw new IllegalArgumentException("bad claimed tier count: " + n);
            }
            int[] out = new int[n];
            for (int i = 0; i < n; i++) out[i] = buf.readVarInt();
            return out;
        }

        static SyncPacket decode(FriendlyByteBuf buf) {
            return new SyncPacket(buf.readInt(), buf.readInt(), buf.readBoolean(),
                    readTiers(buf), readTiers(buf),
                    buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt());
        }

        static void handle(SyncPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            ClientBpCache.update(m.level, m.xp, m.premium, m.claimedFree, m.claimedPrem,
                    m.passiveXp, m.passiveCap, m.weekXp, m.weekCap);
            ctx.get().setPacketHandled(true);
        }
    }

    // ---- S2C: reward pools (from chests) -----------------------------------
    public static final class RewardsPacket {
        // 144 entries each; null = empty slot. Serialised as SNBT strings (keeps NBT).
        private boolean configured;
        private final String[] free = new String[com.coint.ui.data.RewardPools.SIZE];
        private final String[] prem = new String[com.coint.ui.data.RewardPools.SIZE];
        private final String seasonStart;
        private final String seasonEnd;

        /** Builds the packet from the current server-side pools. */
        public RewardsPacket() {
            this.configured = com.coint.ui.data.RewardPools.isConfigured();
            this.seasonStart = com.coint.ui.data.RewardPools.seasonStartIso();
            this.seasonEnd = com.coint.ui.data.RewardPools.seasonEndIso();
            for (int i = 1; i <= com.coint.ui.data.RewardPools.SIZE; i++) {
                free[i - 1] = snbt(com.coint.ui.data.RewardPools.free(i));
                prem[i - 1] = snbt(com.coint.ui.data.RewardPools.premium(i));
            }
        }

        private RewardsPacket(boolean configured, String seasonStart, String seasonEnd) {
            this.configured = configured;
            this.seasonStart = seasonStart;
            this.seasonEnd = seasonEnd;
        }

        private static String snbt(com.coint.ui.data.BpReward reward) {
            return reward == null ? null : reward.snbt();
        }

        static void encode(RewardsPacket m, FriendlyByteBuf buf) {
            buf.writeBoolean(m.configured);
            buf.writeUtf(m.seasonStart == null ? "" : m.seasonStart, 32);
            buf.writeUtf(m.seasonEnd == null ? "" : m.seasonEnd, 32);
            for (int i = 0; i < m.free.length; i++) put(buf, m.free[i]);
            for (int i = 0; i < m.prem.length; i++) put(buf, m.prem[i]);
        }

        private static void put(FriendlyByteBuf buf, String s) {
            buf.writeBoolean(s != null);
            if (s != null) buf.writeUtf(s);
        }

        private static String get(FriendlyByteBuf buf) {
            return buf.readBoolean() ? buf.readUtf() : null;
        }

        static RewardsPacket decode(FriendlyByteBuf buf) {
            boolean cfg = buf.readBoolean();
            String start = buf.readUtf(32);
            String end = buf.readUtf(32);
            RewardsPacket m = new RewardsPacket(cfg, start, end);
            for (int i = 0; i < m.free.length; i++) m.free[i] = get(buf);
            for (int i = 0; i < m.prem.length; i++) m.prem[i] = get(buf);
            return m;
        }

        static void handle(RewardsPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            com.coint.ui.data.BpReward[] f = new com.coint.ui.data.BpReward[m.free.length];
            com.coint.ui.data.BpReward[] p = new com.coint.ui.data.BpReward[m.prem.length];
            for (int i = 0; i < f.length; i++) {
                f[i] = com.coint.ui.data.BpReward.parse(m.free[i]);
                p[i] = com.coint.ui.data.BpReward.parse(m.prem[i]);
            }
            com.coint.ui.client.ClientRewards.update(f, p, m.configured,
                    m.seasonStart, m.seasonEnd);
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * Whether the main inventory can take the whole stack. Checked before adding anything:
     * {@code Inventory.add} may insert part of a stack and still report failure.
     */
    private static boolean hasRoom(ServerPlayer player, ItemStack stack) {
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        int remaining = stack.getCount();
        int max = Math.max(1, stack.getMaxStackSize());
        for (int i = 0; i < 36; i++) {
            ItemStack slot = inv.getItem(i);
            if (slot.isEmpty()) {
                remaining -= max;
            } else if (ItemStack.isSameItemSameTags(slot, stack)) {
                remaining -= Math.max(0, slot.getMaxStackSize() - slot.getCount());
            }
            if (remaining <= 0) return true;
        }
        return false;
    }

    // ---- C2S: claim a tier reward -----------------------------------------
    public static final class ClaimPacket {
        private final int tier;
        private final boolean premium;

        public ClaimPacket(int tier, boolean premium) {
            this.tier = tier; this.premium = premium;
        }

        static void encode(ClaimPacket m, FriendlyByteBuf buf) {
            buf.writeInt(m.tier); buf.writeBoolean(m.premium);
        }

        static ClaimPacket decode(FriendlyByteBuf buf) {
            return new ClaimPacket(buf.readInt(), buf.readBoolean());
        }

        static void handle(ClaimPacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                int tier = Math.max(1, Math.min(BpRewards.MAX_TIER, m.tier));
                // Premium rewards require the premium pass, and the level must be reached.
                if ((!m.premium || BpData.isPremium(player)) && BpData.getLevel(player) >= tier) {
                    // Full inventory / already claimed / empty slot are handled inside;
                    // a denied claim leaves the card claimable.
                    grantTier(player, tier, m.premium, false);
                }
            }
            ctx.get().setPacketHandled(true);
        }
    }
}
