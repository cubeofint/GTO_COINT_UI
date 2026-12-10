package com.coint.cosmetics.network;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticVariants;
import com.coint.cosmetics.slot.CosmeticSlots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

/**
 * C2S: the wearer toggles the wing trail. The flag is written onto the equipped cosmetic stack,
 * so every client sees the same choice instead of following its own local setting.
 */
public record C2SSetTrailPacket(String itemId, boolean enabled) {
    public C2SSetTrailPacket(FriendlyByteBuf buf) {
        this(buf.readUtf(48), buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(itemId == null ? "" : itemId, 48);
        buf.writeBoolean(enabled);
    }

    public static void handle(C2SSetTrailPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            ItemStack worn = CosmeticSlots.get(player, CosmeticCategory.BACK);
            if (!worn.isEmpty() && matches(worn, packet.itemId())) {
                worn.getOrCreateTag().putBoolean("coint_trail", packet.enabled());
                CosmeticSlots.set(player, CosmeticCategory.BACK, worn);
                CosmeticNetwork.broadcast(player);
            }
        }
        context.setPacketHandled(true);
    }

    private static boolean matches(ItemStack stack, String itemId) {
        var key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) return false;
        String path = key.getPath();
        if (path.equals(itemId)) return true;
        String canonical = CosmeticVariants.canonicalId(path);
        return canonical != null && canonical.equals(itemId);
    }
}
