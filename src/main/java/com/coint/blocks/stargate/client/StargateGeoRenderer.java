package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateGizmo;
import com.coint.blocks.stargate.StargateMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

/**
 * Draws the gate model in place of the dissolved multiblock.
 *
 * <p>Placement is live-tunable with {@code /coint stargate gizmo ...} (scale, offset, yaw/pitch,
 * ring-top height), stored in {@code config/coint_ui/stargate_model.json}.</p>
 */
public class StargateGeoRenderer extends GeoBlockRenderer<StargateMachineBlockEntity> {
    private static Direction lastLogged;

    public StargateGeoRenderer() {
        super(new StargateModel());
    }

    private static boolean isPreviewWorld(StargateMachineBlockEntity animatable) {
        return animatable.getLevel() instanceof com.lowdragmc.lowdraglib.utils.TrackedDummyWorld;
    }

    @Override
    public void preRender(PoseStack poseStack, StargateMachineBlockEntity animatable,
                          BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        if (!isReRender) {
            StargateGizmo.Data gizmo = StargateGizmo.get();
            BlockState state = animatable.getBlockState();
            Direction facing = state.hasProperty(HorizontalDirectionalBlock.FACING)
                    ? state.getValue(HorizontalDirectionalBlock.FACING)
                    : Direction.NORTH;

            if (facing != lastLogged) {
                lastLogged = facing;
                com.coint.blocks.stargate.StargateRegistration.debug(
                        "render facing=" + facing + " state=" + state);
            }
            poseStack.translate(gizmo.offsetX, gizmo.offsetY, gizmo.offsetZ);
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + gizmo.yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(gizmo.pitch));
            poseStack.scale(gizmo.scale, gizmo.scale, gizmo.scale);
            poseStack.translate(0.0D, -gizmo.ringTopUnits / 16.0D, 0.0D);
        }
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick,
                packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void actuallyRender(PoseStack poseStack, StargateMachineBlockEntity animatable,
                               BakedGeoModel model, RenderType renderType,
                               MultiBufferSource bufferSource, VertexConsumer buffer,
                               boolean isReRender, float partialTick, int packedLight,
                               int packedOverlay, float red, float green, float blue, float alpha) {
        // Never draw the gate model inside GTOCore's preview dummy world (EMI page).
        if (isPreviewWorld(animatable)) return;
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderRecursively(PoseStack poseStack, StargateMachineBlockEntity animatable,
                                  software.bernie.geckolib.cache.object.GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource,
                                  VertexConsumer buffer, boolean isReRender, float partialTick,
                                  int packedLight, int packedOverlay, float red, float green,
                                  float blue, float alpha) {
        // Nothing is drawn until the multiblock is actually formed.
        if (isPreviewWorld(animatable) || !animatable.isGateFormed()) return;
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public RenderType getRenderType(StargateMachineBlockEntity animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        // Emissive: the gate must stay readable in shadow/night, the atlas is dark metal.
        return RenderType.entityCutoutNoCull(texture);
    }
}
