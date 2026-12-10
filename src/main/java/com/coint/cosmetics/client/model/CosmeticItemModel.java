package com.coint.cosmetics.client.model;

import com.coint.cosmetics.api.CosmeticVariants;
import com.coint.cosmetics.api.PaletteCosmetic;
import com.coint.cosmetics.client.PaletteVariantContext;
import com.coint.cosmetics.item.CosmeticItemBase;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * Geo model that resolves its assets from the cosmetic item itself, so every cosmetic
 * (worn on the player, held in hand or shown in the GUI) is rendered by this one class.
 */
public class CosmeticItemModel extends GeoModel<CosmeticItemBase> {
    @Override
    public ResourceLocation getModelResource(CosmeticItemBase animatable) {
        return animatable.modelData().model();
    }

    @Override
    public ResourceLocation getTextureResource(CosmeticItemBase animatable) {
        // Palette cosmetics pick the texture from the variant of the stack being drawn
        // (set by CosmeticLayer before each render); everything else keeps the id convention.
        if (animatable instanceof PaletteCosmetic palette) {
            PaletteCosmetic.Variant variant =
                    CosmeticVariants.resolve(palette, PaletteVariantContext.get());
            if (variant != null && variant.texture() != null) {
                return variant.texture();
            }
        }
        return animatable.modelData().texture();
    }

    @Override
    public ResourceLocation getAnimationResource(CosmeticItemBase animatable) {
        return animatable.modelData().animation();
    }
}
