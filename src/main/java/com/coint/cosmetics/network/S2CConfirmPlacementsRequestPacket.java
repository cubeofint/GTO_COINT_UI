package com.coint.cosmetics.network;

import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: "send me your tuned placements" (used by {@code debug confirm}). */
public final class S2CConfirmPlacementsRequestPacket {
    public S2CConfirmPlacementsRequestPacket() {
    }

    public S2CConfirmPlacementsRequestPacket(FriendlyByteBuf buf) {
    }

    public void encode(FriendlyByteBuf buf) {
    }

    public static void handle(S2CConfirmPlacementsRequestPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handleConfirmRequest();
            }
        });
        context.setPacketHandled(true);
    }
}
