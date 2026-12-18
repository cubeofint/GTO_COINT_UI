package com.coint.cosmetics.client.renderer;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.client.model.CosmeticItemModel;
import com.coint.cosmetics.client.ClientCosmeticSettings;
import com.coint.cosmetics.item.CosmeticItemBase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.texture.AnimatableTexture;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Default renderer for every cosmetic category: draws the cosmetic's GeckoLib model.
 * Categories that need something special (translucency, particles, a pet entity) register
 * their own {@link CosmeticRenderer} in {@link CosmeticRenderers}.
 */
public class GeoCosmeticRenderer implements GeoRenderer<CosmeticItemBase>, CosmeticRenderer {
    private final CosmeticCategory category;
    private final GeoModel<CosmeticItemBase> model = new CosmeticItemModel();
    private CosmeticItemBase current;
    private LivingEntity currentWearer;

    /** Accumulated animation time for wings, so changing speed does not cause a jump. */
    private double wingAnimTime;
    private long wingLastNano;

    /** Separate clock for the menu preview clip so it always advances. */
    private double previewAnimTime;
    private long previewLastNano;

    /** Accumulated aura animation time (speed is a client setting). */
    private double auraAnimTime;
    private long auraLastNano;

    /** Emissive glow-mask layer used only by items that ship a glowmask texture. */
    private final List<GeoRenderLayer<CosmeticItemBase>> glowLayers =
            List.of(new CosmeticGlowLayer(this));

    public GeoCosmeticRenderer(CosmeticCategory category) {
        this.category = category;
    }

    @Override
    public List<GeoRenderLayer<CosmeticItemBase>> getRenderLayers() {
        if (this.current != null && this.current.hasGlowMask()) {
            return glowLayers;
        }
        return List.of();
    }

    @Override
    public CosmeticCategory category() {
        return this.category;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, float partialTick,
                       CosmeticItem cosmetic, LivingEntity wearer) {
        this.current = (CosmeticItemBase) cosmetic;
        this.currentWearer = wearer;
        defaultRender(poseStack, this.current, bufferSource, null, null, 0.0F, partialTick, packedLight);
    }

    /**
     * GeckoLib caches controller state per instance id. The item is a singleton, so the default
     * hash would share one animation state between every player wearing the same cosmetic: one
     * running player made everyone's scarf flutter. Key it by the wearer entity instead.
     */
    @Override
    public long getInstanceId(CosmeticItemBase animatable) {
        return this.currentWearer != null
                ? this.currentWearer.getId()
                : GeoRenderer.super.getInstanceId(animatable);
    }

    @Override
    public GeoModel<CosmeticItemBase> getGeoModel() {
        return this.model;
    }

    @Override
    public CosmeticItemBase getAnimatable() {
        return this.current;
    }

    /**
     * Advances the GeckoLib animation state before drawing. Without this override
     * {@link GeoRenderer#defaultRender} only draws the baked model in its rest pose.
     */
    @Override
    public void actuallyRender(PoseStack poseStack, CosmeticItemBase animatable, BakedGeoModel model,
                               RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer,
                               boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        if (!isReRender) {
            AnimationState<CosmeticItemBase> animationState =
                    new AnimationState<>(animatable, 0.0F, 0.0F, partialTick, false);
            // Strictly increasing tick so animations also advance with the GUI open (no level tick).
            // Wings run at x2 speed while the wearer is flying (creative fly / /fly). We accumulate
            // time with a speed multiplier so switching in/out of flight never jumps the animation.
            double tick;
            if (this.category == CosmeticCategory.BACK) {
                if (com.coint.cosmetics.api.CosmeticPreviewState.PREVIEWING) {
                    long now = System.nanoTime();
                    long last = this.previewLastNano == 0L ? now : this.previewLastNano;
                    this.previewLastNano = now;
                    double deltaTicks = (now - last) / 50_000_000.0;
                    this.previewAnimTime += Math.max(0.0, Math.min(deltaTicks, 0.25));
                    tick = this.previewAnimTime;
                } else {
                    long now = System.nanoTime();
                    long last = this.wingLastNano == 0L ? now : this.wingLastNano;
                    this.wingLastNano = now;
                    double deltaTicks = (now - last) / 50_000_000.0;
                    // Clamp huge gaps (e.g. world unpaused / first frame) to avoid a visual snap.
                    deltaTicks = Math.max(0.0, Math.min(deltaTicks, 0.25));
                    boolean flying = this.currentWearer instanceof net.minecraft.world.entity.player.Player player
                            && com.coint.cosmetics.api.CosmeticMotion.flying(player);
                    this.wingAnimTime += deltaTicks * (flying ? 3.0 : 1.0);
                    tick = this.wingAnimTime;
                }
            } else if (this.category == CosmeticCategory.AURA) {
                long now = System.nanoTime();
                long last = this.auraLastNano == 0L ? now : this.auraLastNano;
                this.auraLastNano = now;
                double deltaTicks = Math.max(0.0,
                        Math.min((now - last) / 50_000_000.0, 0.25));
                ResourceLocation key = this.current == null ? null
                        : ForgeRegistries.ITEMS.getKey(this.current);
                float speed = key == null ? 1.0F : ClientCosmeticSettings.auraSpeed(key.getPath());
                this.auraAnimTime += deltaTicks * speed;
                tick = this.auraAnimTime;
            } else {
                tick = System.nanoTime() / 50_000_000.0;
            }
            animationState.setData(DataTickets.TICK, tick);
            // Per-frame wearer: animation handlers read it instead of a shared field on the item.
            animationState.setData(DataTickets.ENTITY, this.currentWearer);
            long instanceId = getInstanceId(animatable);
            GeoModel<CosmeticItemBase> currentModel = getGeoModel();
            currentModel.addAdditionalStateData(animatable, instanceId, animationState::setData);
            currentModel.handleAnimations(animatable, instanceId, animationState);
        }
        GeoRenderer.super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /** Auras use alpha blending so snowflakes keep their soft edges. */
    @Override
    public RenderType getRenderType(CosmeticItemBase animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        if (this.category == CosmeticCategory.AURA || this.category == CosmeticCategory.BACK
                || animatable.hasGlowMask()) {
            // Valkyrie feathers use hard cutout tips (alpha 0/255); cutoutNoCull keeps them crisp
            // and depth-sorted without translucent overlap artefacts. Other backs (winter wings,
            // drone pack) rely on translucent blending for their soft edges.
            if (animatable instanceof com.coint.cosmetics.item.ValkyrieWings) {
                return RenderType.entityCutoutNoCull(texture);
            }
            return RenderType.entityTranslucent(texture);
        }
        return GeoRenderer.super.getRenderType(animatable, texture, bufferSource, partialTick);
    }

    @Override
    public void fireCompileRenderLayersEvent() {
        // No extra GeckoLib render layers by default.
    }

    @Override
    public boolean firePreRenderEvent(PoseStack poseStack, BakedGeoModel model, MultiBufferSource bufferSource,
                                      float partialTick, int packedLight) {
        // Returning false would skip the actual model rendering in GeoRenderer#defaultRender.
        return true;
    }

    @Override
    public void firePostRenderEvent(PoseStack poseStack, BakedGeoModel model, MultiBufferSource bufferSource,
                                    float partialTick, int packedLight) {
    }

    @Override
    public void updateAnimatedTextureFrame(CosmeticItemBase animatable) {
        AnimatableTexture.setAndUpdate(getTextureLocation(animatable));
    }
}
