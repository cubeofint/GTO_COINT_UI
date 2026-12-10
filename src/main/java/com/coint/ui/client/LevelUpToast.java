package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * HUD level-up toast.
 *
 * <p>The whole popup (rounded panel, gold border, Alumni text) is rendered once with Java2D at
 * the exact physical size and blitted 1:1, so it looks identical to the in-menu popup instead of
 * using the blocky Minecraft font or aliased rectangles.</p>
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class LevelUpToast {
    public static final long DURATION = 3200L;

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static Font alumni;
    private static Font alumniBold;

    private static int level;
    private static long shownAt = -1L;

    private LevelUpToast() {}

    public static void show(int newLevel) {
        level = newLevel;
        shownAt = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onRender(RenderGuiEvent.Post event) {
        if (shownAt < 0L) return;
        Minecraft mc = Minecraft.getInstance();
        if (!HudToasts.hudAvailable()) return;

        long elapsed = System.currentTimeMillis() - shownAt;
        if (elapsed > DURATION) {
            shownAt = -1L;
            return;
        }

        float alpha = 1F;
        if (elapsed < 180L) alpha = elapsed / 180F;
        else if (elapsed > DURATION - 320L) alpha = (DURATION - elapsed) / 320F;
        alpha = Math.max(0F, Math.min(1F, alpha));

        GuiGraphics g = event.getGuiGraphics();
        float k = g.guiWidth() / 1920F;             // design canvas -> GUI units
        int gs = Math.max(1, (int) mc.getWindow().getGuiScale());

        int w = Math.round(360F * k);
        int h = Math.round(68F * k);
        int x = (g.guiWidth() - w) / 2;
        int y = (int) (g.guiHeight() * 0.08F);

        ResourceLocation texture = texture(level, Math.round(360F * k * gs), Math.round(68F * k * gs));
        if (texture == null) return;

        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 400F);
        drawTexture(g, texture, x, y, w, h);
        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /* -------------------------------------------------------------- texture */

    private static ResourceLocation texture(int level, int pw, int ph) {
        String key = pw + "x" + ph + "x" + level;
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            float scale = pw / 360F;               // texture pixels per design pixel
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int radius = Math.max(2, Math.round(16F * scale));
            int border = Math.max(1, Math.round(2F * scale));
            g.setColor(new Color(0xFFD166));
            g.fillRoundRect(0, 0, pw, ph, radius * 2, radius * 2);
            g.setColor(new Color(0x0C1729));
            int r2 = Math.max(0, (radius - border) * 2);
            g.fillRoundRect(border, border, pw - border * 2, ph - border * 2, r2, r2);

            Font bold = bold().deriveFont(34F * scale);
            Font medium = medium().deriveFont(14F * scale);
            Font sub = bold().deriveFont(17F * scale);

            g.setColor(new Color(0xFFD166));
            drawCentered(g, bold, String.valueOf(level), 44F * scale, 34F * scale);
            g.setColor(new Color(0xA9BEE2));
            drawLeft(g, medium, "НОВЫЙ УРОВЕНЬ", 84F * scale, 22F * scale);
            g.setColor(new Color(0xFFFFFF));
            drawLeft(g, sub, "Боевой пропуск", 84F * scale, 47F * scale);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui", "levelup/" + key);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            return location;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[HUD] level-up toast texture failed: {}", t.toString());
            return null;
        }
    }

    /** Full-texture quad in GUI units: no u/v math, so the image never gets cropped. */
    private static void drawTexture(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h) {
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        org.joml.Matrix4f matrix = g.pose().last().pose();
        com.mojang.blaze3d.vertex.BufferBuilder buffer =
                com.mojang.blaze3d.vertex.Tesselator.getInstance().getBuilder();
        buffer.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, x, y + h, 0F).uv(0F, 1F).endVertex();
        buffer.vertex(matrix, x + w, y + h, 0F).uv(1F, 1F).endVertex();
        buffer.vertex(matrix, x + w, y, 0F).uv(1F, 0F).endVertex();
        buffer.vertex(matrix, x, y, 0F).uv(0F, 0F).endVertex();
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(buffer.end());
    }

    private static void drawCentered(Graphics2D g, Font font, String text, float cx, float cy) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float x = cx - fm.stringWidth(text) / 2F;
        float y = cy + (fm.getAscent() - fm.getDescent()) / 2F;
        g.drawString(text, x, y);
    }

    private static void drawLeft(Graphics2D g, Font font, String text, float x, float cy) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float y = cy + (fm.getAscent() - fm.getDescent()) / 2F;
        g.drawString(text, x, y);
    }

    private static Font medium() {
        if (alumni == null) alumni = load("/assets/coint_ui/fonts/AlumniSans-Medium.ttf", 20F);
        return alumni;
    }

    private static Font bold() {
        if (alumniBold == null) alumniBold = load("/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf", 20F);
        return alumniBold;
    }

    private static Font load(String path, float size) {
        try (InputStream in = LevelUpToast.class.getResourceAsStream(path)) {
            if (in != null) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, in);
                return font.deriveFont(size);
            }
        } catch (Throwable ignored) {
            // fall back to a system font
        }
        return new Font("SansSerif", Font.PLAIN, Math.round(size));
    }
}
