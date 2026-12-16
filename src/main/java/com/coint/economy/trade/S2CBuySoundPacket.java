package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server → client: the purchase went through, play the notice chime. */
public record S2CBuySoundPacket() {

    public S2CBuySoundPacket(FriendlyByteBuf buf) {
        this();
    }

    public void encode(FriendlyByteBuf buf) {
    }

    public static void handle(S2CBuySoundPacket packet, Supplier<NetworkEvent.Context> ctx) {
        // Purchase popup and chat message stay; only the chime is muted.
        ctx.get().setPacketHandled(true);
    }
}
