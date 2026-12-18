package com.coint.ui.network;

import com.coint.ui.CointUiMod;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseInventory;
import com.coint.ui.cases.CaseService;
import com.coint.ui.client.ClientCases;
import com.coint.ui.client.L10n;
import com.coint.ui.client.NotificationToast;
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

/** Network channel for virtual cases: list sync, open request, result and errors. */
public final class CaseNetwork {
    private static final String PROTOCOL = "6";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "cases"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private CaseNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(CaseListPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CaseListPacket::encode).decoder(CaseListPacket::decode)
                .consumerMainThread(CaseListPacket::handle).add();
        CHANNEL.messageBuilder(OpenCasePacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OpenCasePacket::encode).decoder(OpenCasePacket::decode)
                .consumerMainThread(OpenCasePacket::handle).add();
        CHANNEL.messageBuilder(CaseResultPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CaseResultPacket::encode).decoder(CaseResultPacket::decode)
                .consumerMainThread(CaseResultPacket::handle).add();
        CHANNEL.messageBuilder(CaseErrorPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CaseErrorPacket::encode).decoder(CaseErrorPacket::decode)
                .consumerMainThread(CaseErrorPacket::handle).add();
        CHANNEL.messageBuilder(ClaimCasePacket.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ClaimCasePacket::encode).decoder(ClaimCasePacket::decode)
                .consumerMainThread(ClaimCasePacket::handle).add();
        CHANNEL.messageBuilder(CaseClaimedPacket.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CaseClaimedPacket::encode).decoder(CaseClaimedPacket::decode)
                .consumerMainThread(CaseClaimedPacket::handle).add();
        CHANNEL.messageBuilder(CaseCatalogPacket.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CaseCatalogPacket::encode).decoder(CaseCatalogPacket::decode)
                .consumerMainThread(CaseCatalogPacket::handle).add();
    }

    /** Pushes the full case catalog (pools included) so the client showcase matches the server. */
    public static void syncCatalog(ServerPlayer player) {
        if (player == null) return;
        String json = CaseCatalog.toJson();
        int total = Math.max(1, (json.length() + CaseCatalogPacket.CHUNK - 1) / CaseCatalogPacket.CHUNK);
        if (total > 64) {
            CointUiMod.LOGGER.warn("[Cases] catalog too large to sync: {} chars", json.length());
            total = 64;
        }
        for (int i = 0; i < total; i++) {
            int from = i * CaseCatalogPacket.CHUNK;
            int to = Math.min(json.length(), from + CaseCatalogPacket.CHUNK);
            if (from >= json.length()) break;
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new CaseCatalogPacket(i, total, json.substring(from, to)));
        }
    }

    public static void sync(ServerPlayer player) {
        if (player == null) return;
        List<Entry> entries = new ArrayList<>();
        for (var def : CaseCatalog.all()) {
            entries.add(new Entry(def.id, CaseInventory.count(player, def.id),
                    CaseInventory.pity(player, def.id)));
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CaseListPacket(entries));
    }

    public static void result(ServerPlayer player, String caseId, ItemStack reward,
                              int index, List<ItemStack> reel, int remaining,
                              boolean guaranteed) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new CaseResultPacket(caseId, reward, index, reel, remaining, guaranteed));
    }

    public static void error(ServerPlayer player, String message) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new CaseErrorPacket(message == null ? "Ошибка кейса." : message));
    }

    public static void open(String caseId) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new OpenCasePacket(caseId));
    }

    public static void claim(String caseId) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new ClaimCasePacket(caseId));
    }

    public static void claimed(ServerPlayer player, String caseId) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new CaseClaimedPacket(caseId));
    }

    public record Entry(String id, int count, int pity) {
    }

    public static final class CaseCatalogPacket {
        /** Characters per packet: writeUtf limits the string to 32767 characters. */
        static final int CHUNK = 16000;

        /** Client-side reassembly buffer. */
        private static final StringBuilder BUFFER = new StringBuilder();
        private static int expectedParts;
        private static int receivedParts;

        private final int index;
        private final int total;
        private final String chunk;

        public CaseCatalogPacket(int index, int total, String chunk) {
            this.index = Math.max(0, index);
            this.total = Math.max(1, total);
            this.chunk = chunk == null ? "" : chunk;
        }

        static void encode(CaseCatalogPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.index);
            buf.writeVarInt(packet.total);
            buf.writeUtf(packet.chunk, CHUNK);
        }

        static CaseCatalogPacket decode(FriendlyByteBuf buf) {
            return new CaseCatalogPacket(buf.readVarInt(), buf.readVarInt(), buf.readUtf(CHUNK));
        }

        static void handle(CaseCatalogPacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (!context.getDirection().getReceptionSide().isClient()) {
                context.setPacketHandled(true);
                return;
            }
            context.enqueueWork(() -> acceptPart(packet.index, packet.total, packet.chunk));
            context.setPacketHandled(true);
        }

        private static synchronized void acceptPart(int index, int total, String chunk) {
            if (index < 0 || total < 1 || total > 64) {
                BUFFER.setLength(0);
                expectedParts = 0;
                receivedParts = 0;
                return;
            }
            if (index == 0 || total != expectedParts) {
                BUFFER.setLength(0);
                expectedParts = total;
                receivedParts = 0;
            }
            if ((long) BUFFER.length() + chunk.length() > 2_000_000L) {
                BUFFER.setLength(0);
                expectedParts = 0;
                receivedParts = 0;
                return;
            }
            BUFFER.append(chunk);
            receivedParts++;
            if (receivedParts >= expectedParts) {
                String json = BUFFER.toString();
                BUFFER.setLength(0);
                expectedParts = 0;
                receivedParts = 0;
                CaseCatalog.applyJson(json);
                ClientCases.catalogChanged();
            }
        }
    }

    public static final class CaseListPacket {
        private final List<Entry> entries;

        public CaseListPacket(List<Entry> entries) {
            this.entries = entries == null ? List.of() : List.copyOf(entries);
        }

        static void encode(CaseListPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entries.size());
            for (Entry entry : packet.entries) {
                buf.writeUtf(entry.id(), 64);
                buf.writeVarInt(Math.max(0, entry.count()));
                buf.writeVarInt(Math.max(0, entry.pity()));
            }
        }

        static CaseListPacket decode(FriendlyByteBuf buf) {
            int rawSize = buf.readVarInt();
            if (rawSize < 0) rawSize = 0;
            int size = Math.min(rawSize, 256);
            List<Entry> entries = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                entries.add(new Entry(buf.readUtf(64), buf.readVarInt(), buf.readVarInt()));
            }
            return new CaseListPacket(entries);
        }

        static void handle(CaseListPacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (!context.getDirection().getReceptionSide().isClient()) {
                context.setPacketHandled(true);
                return;
            }
            context.enqueueWork(() -> {
                boolean hadSnapshot = ClientCases.initialized();
                java.util.Map<String, Integer> before = new java.util.HashMap<>();
                if (hadSnapshot) {
                    for (ClientCases.Entry old : ClientCases.entries()) {
                        before.put(old.id(), old.count());
                    }
                }
                List<ClientCases.Entry> entries = new ArrayList<>(packet.entries.size());
                List<String> gained = new ArrayList<>();
                for (Entry entry : packet.entries) {
                    entries.add(new ClientCases.Entry(entry.id(), entry.count(), entry.pity()));
                    if (!hadSnapshot) continue;
                    int oldCount = before.getOrDefault(entry.id(), 0);
                    int delta = entry.count() - oldCount;
                    if (delta <= 0) continue;
                    var def = CaseCatalog.byId(entry.id());
                    String name = def != null && def.name != null && !def.name.isBlank()
                            ? def.name : entry.id();
                    gained.add(delta == 1 ? name : name + " ×" + delta);
                }
                ClientCases.apply(entries);
                if (!gained.isEmpty()) {
                    NotificationToast.show(L10n.tr("coint_ui.cases.received",
                            String.join(", ", gained)), 0);
                }
            });
            context.setPacketHandled(true);
        }
    }

    public static final class OpenCasePacket {
        private final String caseId;

        public OpenCasePacket(String caseId) {
            this.caseId = caseId == null ? "" : caseId;
        }

        static void encode(OpenCasePacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.caseId, 64);
        }

        static OpenCasePacket decode(FriendlyByteBuf buf) {
            return new OpenCasePacket(buf.readUtf(64));
        }

        static void handle(OpenCasePacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) return;
                if (!com.coint.economy.trade.PacketGuard.allow(player, "case-open", 350L)) return;
                CaseService.open(player, packet.caseId);
            });
            context.setPacketHandled(true);
        }
    }

    public static final class CaseResultPacket {
        private final String caseId;
        private final ItemStack reward;
        private final int index;
        private final List<ItemStack> reel;
        private final int remaining;
        private final boolean guaranteed;

        public CaseResultPacket(String caseId, ItemStack reward, int index,
                                List<ItemStack> reel, int remaining, boolean guaranteed) {
            this.caseId = caseId == null ? "" : caseId;
            this.reward = reward == null ? ItemStack.EMPTY : reward.copy();
            this.index = Math.max(0, index);
            this.reel = reel == null ? List.of() : List.copyOf(reel);
            this.remaining = Math.max(0, remaining);
            this.guaranteed = guaranteed;
        }

        static void encode(CaseResultPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.caseId, 64);
            buf.writeItem(packet.reward);
            buf.writeVarInt(packet.index);
            buf.writeVarInt(packet.reel.size());
            for (ItemStack stack : packet.reel) buf.writeItem(stack);
            buf.writeVarInt(packet.remaining);
            buf.writeBoolean(packet.guaranteed);
        }

        static CaseResultPacket decode(FriendlyByteBuf buf) {
            String caseId = buf.readUtf(64);
            ItemStack reward = buf.readItem();
            int index = buf.readVarInt();
            int rawSize = buf.readVarInt();
            if (rawSize < 0) rawSize = 0;
            int size = Math.min(rawSize, 256);
            List<ItemStack> reel = new ArrayList<>(size);
            for (int i = 0; i < size; i++) reel.add(buf.readItem());
            int remaining = buf.readVarInt();
            boolean guaranteed = buf.readBoolean();
            return new CaseResultPacket(caseId, reward, index, reel, remaining, guaranteed);
        }

        static void handle(CaseResultPacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (!context.getDirection().getReceptionSide().isClient()) {
                context.setPacketHandled(true);
                return;
            }
            context.enqueueWork(() -> ClientCases.applyResult(new ClientCases.Result(
                    packet.caseId, packet.reward, packet.index, packet.reel, packet.remaining,
                    packet.guaranteed)));
            context.setPacketHandled(true);
        }
    }

    public static final class CaseErrorPacket {
        private final String message;

        public CaseErrorPacket(String message) {
            this.message = message == null ? "Ошибка кейса." : message;
        }

        static void encode(CaseErrorPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.message, 256);
        }

        static CaseErrorPacket decode(FriendlyByteBuf buf) {
            return new CaseErrorPacket(buf.readUtf(256));
        }

        static void handle(CaseErrorPacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (!context.getDirection().getReceptionSide().isClient()) {
                context.setPacketHandled(true);
                return;
            }
            context.enqueueWork(() -> {
                ClientCases.applyError(packet.message);
                if (net.minecraft.client.Minecraft.getInstance().screen == null) {
                    NotificationToast.show(packet.message);
                }
            });
            context.setPacketHandled(true);
        }
    }

    public static final class ClaimCasePacket {
        private final String caseId;

        public ClaimCasePacket(String caseId) {
            this.caseId = caseId == null ? "" : caseId;
        }

        static void encode(ClaimCasePacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.caseId, 64);
        }

        static ClaimCasePacket decode(FriendlyByteBuf buf) {
            return new ClaimCasePacket(buf.readUtf(64));
        }

        static void handle(ClaimCasePacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) return;
                if (!com.coint.economy.trade.PacketGuard.allow(player, "case-claim", 200L)) return;
                CaseService.claim(player, packet.caseId);
            });
            context.setPacketHandled(true);
        }
    }

    public static final class CaseClaimedPacket {
        private final String caseId;

        public CaseClaimedPacket(String caseId) {
            this.caseId = caseId == null ? "" : caseId;
        }

        static void encode(CaseClaimedPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.caseId, 64);
        }

        static CaseClaimedPacket decode(FriendlyByteBuf buf) {
            return new CaseClaimedPacket(buf.readUtf(64));
        }

        static void handle(CaseClaimedPacket packet, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            if (!context.getDirection().getReceptionSide().isClient()) {
                context.setPacketHandled(true);
                return;
            }
            context.enqueueWork(() -> ClientCases.applyClaimed(packet.caseId));
            context.setPacketHandled(true);
        }
    }
}
