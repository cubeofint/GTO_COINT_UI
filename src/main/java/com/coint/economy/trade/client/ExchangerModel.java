package com.coint.economy.trade.client;

import com.coint.economy.trade.ExchangerBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Geometry, texture and animation resources of the 2×3×1 vending terminal. */
public class ExchangerModel extends GeoModel<ExchangerBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("coint_economy", "geo/vend_terminal.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("coint_economy", "textures/block/vend_terminal.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation("coint_economy", "animations/vend_terminal.animation.json");

    @Override
    public ResourceLocation getModelResource(ExchangerBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(ExchangerBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ExchangerBlockEntity animatable) {
        return ANIMATION;
    }
}
