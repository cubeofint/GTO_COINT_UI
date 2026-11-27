package com.coint.cosmetics.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: ask for the availability list. Sent once when a menu was opened by another
 * mod without the list, not polled.
 */
public final class C2SRequestUsablePacket {
    public C2SRequestUsablePacket() {
    }

    public C2SRequestUsablePacket(FriendlyByteBuf buf) {
    }

    public void encode(FriendlyByteBuf buf) {
    }

    public static void handle(C2SRequestUsablePacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            CosmeticNetwork.sendUsable(player);
        }
        context.setPacketHandled(true);
    }
}
