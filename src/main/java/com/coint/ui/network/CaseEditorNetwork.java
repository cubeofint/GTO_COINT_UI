package com.coint.ui.network;

import com.coint.ui.CointUiMod;
import com.coint.ui.cases.CaseCatalog;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Network channel for the graphical case editor (OP 2 only). */
public final class CaseEditorNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "case_editor"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);
    private static final int MAX_JSON = 4_000_000;

    private CaseEditorNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OpenPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenPacket::encode).decoder(OpenPacket::decode)
                .consumerMainThread(OpenPacket::handle).add();
        CHANNEL.messageBuilder(SavePacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SavePacket::encode).decoder(SavePacket::decode)
                .consumerMainThread(SavePacket::handle).add();
        CHANNEL.messageBuilder(ResultPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ResultPacket::encode).decoder(ResultPacket::decode)
                .consumerMainThread(ResultPacket::handle).add();
    }

    /** Server: open/refresh the editor on an authorized player's client. */
    public static void open(ServerPlayer player) {
        if (player == null || !player.hasPermissions(2)) return;
        try {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new OpenPacket(CaseCatalog.editorJson()));
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[Case Editor] open failed: {}", t.toString());
        }
    }

    /** Client: send the edited draft to the server. */
    public static void save(String json) {
        CHANNEL.sendToServer(new SavePacket(json));
    }

    private static boolean clientbound(NetworkEvent.Context ctx) {
        if (ctx.getDirection().getReceptionSide().isClient()) return true;
        ctx.setPacketHandled(true);
        return false;
    }

    public static final class OpenPacket {
        private final String json;

        public OpenPacket(String json) { this.json = json == null ? "" : json; }

        static void encode(OpenPacket m, FriendlyByteBuf buf) { buf.writeUtf(m.json, MAX_JSON); }

        static OpenPacket decode(FriendlyByteBuf buf) { return new OpenPacket(buf.readUtf(MAX_JSON)); }

        static void handle(OpenPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            ctx.get().setPacketHandled(true);
            com.coint.ui.client.mui.MuiDashboard.openCaseEditor(m.json);
        }
    }

    public static final class SavePacket {
        private final String json;

        public SavePacket(String json) { this.json = json == null ? "" : json; }

        static void encode(SavePacket m, FriendlyByteBuf buf) { buf.writeUtf(m.json, MAX_JSON); }

        static SavePacket decode(FriendlyByteBuf buf) { return new SavePacket(buf.readUtf(MAX_JSON)); }

        static void handle(SavePacket m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                List<String> errors;
                if (!player.hasPermissions(2)) {
                    errors = List.of("Недостаточно прав для редактирования кейсов");
                } else {
                    errors = CaseCatalog.applyEditor(m.json);
                    if (errors.isEmpty()) {
                        var server = player.getServer();
                        if (server != null) {
                            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                                CaseNetwork.syncCatalog(online);
                                CaseNetwork.sync(online);
                            }
                        }
                    }
                }
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new ResultPacket(errors, CaseCatalog.editorJson()));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class ResultPacket {
        private final List<String> errors;
        private final String json;

        public ResultPacket(List<String> errors, String json) {
            this.errors = errors == null ? List.of() : new ArrayList<>(errors);
            this.json = json == null ? "" : json;
        }

        static void encode(ResultPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.errors.size());
            for (String error : m.errors) buf.writeUtf(error == null ? "" : error, 512);
            buf.writeUtf(m.json, MAX_JSON);
        }

        static ResultPacket decode(FriendlyByteBuf buf) {
            int n = Math.max(0, Math.min(64, buf.readVarInt()));
            List<String> errors = new ArrayList<>(n);
            for (int i = 0; i < n; i++) errors.add(buf.readUtf(512));
            return new ResultPacket(errors, buf.readUtf(MAX_JSON));
        }

        static void handle(ResultPacket m, Supplier<NetworkEvent.Context> ctx) {
            if (!clientbound(ctx.get())) return;
            ctx.get().setPacketHandled(true);
            com.coint.ui.client.mui.CaseEditorFragment.result(m.errors, m.json);
        }
    }
}
