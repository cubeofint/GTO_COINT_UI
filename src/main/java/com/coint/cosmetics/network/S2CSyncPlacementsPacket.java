package com.coint.cosmetics.network;

import com.coint.cosmetics.config.ServerPlacements;
import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Server to client: all confirmed placements (config/coint_cosmetics_placements.json).
 * Sent on login and after {@code /cointcosmetics debug confirm}.
 */
public record S2CSyncPlacementsPacket(Map<String, float[]> placements) {
    public S2CSyncPlacementsPacket(FriendlyByteBuf buf) {
        this(read(buf));
    }

    private static Map<String, float[]> read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > 512) throw new IllegalArgumentException("bad placements: " + count);
        Map<String, float[]> map = new HashMap<>();
        for (int i = 0; i < count; i++) {
            String id = buf.readUtf(64);
            float[] values = new float[7];
            for (int v = 0; v < 7; v++) {
                values[v] = buf.readFloat();
            }
            map.put(id, values);
        }
        return map;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.placements.size());
        for (Map.Entry<String, float[]> entry : this.placements.entrySet()) {
            buf.writeUtf(entry.getKey(), 64);
            float[] values = entry.getValue();
            for (int i = 0; i < 7; i++) {
                buf.writeFloat(values[i]);
            }
        }
    }

    /** Builds the packet from the server-side store. */
    public static S2CSyncPlacementsPacket current() {
        return new S2CSyncPlacementsPacket(ServerPlacements.all());
    }

    public static void handle(S2CSyncPlacementsPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handlePlacementSync(packet.placements());
            }
        });
        context.setPacketHandled(true);
    }
}
