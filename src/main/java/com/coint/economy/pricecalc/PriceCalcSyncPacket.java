package com.coint.economy.pricecalc;

import com.coint.economy.network.EconomyNetwork;
import com.coint.economy.economy.PriceImporter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * C2S: results of a recipe-tree calculation performed on the client (EMI is client-side).
 *
 * <p>The server validates admin access, stores the values in its own
 * {@code computed_prices.json} and immediately rebuilds the economy price registry, so the
 * dashboard/market see the new prices without waiting for the file watcher.</p>
 */
public record PriceCalcSyncPacket(Map<String, PriceCalcResultEntry> prices) {

    public static void encode(PriceCalcSyncPacket packet, FriendlyByteBuf buf) {
        Map<String, PriceCalcResultEntry> map = packet.prices();
        buf.writeVarInt(map.size());
        for (Map.Entry<String, PriceCalcResultEntry> e : map.entrySet()) {
            buf.writeUtf(e.getKey(), 200);
            PriceCalcResultEntry value = e.getValue();
            buf.writeDouble(value.price());
            buf.writeUtf(value.recipeId() == null ? "" : value.recipeId(), 240);
        }
    }

    public static PriceCalcSyncPacket decode(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(buf.readVarInt(), 20_000));
        Map<String, PriceCalcResultEntry> map = new LinkedHashMap<>(size);
        for (int i = 0; i < size; i++) {
            String key = buf.readUtf(200);
            map.put(key, new PriceCalcResultEntry(buf.readDouble(), buf.readUtf(240)));
        }
        return new PriceCalcSyncPacket(map);
    }

    public static void handle(PriceCalcSyncPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        context.enqueueWork(() -> {
            if (player == null || !PriceCalcCommands.hasAccess(player)) return;
            PriceCalcStorage.putComputedPrices(packet.prices());
            PriceImporter.reload();
            EconomyNetwork.pushSnapshot(player);
        });
        context.setPacketHandled(true);
    }
}
