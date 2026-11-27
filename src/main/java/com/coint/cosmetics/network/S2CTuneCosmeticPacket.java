package com.coint.cosmetics.network;

import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to client: dev tool for cosmetic placement. Either shows the XYZ axes for an item
 * (and prints the current values in chat) or applies new offset/scale values sent by the
 * {@code /cointcosmetics debug} command.
 */
public record S2CTuneCosmeticPacket(String itemId, boolean clear,
                                    float x, float y, float z, float scale) {
    public S2CTuneCosmeticPacket(FriendlyByteBuf buf) {
        this(buf.readUtf(64), buf.readBoolean(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(this.itemId, 64);
        buf.writeBoolean(this.clear);
        buf.writeFloat(this.x);
        buf.writeFloat(this.y);
        buf.writeFloat(this.z);
        buf.writeFloat(this.scale);
    }

    public static void handle(S2CTuneCosmeticPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handleTune(packet);
            }
        });
        context.setPacketHandled(true);
    }
}
