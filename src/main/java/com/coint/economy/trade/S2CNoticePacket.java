package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server → client: a short message for the in-terminal notice bar. */
public record S2CNoticePacket(String text, boolean error) {

    public S2CNoticePacket(FriendlyByteBuf buf) {
        this(buf.readUtf(256), buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(TradeText.clean(text, 200), 256);
        buf.writeBoolean(error);
    }

    public static void handle(S2CNoticePacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                com.coint.economy.client.mui.ClientNoticeData.set(
                        new com.coint.economy.client.mui.ClientNoticeData.Notice(
                                packet.text(), packet.error(), System.currentTimeMillis()));
            }
        });
        context.setPacketHandled(true);
    }
}
