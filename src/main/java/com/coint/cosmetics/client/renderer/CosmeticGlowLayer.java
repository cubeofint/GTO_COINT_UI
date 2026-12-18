package com.coint.cosmetics.client.renderer;

import com.coint.cosmetics.item.CosmeticItemBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Emissive glow layer backed by the hand-authored {@code <model>_glowmask.png} texture (the mask
 * already carries the base colours with alpha limited to the glowing parts). Textures are loaded
 * through {@code CosmeticTextures}' class-loader fallback, so no ResourceManager lookup is needed.
 */
public final class CosmeticGlowLayer extends GeoRenderLayer<CosmeticItemBase> {
    public CosmeticGlowLayer(GeoRenderer<CosmeticItemBase> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, CosmeticItemBase animatable, BakedGeoModel bakedModel,
                       RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                       float partialTick, int packedLight, int packedOverlay) {
        ResourceLocation base = getRenderer().getTextureLocation(animatable);
        if (base == null) {
            return;
        }
        ResourceLocation glow = glowTexture(base);
        RenderType glowType = RenderType.entityTranslucentEmissive(glow);
        VertexConsumer glowBuffer = bufferSource.getBuffer(glowType);
        getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glowType,
                glowBuffer, partialTick, 0xF000F0, packedOverlay, 1F, 1F, 1F, 1F);
    }

    public static ResourceLocation glowTexture(ResourceLocation base) {
        String path = base.getPath();
        int dot = path.lastIndexOf('.');
        String glowPath = dot >= 0
                ? path.substring(0, dot) + "_glowmask" + path.substring(dot)
                : path + "_glowmask.png";
        return new ResourceLocation(base.getNamespace(), glowPath);
    }
}
