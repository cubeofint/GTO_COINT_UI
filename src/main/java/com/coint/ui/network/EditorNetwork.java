package com.coint.ui.network;

import com.coint.ui.CointUiMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** Opens the client-side recipe editor screens from server commands (works on remote servers). */
public final class EditorNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "editor"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private EditorNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(OpenGtEditorPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenGtEditorPacket::encode).decoder(OpenGtEditorPacket::decode)
                .consumerMainThread(OpenGtEditorPacket::handle).add();
        CHANNEL.messageBuilder(OpenWorkbenchEditorPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenWorkbenchEditorPacket::encode).decoder(OpenWorkbenchEditorPacket::decode)
                .consumerMainThread(OpenWorkbenchEditorPacket::handle).add();
    }

    public static void openGtEditor(ServerPlayer player) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenGtEditorPacket());
    }

    public static void openWorkbenchEditor(ServerPlayer player, int tier) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenWorkbenchEditorPacket(tier));
    }

    public static final class OpenGtEditorPacket {
        public OpenGtEditorPacket() {
        }

        static void encode(OpenGtEditorPacket packet, FriendlyByteBuf buf) {
        }

        static OpenGtEditorPacket decode(FriendlyByteBuf buf) {
            return new OpenGtEditorPacket();
        }

        static void handle(OpenGtEditorPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().setPacketHandled(true);
            if (!ctx.get().getDirection().getReceptionSide().isClient()) return;
            com.coint.ui.client.editor.GtRecipeEditorClient.open();
        }
    }

    public static final class OpenWorkbenchEditorPacket {
        private final int tier;

        public OpenWorkbenchEditorPacket(int tier) {
            this.tier = tier;
        }

        static void encode(OpenWorkbenchEditorPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.tier);
        }

        static OpenWorkbenchEditorPacket decode(FriendlyByteBuf buf) {
            return new OpenWorkbenchEditorPacket(buf.readVarInt());
        }

        static void handle(OpenWorkbenchEditorPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().setPacketHandled(true);
            if (!ctx.get().getDirection().getReceptionSide().isClient()) return;
            com.coint.ui.client.editor.RecipeEditorClient.open(packet.tier);
        }
    }
}
