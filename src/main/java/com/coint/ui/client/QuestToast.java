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
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * HUD toast for a finished quest: gold check disc, "quest completed" caption, the quest name
 * and the XP reward. Same recipe as the level-up / premium toasts: Java2D at the physical size,
 * then a single quad.
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class QuestToast {
    public static final long DURATION = 4200L;

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static Font alumni;
    private static Font alumniBold;

    private static String metric = "";
    private static int xp;
    private static long shownAt = -1L;

    private QuestToast() {}

    public static void show(String newMetric, int newXp) {
        metric = newMetric == null ? "" : newMetric;
        xp = newXp;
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
        else if (elapsed > DURATION - 360L) alpha = (DURATION - elapsed) / 360F;
        alpha = Math.max(0F, Math.min(1F, alpha));

        GuiGraphics g = event.getGuiGraphics();
        float k = g.guiWidth() / 1920F;
        int gs = Math.max(1, (int) mc.getWindow().getGuiScale());

        int w = Math.round(400F * k);
        int h = Math.round(92F * k);
        int x = (g.guiWidth() - w) / 2;
        int y = (int) (g.guiHeight() * 0.08F);

        ResourceLocation texture = texture(metric, xp,
                Math.round(400F * k * gs), Math.round(92F * k * gs));
        if (texture == null) return;

        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 400F);
        drawTexture(g, texture, x, y, w, h);
        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /* -------------------------------------------------------------- texture */

    private static ResourceLocation texture(String metric, int xp, int pw, int ph) {
        String title = L10n.tr("coint_ui.quests.toast.title");
        String name = L10n.tr("coint_ui.quest.m." + metric.toLowerCase(Locale.ROOT));
        String reward = L10n.tr("coint_ui.quests.reward", group(xp));
        String key = pw + "x" + ph + "|" + title + "|" + name + "|" + reward;

        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            float sc = pw / 400F;
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int radius = Math.max(3, Math.round(16F * sc));
            int border = Math.max(2, Math.round(2F * sc));

            g.setColor(new Color(0xFFD166));
            g.fillRoundRect(0, 0, pw, ph, radius * 2, radius * 2);
            g.setColor(new Color(0x0C1729));
            int r2 = Math.max(0, (radius - border) * 2);
            g.fillRoundRect(border, border, pw - border * 2, ph - border * 2, r2, r2);

            // check disc
            float cx = 46F * sc;
            float cy = ph / 2F;
            float disc = 26F * sc;
            g.setPaint(new RadialGradientPaint(cx, cy, disc * 1.7F, new float[]{0F, 1F},
                    new Color[]{new Color(255, 209, 102, 70), new Color(255, 209, 102, 0)}));
            g.fillOval(Math.round(cx - disc * 1.7F), Math.round(cy - disc * 1.7F),
                    Math.round(disc * 3.4F), Math.round(disc * 3.4F));

            g.setColor(new Color(0xFFD166));
            g.fillOval(Math.round(cx - disc), Math.round(cy - disc),
                    Math.round(disc * 2), Math.round(disc * 2));
            g.setColor(new Color(0x1A1200));
            g.setStroke(new BasicStroke(4.2F * sc, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D check = new Path2D.Float();
            check.moveTo(cx - 9F * sc, cy + 0.5F * sc);
            check.lineTo(cx - 2F * sc, cy + 7.5F * sc);
            check.lineTo(cx + 11F * sc, cy - 7F * sc);
            g.draw(check);

            float tx = 84F * sc;
            g.setFont(medium().deriveFont(12F * sc));
            g.setColor(new Color(0xFFD166));
            drawTracked(g, title, tx, 25F * sc, 1.4F * sc);

            g.setFont(bold().deriveFont(21F * sc));
            g.setColor(new Color(0xFFFFFF));
            drawLeft(g, trim(name, 30), tx, 49F * sc);

            g.setFont(medium().deriveFont(13.5F * sc));
            g.setColor(new Color(0x8FA4C8));
            drawLeft(g, reward, tx, 72F * sc);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "quest/" + Integer.toHexString(key.hashCode()) + "_" + pw + "x" + ph);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            return location;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[HUD] quest toast texture failed: {}", t.toString());
            return null;
        }
    }

    private static String group(int value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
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

    private static void drawLeft(Graphics2D g, String text, float x, float cy) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, x, cy + (fm.getAscent() - fm.getDescent()) / 2F);
    }

    private static void drawTracked(Graphics2D g, String text, float x, float cy, float track) {
        FontMetrics fm = g.getFontMetrics();
        float y = cy + (fm.getAscent() - fm.getDescent()) / 2F;
        float cx = x;
        for (char c : text.toCharArray()) {
            String s = String.valueOf(c);
            g.drawString(s, cx, y);
            cx += fm.stringWidth(s) + track;
        }
    }

    private static Font medium() {
        if (alumni == null) alumni = load("/assets/coint_ui/fonts/AlumniSans-Medium.ttf", 13F);
        return alumni;
    }

    private static Font bold() {
        if (alumniBold == null) alumniBold = load("/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf", 20F);
        return alumniBold;
    }

    private static Font load(String path, float size) {
        try (InputStream in = QuestToast.class.getResourceAsStream(path)) {
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(size);
        } catch (Throwable ignored) {
            // fall back to a system font
        }
        return new Font("SansSerif", Font.PLAIN, Math.round(size));
    }
}
