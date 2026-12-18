package com.coint.cosmetics.network;

import com.coint.cosmetics.config.ServerPlacements;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Client to server: the tuner's values, promoted to the server-wide placement file.
 * Only creative players may confirm, and everyone online gets the new values immediately.
 */
public record C2SConfirmPlacementsPacket(Map<String, float[]> placements) {
    public C2SConfirmPlacementsPacket(FriendlyByteBuf buf) {
        this(read(buf));
    }

    private static Map<String, float[]> read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > 512) {
            throw new IllegalArgumentException("bad placement count: " + count);
        }
        Map<String, float[]> map = new HashMap<>();
        for (int i = 0; i < count; i++) {
            String id = buf.readUtf(64);
            if (!id.matches("[a-z0-9_:.@-]{1,64}")) continue;
            float[] values = new float[7];
            boolean finite = true;
            for (int v = 0; v < 7; v++) {
                values[v] = buf.readFloat();
                finite &= Float.isFinite(values[v]);
            }
            if (finite && values[6] > 0.001F && values[6] <= 100F) {
                map.put(id, values);
            }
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

    public static void handle(C2SConfirmPlacementsPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        if (player != null && (player.hasPermissions(2) || player.isCreative())) {
            if (packet.placements() == null || packet.placements().size() > 512) {
                context.setPacketHandled(true);
                return;
            }
            ServerPlacements.putAll(packet.placements());
            S2CSyncPlacementsPacket sync = S2CSyncPlacementsPacket.current();
            CosmeticNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), sync);
            player.displayClientMessage(Component.literal("[XYZ] Saved " + packet.placements().size()
                    + " placement(s) for all players").withStyle(ChatFormatting.GREEN), false);
        }
        context.setPacketHandled(true);
    }
}
