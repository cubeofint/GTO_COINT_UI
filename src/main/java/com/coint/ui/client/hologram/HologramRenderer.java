package com.coint.ui.client.hologram;

import com.coint.ui.CointUiMod;
import com.coint.ui.hologram.Holograms;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Draws the God Forge neutron-star model at saved hologram positions. */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HologramRenderer {
    private static final ResourceLocation MODEL = new ResourceLocation("gtocore", "obj/neutron_star");
    private static final ResourceLocation TEXTURE = TextureAtlas.LOCATION_BLOCKS;
    private static BakedModel model;
    private static boolean resolved;
    private static boolean failed;
    private static Method clientUtil;

    /** Nanotime of the last draw; guards against double level passes within one frame. */
    private static long lastDrawNanos;
    private static final long FRAME_GUARD_NANOS = 1_000_000L; // 1 ms, i.e. up to 1000 fps
    private static boolean loggedDuplicate;
    private static boolean loggedFirst;
    private static Field shadowActive;
    private static boolean shadowResolved;

    private HologramRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ClientHolograms.entries().isEmpty()) return;
        // Oculus/Iris shadow pass walks the level a second time with a different
        // model-view; drawing there leaves a second, camera-relative copy of the star.
        if (shadowPassActive()) return;
        if (event.getCamera() != mc.gameRenderer.getMainCamera()) return;

        long now = System.nanoTime();
        if (now - lastDrawNanos < FRAME_GUARD_NANOS) {
            if (!loggedDuplicate) {
                loggedDuplicate = true;
                CointUiMod.LOGGER.warn("[Hologram] second level render in one frame, skipped. Stack:\n{}",
                        stack());
            }
            return;
        }
        lastDrawNanos = now;

        BakedModel baked = model();
        if (baked == null) return;

        String dimension = mc.level.dimension().location().toString();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        RenderType type = RenderType.entitySolid(TEXTURE);
        float time = (System.currentTimeMillis() % 360000L) / 1000F;
        if (!loggedFirst) {
            loggedFirst = true;
            CointUiMod.LOGGER.info("[Hologram] first draw: entries={} cam={} proj33={}",
                    ClientHolograms.entries().size(), camera,
                    event.getProjectionMatrix().m33());
        }

        for (Holograms.Entry entry : ClientHolograms.entries()) {
            if (!entry.dimension().equals(dimension)) continue;
            double dx = entry.x() - camera.x;
            double dy = entry.y() - camera.y;
            double dz = entry.z() - camera.z;
            if (dx * dx + dy * dy + dz * dz > 160.0D * 160.0D) continue;

            pose.pushPose();
            pose.translate(dx, dy, dz);
            pose.mulPose(Axis.YP.rotationDegrees(entry.yaw() + time * 4.0F));
            pose.scale(entry.scale(), entry.scale(), entry.scale());
            pose.translate(0.0D, 61.0D, 0.0D);
            var vertex = mc.renderBuffers().bufferSource().getBuffer(type);
            mc.getBlockRenderer().getModelRenderer().renderModel(
                    pose.last(), vertex, Blocks.AIR.defaultBlockState(), baked,
                    1F, 1F, 1F, 0xF000F0, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, type);
            pose.popPose();
        }
        mc.renderBuffers().bufferSource().endBatch(type);
    }

    /** True while Oculus/Iris renders the shadow map (no shader mod -> always false). */
    private static boolean shadowPassActive() {
        if (!shadowResolved) {
            shadowResolved = true;
            try {
                shadowActive = Class.forName("net.irisshaders.iris.shadows.ShadowRenderer")
                        .getField("ACTIVE");
            } catch (Throwable ignored) {
                // no shader mod installed
            }
        }
        if (shadowActive == null) return false;
        try {
            return shadowActive.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String stack() {
        StackTraceElement[] frames = Thread.currentThread().getStackTrace();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < frames.length && i < 20; i++) {
            out.append("    at ").append(frames[i]).append('\n');
        }
        return out.toString();
    }

    private static BakedModel model() {
        if (resolved) return failed ? null : model;
        resolved = true;
        try {
            Class<?> util = Class.forName("gtolib.utils.ClientUtil");
            clientUtil = util.getMethod("getBakedModel", ResourceLocation.class);
            Object value = clientUtil.invoke(null, MODEL);
            if (value instanceof BakedModel baked) {
                model = baked;
                return model;
            }
        } catch (Throwable ignored) {
            // GTOLib API changed or absent; use the model manager below
        }
        try {
            BakedModel fallback = Minecraft.getInstance().getModelManager().getModel(MODEL);
            if (fallback != null && fallback != Minecraft.getInstance().getModelManager().getMissingModel()) {
                model = fallback;
                return model;
            }
        } catch (Throwable ignored) {
            // missing model
        }
        failed = true;
        CointUiMod.LOGGER.warn("[Hologram] model {} is unavailable", MODEL);
        return null;
    }
}
