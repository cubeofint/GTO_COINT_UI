package com.coint.ui.client.mui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.widget.ImageView;

/**
 * Item icons baked once into textures.
 *
 * <p>A live {@code MinecraftSurfaceView} is composited after the whole view tree, so no normal
 * view (tooltip included) can ever be drawn above it. Baking the 3D model into a static image
 * turns the icon into an ordinary {@link ImageView}: tooltips are simply higher in z-order, the
 * menu draws far fewer GL surfaces, and nothing has to be clipped or hidden.</p>
 *
 * <p>Baking costs one offscreen frame per <em>unique</em> stack, is cached for the session and is
 * spread over ticks (see {@link #pump()}), so opening the menu never stutters.</p>
 */
public final class ItemIcons {
    private static final int SIZE = 128;
    private static final int PER_TICK = 2;
    private static final int CACHE_LIMIT = 1024;

    private static final Map<String, ImageDrawable> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ImageDrawable> eldest) {
            return size() > CACHE_LIMIT;
        }
    };
    private static final Map<String, ItemStack> PENDING = new LinkedHashMap<>();
    private static final Map<String, List<Consumer<ImageDrawable>>> WAITERS = new HashMap<>();
    private static final Deque<String> ORDER = new ArrayDeque<>();
    private static boolean bakingFailed;
    private static boolean probeLogged;
    private static boolean queueLogged;
    private static int baked;
    private static int lastOpaque;

    private ItemIcons() {}

    /** Applies the cached icon, or registers a callback that fires when the bake is ready. */
    public static void apply(ImageView view, ItemStack stack) {
        if (view == null) return;
        if (stack == null || stack.isEmpty() || stack.getItem() == net.minecraft.world.item.Items.AIR) {
            view.setImageDrawable(null);
            return;
        }
        String key = key(stack);
        ImageDrawable cached = CACHE.get(key);
        if (cached != null) {
            view.setImageDrawable(cached);
            return;
        }
        view.setImageDrawable(null);
        WAITERS.computeIfAbsent(key, k -> new ArrayList<>()).add(icon ->
                view.post(() -> view.setImageDrawable(icon)));
        if (!PENDING.containsKey(key)) {
            PENDING.put(key, stack.copy());
            ORDER.addLast(key);
            if (!queueLogged) {
                queueLogged = true;
                com.coint.ui.CointUiMod.LOGGER.info("[UI] icon queued: {} (order={})", key, ORDER.size());
            }
        }
    }

    /** True when this stack already has a baked icon (no queue wait needed). */
    public static boolean ready(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return true;
        return CACHE.containsKey(key(stack));
    }

    /** Cached icon for custom drawing; null until the bake finishes. */
    public static ImageDrawable drawable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return CACHE.get(key(stack));
    }

    /** Queues a bake without an ImageView (custom-drawn reels). */
    public static void warm(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        String key = key(stack);
        if (CACHE.containsKey(key) || PENDING.containsKey(key)) return;
        PENDING.put(key, stack.copy());
        ORDER.addLast(key);
    }

    /** Called from the client tick: bakes at most {@link #PER_TICK} new icons. */
    public static void pump() {
        if (ORDER.isEmpty() || bakingFailed) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getWindow() == null) return;
        if (!probeLogged) {
            probeLogged = true;
            com.coint.ui.CointUiMod.LOGGER.info("[UI] icon queue started: {} item(s), screen={}",
                    ORDER.size(), mc.screen);
        }

        for (int i = 0; i < PER_TICK && !ORDER.isEmpty(); i++) {
            String key = ORDER.pollFirst();
            ItemStack stack = PENDING.remove(key);
            if (stack == null) continue;
            byte[] png;
            try {
                png = bakePng(stack);
            } catch (Throwable t) {
                bakingFailed = true;
                com.coint.ui.CointUiMod.LOGGER.warn("[UI] icon bake failed: {}", t.toString());
                return;
            }
            // ModernUI guards drawable creation: the texture object must be made on its UI thread.
            final String doneKey = key;
            MuiModApi.postToUiThread(() -> {
                try {
                    ImageDrawable icon = new ImageDrawable(new ByteArrayInputStream(png));
                    CACHE.put(doneKey, icon);
                    if (baked++ < 3) {
                        com.coint.ui.CointUiMod.LOGGER.info("[UI] icon {}: opaque={} bytes={}",
                                doneKey, lastOpaque, png.length);
                    }                    List<Consumer<ImageDrawable>> waiters = WAITERS.remove(doneKey);
                    if (waiters != null) {
                        for (Consumer<ImageDrawable> waiter : waiters) waiter.accept(icon);
                    }
                } catch (Throwable t) {
                    com.coint.ui.CointUiMod.LOGGER.warn("[UI] icon decode failed: {}", t.toString());
                }
            });
        }
    }

    /** Drops everything: called when the world is left, the client memory can be reused. */
    public static void clear() {
        CACHE.clear();
        PENDING.clear();
        WAITERS.clear();
        ORDER.clear();
    }

    private static String key(ItemStack stack) {
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        String nbt = stack.getTag() == null ? "" : stack.getTag().toString();
        return (id == null ? "unknown" : id.toString()) + '|' + nbt;
    }

    /**
     * Renders the item model into an offscreen target and turns it into a PNG-backed drawable.
     * Runs on the client thread between frames, so the GUI projection is restored by the game.
     */
    private static byte[] bakePng(ItemStack stack) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        TextureTarget target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        ByteBuffer pixels = ByteBuffer.allocateDirect(SIZE * SIZE * 4).order(ByteOrder.nativeOrder());
        Matrix4f previousProjection = RenderSystem.getProjectionMatrix();
        try {
            target.setClearColor(0F, 0F, 0F, 0F);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);

            RenderSystem.clearColor(0F, 0F, 0F, 0F);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(0F, SIZE, SIZE, 0F, 1000F, 21000F),
                    VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.getModelViewStack().pushPose();
            RenderSystem.getModelViewStack().setIdentity();
            // Same Z offset the GUI pass uses: the ortho projection expects view space in
            // [-1000, -21000], without this everything lands outside the frustum (blank icon).
            RenderSystem.getModelViewStack().translate(0F, 0F, -11000F);
            RenderSystem.applyModelViewMatrix();

            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            // Block models are shaded by the current shader lights: without the GUI item setup
            // they come out dim, while flat sprites (ingots, dusts) stay bright. Same call the
            // inventory screens make; reflection keeps us off the mapping table.
            try {
                Class<?> lighting = Class.forName("net.minecraft.client.renderer.Lighting");
                lighting.getMethod("setupFor3DItems").invoke(null);
            } catch (Throwable ignored) {
                // lighting helper moved: fall back to the pass defaults
            }
            // Items sample the light map; without it bound to unit 2 the whole model comes out
            // dark. The GUI pass binds it every frame, our offscreen pass has to do it by hand.
            try {
                // Items sample the light map; in the GUI pass it is already bound, but keeping this
                // makes the bake work no matter which pass calls it.
                var lightMap = mc.getTextureManager()
                        .getTexture(new net.minecraft.resources.ResourceLocation("minecraft", "dynamic/light_map_1"));
                if (lightMap != null) RenderSystem.setShaderTexture(2, lightMap.getId());
            } catch (Throwable ignored) {
                // light map id moved between versions: dim icons are better than a crash
            }
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            GuiGraphics graphics = new GuiGraphics(mc, buffers);
            float scale = SIZE / 16F * 0.82F;
            float offset = (SIZE - 16F * scale) / 2F;
            graphics.pose().pushPose();
            graphics.pose().translate(offset, offset, 0F);
            graphics.pose().scale(scale, scale, 1F);
            graphics.renderItem(stack, 0, 0);
            graphics.pose().popPose();
            buffers.endBatch();

            pixels.clear();
            GlStateManager._readPixels(0, 0, SIZE, SIZE, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);

            RenderSystem.getModelViewStack().popPose();
            RenderSystem.applyModelViewMatrix();
            mc.getMainRenderTarget().bindWrite(true);
        } finally {
            target.destroyBuffers();
            RenderSystem.setProjectionMatrix(previousProjection, VertexSorting.ORTHOGRAPHIC_Z);
        }

        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        int opaque = 0;
        for (int y = 0; y < SIZE; y++) {
            int srcRow = (SIZE - 1 - y) * SIZE * 4;    // GL reads bottom-up
            for (int x = 0; x < SIZE; x++) {
                int i = srcRow + x * 4;
                int r = pixels.get(i) & 0xFF;
                int g = pixels.get(i + 1) & 0xFF;
                int b = pixels.get(i + 2) & 0xFF;
                int a = pixels.get(i + 3) & 0xFF;
                if (a > 8) opaque++;
                image.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        lastOpaque = opaque;
        ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
        javax.imageio.ImageIO.write(image, "png", out);
        byte[] png = out.toByteArray();
        if (baked < 2) {   // keep a copy for eyeballing: config/coint_ui_icon_debug.png
            try {
                java.nio.file.Files.write(
                        net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                                .resolve("coint_ui_icon_debug.png"), png);
            } catch (Throwable ignored) {
                // debug artefact only
            }
        }
        return png;
    }
}
