package com.coint.ui.client.radio;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/** Baked single-line text with a marquee for long strings (now playing, station names). */
final class RadioText {
    record Strip(ResourceLocation texture, int width, int height, long born) { }

    private static final Map<String, Strip> CACHE =
            new LinkedHashMap<>(32, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Strip> eldest) {
                    if (size() > 32) {
                        Minecraft.getInstance().getTextureManager().release(eldest.getValue().texture());
                        return true;
                    }
                    return false;
                }
            };

    /** Old/new text crossfade with a small vertical slide, used for radio titles/tracks. */
    static final class Transition {
        private String text = "";
        private String lastSignature = "";
        private Strip current;
        private Strip previous;
        private long changedAt;
        private float lastPx;
        private boolean lastBold;

        void update(String value, float fontPx, boolean boldFace) {
            String next = value == null ? "" : value;
            String signature = RadioFonts.signature();
            if (next.equals(text) && Math.abs(fontPx - lastPx) < 0.01F && boldFace == lastBold
                    && signature.equals(lastSignature)) {
                return;
            }
            previous = current;
            text = next;
            lastPx = fontPx;
            lastBold = boldFace;
            lastSignature = signature;
            current = next.isBlank() ? null : make(next, fontPx, boldFace);
            changedAt = System.currentTimeMillis();
        }

        void draw(GuiGraphics g, int left, int top, int maxWidth, int gs, boolean animate) {
            long elapsed = System.currentTimeMillis() - changedAt;
            if (current == null) return;
            if (previous == null || !animate || elapsed > 280L) {
                RadioText.draw(g, current, left, top, maxWidth, gs, animate);
                return;
            }
            float t = elapsed / 280F;
            int shift = Math.round(10F * t);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F - t);
            RadioText.draw(g, previous, left, top - shift, maxWidth, gs, false);
            RenderSystem.setShaderColor(1F, 1F, 1F, t);
            RadioText.draw(g, current, left, top + 10 - shift, maxWidth, gs, false);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }

        void drawCentered(GuiGraphics g, int centerX, int top, int maxWidth, int gs,
                          boolean animate) {
            if (current == null) return;
            long elapsed = System.currentTimeMillis() - changedAt;
            if (previous == null || !animate || elapsed > 280L) {
                RadioText.drawCentered(g, current, centerX, top, maxWidth, gs, animate);
                return;
            }
            float t = elapsed / 280F;
            int shift = Math.round(10F * t);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F - t);
            RadioText.drawCentered(g, previous, centerX, top - shift, maxWidth, gs, false);
            RenderSystem.setShaderColor(1F, 1F, 1F, t);
            RadioText.drawCentered(g, current, centerX, top + 10 - shift, maxWidth, gs, false);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }
    }

    private RadioText() {
    }

    static Strip make(String text, float fontPx, boolean boldFace) {
        if (text == null || text.isBlank() || fontPx < 1) return null;
        int sizeKey = Math.max(1, Math.round(fontPx));
        String key = RadioFonts.signature() + "|" + sizeKey + "|" + boldFace + "|" + text;
        Strip cached = CACHE.get(key);
        if (cached != null) return cached;

        try {
            Font font = boldFace ? RadioFonts.bold(fontPx) : RadioFonts.regular(fontPx);
            BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D pg = probe.createGraphics();
            pg.setFont(font);
            java.awt.FontMetrics fm = pg.getFontMetrics();
            int textW = fm.stringWidth(text);
            int ascent = fm.getAscent();
            int descent = fm.getDescent();
            pg.dispose();

            int lineH = ascent + descent;
            int pw = Math.max(1, textW + Math.round(fontPx * 0.5F));
            int ph = Math.max(Math.round(fontPx * 1.5F), lineH + 2);
            int baseline = ascent + Math.max(0, (ph - lineH) / 2);
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(font);
            g.setColor(new Color(0xF2F7FF));
            g.drawString(text, Math.round(fontPx * 0.25F), baseline);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            texture.setFilter(true, false);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "radio_text/" + Integer.toHexString(key.hashCode()) + "_" + pw + "x" + ph);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            Strip value = new Strip(location, pw, ph, System.currentTimeMillis());
            CACHE.put(key, value);
            return value;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[RADIO] text texture failed: {}", t.toString());
            return null;
        }
    }

    static void draw(GuiGraphics g, Strip strip, int left, int top, int maxWidth, int gs,
                     boolean animate) {
        if (strip == null || maxWidth <= 0) return;
        int guiW = Math.max(1, Math.round(strip.width() / (float) gs));
        int guiH = Math.max(1, Math.round(strip.height() / (float) gs));

        if (guiW <= maxWidth) {
            drawTexture(g, strip.texture(), left, top, guiW, guiH);
            return;
        }

        g.enableScissor(left, top, left + maxWidth, top + guiH);
        int gap = Math.max(24, Math.round(maxWidth * 0.18F));
        if (!animate) {
            drawTexture(g, strip.texture(), left, top, guiW, guiH);
        } else {
            // Sub-pixel scroll: a whole-pixel offset at 60 fps moves in uneven 0/1 px steps and
            // reads as stutter. Linear filtering keeps the float offset smooth.
            float cycle = guiW + gap;
            float offset = ((System.currentTimeMillis() - strip.born()) / 1000F * 28F) % cycle;
            float x = left - offset;
            drawTexture(g, strip.texture(), x, top, guiW, guiH);
            drawTexture(g, strip.texture(), x + cycle, top, guiW, guiH);
        }
        g.disableScissor();
    }

    static void drawCentered(GuiGraphics g, Strip strip, int centerX, int top, int maxWidth,
                             int gs, boolean animate) {
        if (strip == null || maxWidth <= 0) return;
        int guiW = Math.max(1, Math.round(strip.width() / (float) gs));
        if (guiW <= maxWidth) {
            draw(g, strip, centerX - guiW / 2, top, maxWidth, gs, false);
        } else {
            draw(g, strip, centerX - maxWidth / 2, top, maxWidth, gs, animate);
        }
    }

    private static void drawTexture(GuiGraphics g, ResourceLocation texture,
                                    int x, int y, int w, int h) {
        drawTexture(g, texture, (float) x, (float) y, w, h);
    }

    private static void drawTexture(GuiGraphics g, ResourceLocation texture,
                                    float x, float y, int w, int h) {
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
}
