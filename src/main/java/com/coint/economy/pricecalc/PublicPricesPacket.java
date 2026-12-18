package com.coint.economy.pricecalc;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * S2C: public "minimum" unit prices (base price calculator values) for every item.
 *
 * <p>Only the values every player is allowed to see are sent; the precise calculated
 * prices stay in the admin-only layer.</p>
 */
public record PublicPricesPacket(Map<String, Long> prices) {

    public static void encode(PublicPricesPacket packet, FriendlyByteBuf buf) {
        Map<String, Long> map = packet.prices();
        buf.writeVarInt(map.size());
        for (Map.Entry<String, Long> e : map.entrySet()) {
            buf.writeUtf(e.getKey(), 200);
            buf.writeVarLong(Math.max(0L, e.getValue()));
        }
    }

    public static PublicPricesPacket decode(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(buf.readVarInt(), 50_000));
        Map<String, Long> map = new LinkedHashMap<>(size);
        for (int i = 0; i < size; i++) {
            map.put(buf.readUtf(200), buf.readVarLong());
        }
        return new PublicPricesPacket(map);
    }

    public static void handle(PublicPricesPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        if (!context.getDirection().getReceptionSide().isClient()) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> PublicPrices.apply(packet.prices()));
        context.setPacketHandled(true);
    }
}
