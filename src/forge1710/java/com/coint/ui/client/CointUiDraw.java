package com.coint.ui.client;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

final class CointUiDraw {

    private static final int CURVE_STEPS = 6;
    private static final float[] SIN = new float[4 * CURVE_STEPS + 1];
    private static final float[] COS = new float[SIN.length];
    private static final Map<String, FontSheet> FONTS = new HashMap<>();

    static {
        for (int i = 0; i < SIN.length; i++) {
            double angle = Math.PI + Math.PI * i / (2 * CURVE_STEPS);
            SIN[i] = (float) Math.sin(angle);
            COS[i] = (float) Math.cos(angle);
        }
    }

    private CointUiDraw() {}

    static void rounded(float x, float y, float w, float h, float radius, int top, int bottom) {
        if (w <= 0F || h <= 0F) return;
        float r = Math.min(radius, Math.min(w, h) / 2F);
        Tessellator tess = begin(GL11.GL_TRIANGLES);
        float centerX = x + w / 2F;
        float centerY = y + h / 2F;
        int centerColor = mix(top, bottom, 0.5F);
        float previousX = x;
        float previousY = y + r;
        for (int corner = 0; corner < 4; corner++) {
            float cx = x + (corner == 0 || corner == 3 ? r : w - r);
            float cy = y + (corner < 2 ? r : h - r);
            for (int k = 0; k <= CURVE_STEPS; k++) {
                int i = corner * CURVE_STEPS + k;
                float px = cx + r * COS[i];
                float py = cy + r * SIN[i];
                vertex(tess, centerX, centerY, centerColor);
                vertex(tess, px, py, mix(top, bottom, (py - y) / h));
                vertex(tess, previousX, previousY, mix(top, bottom, (previousY - y) / h));
                previousX = px;
                previousY = py;
            }
        }
        vertex(tess, centerX, centerY, centerColor);
        vertex(tess, x, y + r, mix(top, bottom, r / h));
        vertex(tess, previousX, previousY, mix(top, bottom, (previousY - y) / h));
        end(tess);
    }

    static void glow(float x, float y, float rx, float ry, int color) {
        Tessellator tess = begin(GL11.GL_TRIANGLES);
        int fade = color & 0xFFFFFF;
        for (int i = 1; i < SIN.length; i++) {
            vertex(tess, x, y, color);
            vertex(tess, x + rx * COS[i], y + ry * SIN[i], fade);
            vertex(tess, x + rx * COS[i - 1], y + ry * SIN[i - 1], fade);
        }
        end(tess);
    }

    static void line(float x, float y, float x2, float y2, int color) {
        Tessellator tess = begin(GL11.GL_LINES);
        color(tess, color);
        tess.addVertex(x, y, 0);
        tess.addVertex(x2, y2, 0);
        end(tess);
    }

    static void triangle(float ax, float ay, float bx, float by, float cx, float cy, int color) {
        Tessellator tess = begin(GL11.GL_TRIANGLES);
        color(tess, color);
        tess.addVertex(ax, ay, 0);
        tess.addVertex(cx, cy, 0);
        tess.addVertex(bx, by, 0);
        end(tess);
    }

