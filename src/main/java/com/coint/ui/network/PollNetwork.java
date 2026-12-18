package com.coint.ui.network;

import com.coint.ui.CointUiMod;
import com.coint.ui.polls.PollDraft;
import com.coint.ui.polls.PollPayload;
import com.coint.ui.polls.PollView;
import com.coint.ui.polls.Polls;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.function.Supplier;

/**
 * Dedicated channel for the poll module: list snapshots, votes and the in-game builder.
 *
 * <p>Kept apart from {@link BpNetwork} so the poll protocol can evolve without dragging the
 * battle-pass packet version along.</p>
 */
public final class PollNetwork {
    private static final String PROTOCOL = "1";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "polls"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private PollNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(S2CListPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CListPacket::encode).decoder(S2CListPacket::decode)
                .consumerMainThread(S2CListPacket::handle).add();
        CHANNEL.messageBuilder(C2SVotePacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SVotePacket::encode).decoder(C2SVotePacket::decode)
                .consumerMainThread(C2SVotePacket::handle).add();
        CHANNEL.messageBuilder(C2SCreatePacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SCreatePacket::encode).decoder(C2SCreatePacket::decode)
                .consumerMainThread(C2SCreatePacket::handle).add();
        CHANNEL.messageBuilder(C2SRequestPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SRequestPacket::encode).decoder(C2SRequestPacket::decode)
                .consumerMainThread(C2SRequestPacket::handle).add();
        CHANNEL.messageBuilder(S2CBuildPacket.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CBuildPacket::encode).decoder(S2CBuildPacket::decode)
                .consumerMainThread(S2CBuildPacket::handle).add();
    }

    /* ------------------------------------------------------------------- S2C */

    public static void sendList(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        PollPayload payload = new PollPayload();
        List<PollView> views = Polls.views(player, player.getServer());
        payload.polls = views;
        payload.canManage = player.hasPermissions(2);
        String json = GSON.toJson(payload);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new S2CListPacket(json));
    }

    public static final class S2CListPacket {
        private final String json;

        public S2CListPacket(String json) {
            this.json = json == null ? "" : json;
        }

        static void encode(S2CListPacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.json, 262144);
        }

        static S2CListPacket decode(FriendlyByteBuf buf) {
            return new S2CListPacket(buf.readUtf(262144));
        }

        static void handle(S2CListPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getDirection().getReceptionSide().isClient()) {
                com.coint.ui.client.ClientPolls.apply(m.json);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /* -------------------------------------------------------------- C2S vote */

    public static void vote(String pollId, int mask) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SVotePacket(pollId, mask));
    }

    public static final class C2SVotePacket {
        private final String pollId;
        private final int mask;

        public C2SVotePacket(String pollId, int mask) {
            this.pollId = pollId == null ? "" : pollId;
            this.mask = mask;
        }

        static void encode(C2SVotePacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.pollId, 32);
            buf.writeVarInt(m.mask);
        }

        static C2SVotePacket decode(FriendlyByteBuf buf) {
            return new C2SVotePacket(buf.readUtf(32), buf.readVarInt());
        }

        static void handle(C2SVotePacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player != null && player.getServer() != null) {
                int code = Polls.vote(player, m.pollId, m.mask, player.getServer());
                if (code != Polls.VOTE_OK) {
                    String text = switch (code) {
                        case Polls.VOTE_UNKNOWN -> "Опрос не найден.";
                        case Polls.VOTE_CLOSED -> "Опрос уже завершён.";
                        case Polls.VOTE_BAD_MASK -> "Выберите вариант ответа.";
                        case Polls.VOTE_AUDIENCE -> "Этот опрос только для COINT PREMIUM.";
                        case Polls.VOTE_ALREADY -> "Вы уже голосовали в этом опросе.";
                        default -> "Не удалось сохранить голос.";
                    };
                    BpNetwork.notify(player, text, BpNetwork.NOTIFY_POLL);
                    sendList(player);
                }
            }
            context.setPacketHandled(true);
        }
    }

    /* ------------------------------------------------------------ C2S create */

    public static void create(String json) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SCreatePacket(json));
    }

    public static final class C2SCreatePacket {
        private final String json;

        public C2SCreatePacket(String json) {
            this.json = json == null ? "" : json;
        }

        static void encode(C2SCreatePacket m, FriendlyByteBuf buf) {
            buf.writeUtf(m.json, 8192);
        }

        static C2SCreatePacket decode(FriendlyByteBuf buf) {
            return new C2SCreatePacket(buf.readUtf(8192));
        }

        static void handle(C2SCreatePacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player != null && player.getServer() != null) {
                if (!player.hasPermissions(2)) {
                    BpNetwork.notify(player, "Создавать опросы может только администрация.",
                            BpNetwork.NOTIFY_POLL);
                } else {
                    createFromDraft(player, m.json);
                }
            }
            context.setPacketHandled(true);
        }
    }

    private static void createFromDraft(ServerPlayer player, String json) {
        PollDraft draft;
        try {
            draft = GSON.fromJson(json, PollDraft.class);
        } catch (Throwable throwable) {
            draft = null;
        }
        if (draft == null) {
            BpNetwork.notify(player, "Не удалось прочитать опрос.", BpNetwork.NOTIFY_POLL);
            return;
        }
        String title = draft.title == null ? "" : draft.title.trim();
        if (title.isEmpty() || title.length() > 120) {
            BpNetwork.notify(player, "Вопрос: от 1 до 120 символов.", BpNetwork.NOTIFY_POLL);
            return;
        }
        java.util.List<String> options = new java.util.ArrayList<>();
        if (draft.options != null) {
            for (String option : draft.options) {
                if (option == null) continue;
                String value = option.trim();
                if (value.isEmpty()) continue;
                if (value.length() > 96) value = value.substring(0, 96);
                options.add(value);
                if (options.size() >= 8) break;
            }
        }
        if (options.size() < 2) {
            BpNetwork.notify(player, "Нужно минимум два варианта ответа.", BpNetwork.NOTIFY_POLL);
            return;
        }
        int minutes = Math.max(0, Math.min(60 * 24 * 30, draft.minutes));
        com.coint.ui.polls.Poll poll = Polls.createAndOpen(player, title, draft.description,
                options, draft.multi, draft.anonymous, draft.live, true, minutes, draft.audience);
        BpNetwork.notify(player, "Опрос создан: " + poll.cleanTitle(), BpNetwork.NOTIFY_POLL);
    }

    /* ------------------------------------------------------------ C2S request */

    public static void request() {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SRequestPacket());
    }

    public static final class C2SRequestPacket {
        public C2SRequestPacket() {}

        static void encode(C2SRequestPacket m, FriendlyByteBuf buf) { }

        static C2SRequestPacket decode(FriendlyByteBuf buf) {
            return new C2SRequestPacket();
        }

        static void handle(C2SRequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context context = ctx.get();
            ServerPlayer player = context.getSender();
            if (player != null) sendList(player);
            context.setPacketHandled(true);
        }
    }

    /* ------------------------------------------------------------- S2C builder */

    public static void openBuilder(ServerPlayer player) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new S2CBuildPacket());
    }

    public static final class S2CBuildPacket {
        public S2CBuildPacket() {}

        static void encode(S2CBuildPacket m, FriendlyByteBuf buf) { }

        static S2CBuildPacket decode(FriendlyByteBuf buf) {
            return new S2CBuildPacket();
        }

        static void handle(S2CBuildPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (ctx.get().getDirection().getReceptionSide().isClient()) {
                com.coint.ui.client.mui.DesignFragment.requestPollBuilder();
            }
            ctx.get().setPacketHandled(true);
        }
    }
}
