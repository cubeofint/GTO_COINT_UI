package com.coint.blocks.drill.client;

import com.coint.blocks.drill.ElectricDrillBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Geometry, texture and animation resources for the electric drill block. */
public class ElectricDrillModel extends GeoModel<ElectricDrillBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("coint_blocks", "geo/electric_drill.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("coint_blocks", "textures/block/electric_drill.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation("coint_blocks", "animations/electric_drill.animation.json");

    @Override
    public ResourceLocation getModelResource(ElectricDrillBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(ElectricDrillBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ElectricDrillBlockEntity animatable) {
        return ANIMATION;
    }
}
