package com.coint.cosmetics.network;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticAccess;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticRarity;
import com.coint.cosmetics.api.CosmeticVariants;
import com.coint.cosmetics.api.PaletteCosmetic;
import com.coint.cosmetics.slot.CosmeticSlots;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: wear the cosmetic with the given registry id (picked in the /coint menu).
 * {@code variant} is the palette colour for {@link PaletteCosmetic} items (empty for others);
 * it is stored on the worn stack so every client renders the same colour.
 */
public record C2SSelectCosmeticPacket(String itemId, String variant) {
    public C2SSelectCosmeticPacket(FriendlyByteBuf buf) {
        this(buf.readUtf(32), buf.readUtf(32));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(this.itemId, 32);
        buf.writeUtf(this.variant == null ? "" : this.variant, 32);
    }

    public static void handle(C2SSelectCosmeticPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        com.coint.ui.CointUiMod.LOGGER.info("[COS] server got select id={} from {}",
                packet.itemId(), player);
        if (player != null) {
            Item item = CosmeticMod.getCosmeticById(packet.itemId()).orElse(null);
            if (item instanceof CosmeticItem cosmetic) {
                if (!CosmeticAccess.canUse(player, cosmetic)) {
                    player.displayClientMessage(
                            Component.translatable("message.coint_cosmetics.premium_required")
                                    .withStyle(ChatFormatting.RED), true);
                } else if (cosmetic.rarity() == CosmeticRarity.STAFF
                        && !(CosmeticAccess.canUseMedal(player, packet.itemId())
                        && CosmeticAccess.canUse(player, cosmetic))) {
                    player.displayClientMessage(
                            Component.translatable("message.coint_cosmetics.staff_required")
                                    .withStyle(ChatFormatting.RED), true);
                } else {
                    ItemStack stack = new ItemStack(item);
                    if (cosmetic instanceof PaletteCosmetic palette) {
                        PaletteCosmetic.Variant variant =
                                CosmeticVariants.resolve(palette, packet.variant());
                        CosmeticVariants.setVariant(stack, variant == null ? null : variant.id());
                    }
                    if (CosmeticSlots.equip(player, cosmetic.category(), stack)) {
                        CosmeticNetwork.broadcast(player);
                    }
                }
            }
        }
        context.setPacketHandled(true);
    }
}
