package com.coint.cosmetics.network;

import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server to client: the availability list (answer to one {@link C2SRequestUsablePacket}). */
public record S2CUsableUpdatePacket(List<String> usable) {
    public S2CUsableUpdatePacket(FriendlyByteBuf buf) {
        this(read(buf));
    }

    private static List<String> read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<String> values = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            values.add(buf.readUtf(64));
        }
        return values;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.usable.size());
        for (String value : this.usable) {
            buf.writeUtf(value, 64);
        }
    }

    public static void handle(S2CUsableUpdatePacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handleUsableUpdate(packet.usable());
            }
        });
        context.setPacketHandled(true);
    }
}
