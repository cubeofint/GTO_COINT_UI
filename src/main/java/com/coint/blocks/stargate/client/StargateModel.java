package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateMachineBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Gate model: geometry + texture + the single activation animation from Blockbench. */
public class StargateModel extends GeoModel<StargateMachineBlockEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation("coint_recipes", "geo/stargate.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("coint_recipes", "textures/block/stargate/gate.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation("coint_recipes", "animations/stargate.animation.json");

    @Override
    public ResourceLocation getModelResource(StargateMachineBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(StargateMachineBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(StargateMachineBlockEntity animatable) {
        return ANIMATION;
    }
}
