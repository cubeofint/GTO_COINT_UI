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
 * HUD "thank you for the premium pass" toast.
 *
 * <p>Rendered with Java2D at the exact physical size and blitted 1:1 — same recipe as
 * {@link LevelUpToast}, so both popups share one visual language: rounded gold-bordered panel,
 * Alumni typography, crown artwork on the left.</p>
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class PremiumToast {
    public static final long DURATION = 5200L;

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static BufferedImage crown;
    private static boolean crownTried;
    private static Font alumni;
    private static Font alumniBold;

    private static long shownAt = -1L;

    private PremiumToast() {}

    public static void show() {
        shownAt = System.currentTimeMillis();
    }

    public static boolean isVisible() {
        return shownAt > 0L && System.currentTimeMillis() - shownAt < DURATION;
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
        if (elapsed < 200L) alpha = elapsed / 200F;
        else if (elapsed > DURATION - 420L) alpha = (DURATION - elapsed) / 420F;
        alpha = Math.max(0F, Math.min(1F, alpha));

        GuiGraphics g = event.getGuiGraphics();
        float k = g.guiWidth() / 1920F;
        int gs = Math.max(1, (int) mc.getWindow().getGuiScale());

        int w = Math.round(420F * k);
        int h = Math.round(104F * k);
        int x = (g.guiWidth() - w) / 2;
        int y = (int) (g.guiHeight() * 0.08F);

        ResourceLocation texture = texture(Math.round(420F * k * gs), Math.round(104F * k * gs));
        if (texture == null) return;

        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 400F);
        drawTexture(g, texture, x, y, w, h);
        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /* -------------------------------------------------------------- texture */

    private static ResourceLocation texture(int pw, int ph) {
        String eyebrow = L10n.tr("coint_ui.premium.eyebrow");
        String title = L10n.tr("coint_ui.premium.title");
        String sub = L10n.tr("coint_ui.premium.text");
        String key = pw + "x" + ph + "|" + eyebrow + "|" + title + "|" + sub;
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            float sc = pw / 420F;
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            int radius = Math.max(3, Math.round(18F * sc));
            int border = Math.max(2, Math.round(2F * sc));

            // gold frame + navy body
            g.setColor(new Color(0xFFD166));
            g.fillRoundRect(0, 0, pw, ph, radius * 2, radius * 2);
            int r2 = Math.max(0, (radius - border) * 2);
            g.setPaint(new GradientPaint(0, border, new Color(0x15223C), 0, ph - border,
                    new Color(0x0A1424)));
            g.fillRoundRect(border, border, pw - border * 2, ph - border * 2, r2, r2);

            // warm halo behind the crown
            float cx = 56F * sc;
            float cy = ph / 2F;
            float halo = 52F * sc;
            g.setPaint(new RadialGradientPaint(cx, cy, halo,
                    new float[]{0F, 1F},
                    new Color[]{new Color(255, 209, 102, 60), new Color(255, 209, 102, 0)}));
            g.fillOval(Math.round(cx - halo), Math.round(cy - halo),
                    Math.round(halo * 2), Math.round(halo * 2));

            // crown artwork (kept from the old popup)
            BufferedImage art = crown();
            if (art != null) {
                int size = Math.round(78F * sc);
                int ix = Math.round(17F * sc);
                int iy = Math.round((ph - size) / 2F);
                g.drawImage(art, ix, iy, size, size, null);
            }

            // typography
            float tx = 106F * sc;
            g.setFont(tracked(medium(), 12F * sc));
            g.setColor(new Color(0x8FA4C8));
            drawTracked(g, eyebrow, tx, 25F * sc, 1.6F * sc);

            g.setFont(bold().deriveFont(22F * sc));
            g.setColor(new Color(0xFFD166));
            drawLeft(g, title, tx, 50F * sc);

            g.setFont(medium().deriveFont(14.5F * sc));
            g.setColor(new Color(0xEAF0FF));
            drawLeft(g, sub, tx, 75F * sc);

            // thin gold rule under the title block
            g.setColor(new Color(255, 209, 102, 46));
            g.fillRect(Math.round(tx), Math.round(62F * sc), Math.round(238F * sc), Math.max(1, Math.round(sc)));
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "premium/" + Integer.toHexString(key.hashCode()) + "_" + pw + "x" + ph);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            return location;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[HUD] premium toast texture failed: {}", t.toString());
            return null;
        }
    }

    private static BufferedImage crown() {
        if (crownTried) return crown;
        crownTried = true;
        try (InputStream in = PremiumToast.class.getResourceAsStream(
                "/assets/coint_ui/textures/gui/premium_crown.png")) {
            if (in != null) crown = ImageIO.read(in);
        } catch (Throwable ignored) {
            // artwork is optional: the toast still shows its text
        }
        return crown;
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

    /** Small-caps label with letter spacing. */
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

    private static Font tracked(Font base, float size) {
        return base.deriveFont(size);
    }

    private static Font medium() {
        if (alumni == null) alumni = load("/assets/coint_ui/fonts/AlumniSans-Medium.ttf", 14F);
        return alumni;
    }

    private static Font bold() {
        if (alumniBold == null) alumniBold = load("/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf", 20F);
        return alumniBold;
    }

    private static Font load(String path, float size) {
        try (InputStream in = PremiumToast.class.getResourceAsStream(path)) {
            if (in != null) {
                return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(size);
            }
        } catch (Throwable ignored) {
            // fall back to a system font
        }
        return new Font("SansSerif", Font.PLAIN, Math.round(size));
    }
}