    private static Tessellator begin(int primitive) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        Tessellator tess = Tessellator.instance;
        tess.startDrawing(primitive);
        return tess;
    }

    private static void end(Tessellator tess) {
        tess.draw();
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = a >>> shift & 255;
            int to = b >>> shift & 255;
            result |= Math.round(from + (to - from) * t) << shift;
        }
        return result;
    }

    static int alpha(int color, float fraction) {
        return color & 0xFFFFFF | Math.round((color >>> 24) * Math.max(0F, Math.min(1F, fraction))) << 24;
    }

    private static void color(Tessellator tess, int color) {
        tess.setColorRGBA(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24);
    }

    private static void vertex(Tessellator tess, float x, float y, int color) {
        color(tess, color);
        tess.addVertex(x, y, 0);
    }

    static void texture(String domain, String path, float x, float y, float w, float h, int color) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(new ResourceLocation(domain, path));
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        color(tess, color);
        quad(tess, x, y, w, h, 0, 0, 1, 1);
        tess.draw();
    }

    private static void quad(Tessellator tess, float x, float y, float w, float h, double u, double v, double u2,
        double v2) {
        tess.addVertexWithUV(x, y + h, 0, u, v2);
        tess.addVertexWithUV(x + w, y + h, 0, u2, v2);
        tess.addVertexWithUV(x + w, y, 0, u2, v);
        tess.addVertexWithUV(x, y, 0, u, v);
    }

    static FontSheet font(String path) {
        return FONTS.computeIfAbsent(path, FontSheet::new);
    }

    static final class FontSheet {

        private static final int SIZE = 36;
        private static final int ATLAS = 1024;
        private static final int CELL_H = 52;
        private static final String PUNCTUATION = "…–—−’‘“”←→‹›✓×≡●·∞";

        private record Glyph(int x, int y, int width, int advance) {}

        private final Map<Character, Glyph> glyphs = new HashMap<>();
        private final ResourceLocation texture;

        private FontSheet(String path) {
            Font fallback = new Font(Font.SANS_SERIF, Font.PLAIN, SIZE);
            Font face = fallback;
            try (InputStream input = CointUiDraw.class.getResourceAsStream("/assets/coint_cosmetics/" + path)) {
                if (input != null) face = Font.createFont(Font.TRUETYPE_FONT, input)
                    .deriveFont((float) SIZE);
            } catch (IOException | FontFormatException ignored) {}
            BufferedImage image = new BufferedImage(ATLAS, ATLAS, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(java.awt.Color.WHITE);
            StringBuilder characters = new StringBuilder(PUNCTUATION);
            for (char c = 32; c <= 126; c++) characters.append(c);
            for (char c = 160; c <= 255; c++) characters.append(c);
            for (char c = 0x400; c <= 0x45F; c++) characters.append(c);
            int x = 0;
            int y = 0;
            for (int i = 0; i < characters.length(); i++) {
                char c = characters.charAt(i);
                g.setFont(face.canDisplay(c) ? face : fallback);
                FontMetrics metrics = g.getFontMetrics();
                int advance = metrics.charWidth(c);
                int width = advance + 6;
                if (x + width >= ATLAS) {
                    x = 0;
                    y += CELL_H;
                }
                glyphs.put(c, new Glyph(x, y, width, advance));
                g.drawString(String.valueOf(c), x + 3, y + metrics.getAscent());
                x += width;
            }
            g.dispose();
            int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();
            for (int i = 0; i < pixels.length; i++) pixels[i] |= 0xFFFFFF;
            texture = Minecraft.getMinecraft()
                .getTextureManager()
                .getDynamicTextureLocation("coint_gtnh_font", new DynamicTexture(image));
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            if (GLContext.getCapabilities().OpenGL30) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 3);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            }
        }

        float width(String value, float size) {
            int width = 0;
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '\u00a7' && i + 1 < value.length()) {
                    i++;
                    continue;
                }
                width += glyph(c).advance;
            }
            return width * (size / SIZE);
        }

        String trim(String value, float size, float available) {
            if (width(value, size) <= available) return value;
            float w = width("…", size);
            int i = 0;
            for (; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '\u00a7' && i + 1 < value.length()) {
                    i++;
                    continue;
                }
                w += glyph(c).advance * size / SIZE;
                if (w > available) break;
            }
            return value.substring(0, i)
                .stripTrailing() + "…";
        }

        void draw(String value, float x, float y, float size, int color) {
            if (value.isEmpty() || (color >>> 24) == 0) return;
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(texture);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            float unit = size / SIZE;
            Tessellator tess = Tessellator.instance;
            tess.startDrawingQuads();
            color(tess, color);
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '\u00a7' && i + 1 < value.length()) {
                    i++;
                    continue;
                }
                Glyph glyph = glyph(c);
                if (c != ' ') {
                    quad(
                        tess,
                        x - 3 * unit,
                        y,
                        glyph.width * unit,
                        CELL_H * unit,
                        glyph.x / (double) ATLAS,
                        glyph.y / (double) ATLAS,
                        (glyph.x + glyph.width) / (double) ATLAS,
                        (glyph.y + CELL_H) / (double) ATLAS);
                }
                x += glyph.advance * unit;
            }
            tess.draw();
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        }

        private Glyph glyph(char c) {
            return glyphs.getOrDefault(c, glyphs.get('?'));
        }
    }
}
