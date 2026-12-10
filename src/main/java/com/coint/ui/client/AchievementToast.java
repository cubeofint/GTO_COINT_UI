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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * HUD popup for an unlocked achievement: medal disc on the left, "achievement unlocked" title
 * and the achievement name. Rendered with Java2D at the physical size, like the other toasts.
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class AchievementToast {
    public static final long DURATION = 5000L;

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static final int[] TIER_COLORS = {0xFFCD7F32, 0xFFC0C0C0, 0xFFFFD166};

    private static Font alumni;
    private static Font alumniBold;

    private static String id = "";
    private static int tier = 1;
    private static long shownAt = -1L;

    private AchievementToast() {}

    public static void show(String achievementId, int achievementTier) {
        id = achievementId == null ? "" : achievementId;
        tier = Math.max(1, Math.min(3, achievementTier));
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
        if (elapsed < 220L) alpha = elapsed / 220F;
        else if (elapsed > DURATION - 420L) alpha = (DURATION - elapsed) / 420F;
        alpha = Math.max(0F, Math.min(1F, alpha));

        GuiGraphics g = event.getGuiGraphics();
        float k = g.guiWidth() / 1920F;
        int gs = Math.max(1, (int) mc.getWindow().getGuiScale());

        int w = Math.round(480F * k);
        int h = Math.round(110F * k);
        int x = (g.guiWidth() - w) / 2;
        int y = (int) (g.guiHeight() * 0.08F);

        ResourceLocation texture = texture(id, tier,
                Math.round(480F * k * gs), Math.round(110F * k * gs));
        if (texture == null) return;

        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 400F);
        drawTexture(g, texture, x, y, w, h);
        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /* -------------------------------------------------------------- texture */

    private static ResourceLocation texture(String id, int tier, int pw, int ph) {
        String title = L10n.tr("coint_ui.ach.popup.title");
        String name = L10n.tr("coint_ui.ach." + id);
        com.coint.ui.data.Achievements.Def def = com.coint.ui.data.Achievements.byId(id);
        String tierName = def != null && def.oneShot()
                ? L10n.tr("coint_ui.ach.trial_badge").toUpperCase(java.util.Locale.ROOT)
                : L10n.tr("coint_ui.ach.tier." + tier).toUpperCase(java.util.Locale.ROOT);
        String key = pw + "x" + ph + "|" + id + "|" + tier;

        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            float sc = pw / 480F;
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int radius = Math.max(3, Math.round(18F * sc));
            int border = Math.max(2, Math.round(2F * sc));
            Color accent = new Color(0xFFB347);

            g.setColor(accent);
            g.fillRoundRect(0, 0, pw, ph, radius * 2, radius * 2);
            g.setPaint(new GradientPaint(0, border, new Color(0x17243F), 0, ph - border,
                    new Color(0x0A1222)));
            g.fillRoundRect(border, border, pw - border * 2, ph - border * 2,
                    Math.max(0, (radius - border) * 2), Math.max(0, (radius - border) * 2));

            // medal disc
            Color medal = new Color(TIER_COLORS[tier - 1]);
            float cx = 62F * sc;
            float cy = 46F * sc;
            float disc = 30F * sc;
            g.setPaint(new RadialGradientPaint(cx, cy, disc * 1.8F, new float[]{0F, 1F},
                    new Color[]{new Color(medal.getRed(), medal.getGreen(), medal.getBlue(), 70),
                            new Color(medal.getRed(), medal.getGreen(), medal.getBlue(), 0)}));
            g.fillOval(Math.round(cx - disc * 1.8F), Math.round(cy - disc * 1.8F),
                    Math.round(disc * 3.6F), Math.round(disc * 3.6F));

            g.setColor(medal);
            g.fillOval(Math.round(cx - disc), Math.round(cy - disc),
                    Math.round(disc * 2), Math.round(disc * 2));
            g.setColor(new Color(255, 255, 255, 70));
            g.setStroke(new BasicStroke(2F * sc));
            g.drawOval(Math.round(cx - disc + 4F * sc), Math.round(cy - disc + 4F * sc),
                    Math.round((disc - 4F * sc) * 2), Math.round((disc - 4F * sc) * 2));

            // tier caption under the disc
            g.setFont(bold().deriveFont(12F * sc));
            g.setColor(medal);
            drawCentered(g, tierName, cx, 88F * sc, 1.4F * sc);

            // texts, centred in the space right of the medal
            float cxText = 282F * sc;

            g.setFont(bold().deriveFont(22F * sc));
            g.setColor(accent);
            drawCenteredLine(g, title, cxText, 46F * sc);

            g.setFont(medium().deriveFont(18F * sc));
            g.setColor(new Color(0xFFFFFF));
            drawCenteredLine(g, trim(name, 30), cxText, 74F * sc);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "ach/" + Integer.toHexString(key.hashCode()) + "_" + pw + "x" + ph);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            return location;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[HUD] achievement toast texture failed: {}", t.toString());
            return null;
        }
    }

    private static String trim(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    /* --------------------------------------------------------------- drawing */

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

    private static void drawCenteredLine(Graphics2D g, String text, float cx, float baseline) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2F, baseline);
    }

    private static void drawCentered(Graphics2D g, String text, float cx, float cy, float track) {
        FontMetrics fm = g.getFontMetrics();
        float width = 0F;
        for (char c : text.toCharArray()) width += fm.stringWidth(String.valueOf(c)) + track;
        float x = cx - width / 2F;
        float y = cy + (fm.getAscent() - fm.getDescent()) / 2F;
        for (char c : text.toCharArray()) {
            String s = String.valueOf(c);
            g.drawString(s, x, y);
            x += fm.stringWidth(s) + track;
        }
    }

    private static Font medium() {
        if (alumni == null) alumni = load("/assets/coint_ui/fonts/AlumniSans-Medium.ttf", 18F);
        return alumni;
    }

    private static Font bold() {
        if (alumniBold == null) alumniBold = load("/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf", 20F);
        return alumniBold;
    }

    private static Font load(String path, float size) {
        try (InputStream in = AchievementToast.class.getResourceAsStream(path)) {
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(size);
        } catch (Throwable ignored) {
            // fall back to a system font
        }
        return new Font("SansSerif", Font.PLAIN, Math.round(size));
    }
}
