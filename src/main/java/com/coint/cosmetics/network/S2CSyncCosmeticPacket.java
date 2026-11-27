package com.coint.cosmetics.network;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server to client: every cosmetic worn by {@code playerId}, keyed by category.
 */
public record S2CSyncCosmeticPacket(UUID playerId, Map<CosmeticCategory, ItemStack> worn) {
    public S2CSyncCosmeticPacket(FriendlyByteBuf buf) {
        this(buf.readUUID(), read(buf));
    }

    private static Map<CosmeticCategory, ItemStack> read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        Map<CosmeticCategory, ItemStack> worn = new EnumMap<>(CosmeticCategory.class);
        for (int i = 0; i < count; i++) {
            CosmeticCategory category = CosmeticCategory.byId(buf.readUtf(32));
            if (category != null) {
                worn.put(category, buf.readItem());
            }
        }
        return worn;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUUID(this.playerId);
        buf.writeVarInt(this.worn.size());
        this.worn.forEach((category, stack) -> {
            buf.writeUtf(category.id(), 32);
            buf.writeItem(stack);
        });
    }

    public static void handle(S2CSyncCosmeticPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handleSync(packet);
            }
        });
        context.setPacketHandled(true);
    }
}
