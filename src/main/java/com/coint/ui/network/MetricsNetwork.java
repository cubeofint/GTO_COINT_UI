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

/** Admin metrics screen: the server answers {@code /coint metrics} with the UI snapshot JSON. */
public final class MetricsNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "metrics"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private MetricsNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(MetricsDataPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MetricsDataPacket::encode).decoder(MetricsDataPacket::decode)
                .consumerMainThread(MetricsDataPacket::handle).add();
    }

    public static void send(ServerPlayer player, String json) {
        if (player == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MetricsDataPacket(json));
    }

    public static final class MetricsDataPacket {
        private final String json;

        public MetricsDataPacket(String json) {
            this.json = json;
        }

        static void encode(MetricsDataPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.json, 4_000_000);
        }

        static MetricsDataPacket decode(FriendlyByteBuf buf) {
            return new MetricsDataPacket(buf.readUtf(4_000_000));
        }

        static void handle(MetricsDataPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().setPacketHandled(true);
            if (!ctx.get().getDirection().getReceptionSide().isClient()) return;
            com.coint.ui.client.mui.MuiDashboard.openMetrics(packet.json);
        }
    }
}
