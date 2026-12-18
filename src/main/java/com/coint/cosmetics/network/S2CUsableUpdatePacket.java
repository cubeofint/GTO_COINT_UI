package com.coint.cosmetics.network;

import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server to client: the availability lists (answer to one {@link C2SRequestUsablePacket}). */
public record S2CUsableUpdatePacket(List<String> allowedMedals, List<String> usable) {
    public S2CUsableUpdatePacket(FriendlyByteBuf buf) {
        this(read(buf), read(buf));
    }

    private static List<String> read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<String> values = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            values.add(buf.readUtf(64));
        }
        return values;
    }

    private static void write(FriendlyByteBuf buf, List<String> values) {
        List<String> list = values == null ? List.of() : values;
        buf.writeVarInt(list.size());
        for (String value : list) {
            buf.writeUtf(value, 64);
        }
    }

    public void encode(FriendlyByteBuf buf) {
        write(buf, this.allowedMedals);
        write(buf, this.usable);
    }

    public static void handle(S2CUsableUpdatePacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handleUsableUpdate(packet.allowedMedals(), packet.usable());
            }
        });
        context.setPacketHandled(true);
    }
}
