package com.coint.theme;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Code-drawn skin for vanilla widgets. Mixins only forward widget state here, so all Minecraft
 * calls live in a normal (reobfuscated) class and the mixins stay mapping-free.
 */
public final class VanillaSkin {
    private static final int PANEL_TOP = 0xFF0A1A33;
    private static final int PANEL_BOTTOM = 0xFF061020;
    private static final int EDGE = 0xFF2F6BD8;
    private static final int EDGE_HOVER = 0xFF62D7FF;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int TEXT_MUTED = 0xFF8FA4C8;

    private VanillaSkin() {}

    /** False when the player picked the vanilla widget look in settings. */
    public static boolean enabled() {
        try {
            return !com.coint.ui.client.ClientPrefs.vanillaWidgets();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    /** Rounded-ish panel: outer edge + inset gradient, with real stepped corners. */
    private static void panel(GuiGraphics g, int x, int y, int w, int h,
                              int top, int bottom, int edge) {
        if (w <= 0 || h <= 0) return;
        int radius = Math.min(5, Math.min(w, h) / 2);
        roundedRect(g, x, y, w, h, radius, edge, edge);
        roundedRect(g, x + 1, y + 1, Math.max(1, w - 2), Math.max(1, h - 2),
                Math.max(1, radius - 1), top, bottom);
    }

    /** Filled rounded rectangle with a vertical gradient (per-row fills for the corners). */
    private static void roundedRect(GuiGraphics g, int x, int y, int w, int h,
                                    int radius, int top, int bottom) {
        int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
        if (r == 0) {
            g.fillGradient(x, y, x + w, y + h, top, bottom);
            return;
        }
        float span = Math.max(1F, h - 1F);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5D;
            int cut = (int) Math.round(r - Math.sqrt(Math.max(0D, r * r - dy * dy)));
            g.fill(x + cut, y + i, x + w - cut, y + i + 1, lerp(top, bottom, i / span));
            g.fill(x + cut, y + h - 1 - i, x + w - cut, y + h - i,
                    lerp(top, bottom, (h - 1 - i) / span));
        }
        g.fillGradient(x, y + r, x + w, y + h - r,
                lerp(top, bottom, r / span), lerp(top, bottom, (h - 1 - r) / span));
    }

    private static int lerp(int from, int to, float t) {
        t = Math.max(0F, Math.min(1F, t));
        int a = ((from >>> 24) & 0xFF);
        int r = Math.round(((from >> 16) & 0xFF) * (1F - t) + ((to >> 16) & 0xFF) * t);
        int g = Math.round(((from >> 8) & 0xFF) * (1F - t) + ((to >> 8) & 0xFF) * t);
        int b = Math.round((from & 0xFF) * (1F - t) + (to & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void button(GuiGraphics g, int x, int y, int w, int h,
                              boolean active, boolean hover, float alpha, Component message) {
        int top = active ? (hover ? 0xFF1D5BD0 : 0xFF123A78) : 0xFF0C1726;
        int bottom = active ? (hover ? 0xFF123C8C : 0xFF0A2044) : 0xFF070F1B;
        int edge = active ? (hover ? EDGE_HOVER : EDGE) : 0xFF16294B;
        panel(g, x, y, w, h, top, bottom, edge);
        int color = withAlpha(active ? TEXT : TEXT_MUTED, alpha);
        g.drawCenteredString(font(), message, x + w / 2, y + (h - 8) / 2, color);
    }

    public static void slider(GuiGraphics g, int x, int y, int w, int h,
                              double value, boolean active, boolean hover,
                              float alpha, Component message) {
        float v = (float) Math.max(0D, Math.min(1D, value));
        panel(g, x, y, w, h, 0xFF0E1E38, 0xFF081426, hover ? EDGE_HOVER : 0xFF23477F);

        int trackY = y + h - 5;
        int trackX = x + 6;
        int trackW = Math.max(1, w - 12);
        g.fill(trackX, trackY, trackX + trackW, trackY + 3, 0xFF061020);
        int fill = Math.round(trackW * v);
        if (fill > 0) {
            g.fillGradient(trackX, trackY, trackX + fill, trackY + 3,
                    0xFF175CFF, 0xFF62D7FF);
        }
        int knobX = Math.max(x + 3, Math.min(x + w - 11, trackX + fill - 4));
        int knobY = trackY - 3;
        roundedRect(g, knobX, knobY, 8, 8, 3, 0xFF62D7FF, hover ? 0xFFFFFFFF : 0xFF9BE7FF);
        g.renderOutline(knobX, knobY, 8, 8, 0xFF2F6BD8);

        int color = withAlpha(active ? TEXT : TEXT_MUTED, alpha);
        g.drawCenteredString(font(), message, x + w / 2, y + 3, color);
    }

    public static void checkbox(GuiGraphics g, int x, int y, int w, int h,
                                boolean selected, boolean showLabel,
                                boolean active, boolean hover, float alpha, Component message) {
        int size = Math.min(20, h);
        int top = active ? (hover ? 0xFF12315F : 0xFF0A1A33) : 0xFF0B1626;
        panel(g, x, y, size, size, top, PANEL_BOTTOM, hover ? EDGE_HOVER : EDGE);
        if (selected) {
            int cx = x + 5;
            int cy = y + 9;
            g.fill(cx, cy, cx + 10, cy + 3, 0xFF62D7FF);
            g.fill(cx + 4, cy - 4, cx + 7, cy + 7, 0xFF62D7FF);
        }
        if (showLabel) {
            g.drawString(font(), message, x + size + 4, y + (h - 8) / 2,
                    withAlpha(active ? TEXT : TEXT_MUTED, alpha), false);
        }
    }

    /** Recolours the two EditBox fills; text/cursor stay vanilla. */
    public static void editBoxFill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        if (!enabled()) {
            g.fill(x1, y1, x2, y2, color);
            return;
        }
        int mapped;
        if (color == -1) {
            mapped = 0xFF62D7FF;          // focused border
        } else if (color == -6250336) {
            mapped = 0xFF2F6BD8;          // unfocused border
        } else if (color == -16777216) {
            mapped = 0xF0060E18;          // field background
        } else {
            mapped = color;
        }
        g.fill(x1, y1, x2, y2, mapped);
    }

    public static void tooltipGradient(GuiGraphics g, int x1, int y1, int x2, int y2,
                                       int colorFrom, int colorTo) {
        if (!enabled()) {
            g.fillGradient(x1, y1, x2, y2, colorFrom, colorTo);
            return;
        }
        g.fillGradient(x1, y1, x2, y2, tooltipColor(colorFrom), tooltipColor(colorTo));
    }

    private static int tooltipColor(int color) {
        return switch (color) {
            case 0xF0100010 -> 0xF00A1626;   // vanilla background
            case 0x505000FF -> 0xCC2F6BD8;   // vanilla border a
            case 0x5028007F -> 0xCC175CFF;   // vanilla border b
            default -> color;
        };
    }

    /** Replaces the tiled dirt background with the COINT gradient. */
    public static void screenBackground(GuiGraphics g, int width, int height) {
        g.fillGradient(0, 0, width, height, 0xFF081326, 0xFF03070E);
        g.fillGradient(0, 0, width, height / 2, 0x24175CFF, 0x00000000);
    }

    /** Cosmic backdrop for settings screens: title-screen palette, glows, grid and aurora. */
    public static void optionsBackground(GuiGraphics g, int width, int height) {
        if (!enabled()) return;
        g.fillGradient(0, 0, width, height, 0xFF050C1A, 0xFF01030A);
        glow(g, (int) (width * 0.16D), (int) (height * 0.24D), Math.max(120, width / 4), 0x2A1F5FFF);
        glow(g, (int) (width * 0.86D), (int) (height * 0.78D), Math.max(110, width / 5), 0x227FD8FF);
        glow(g, (int) (width * 0.64D), (int) (height * 0.34D), Math.max(90, width / 6), 0x1E7A4CFF);

        int step = 64;
        for (int x = 0; x < width; x += step) {
            g.fill(x, 0, x + 1, height, 0x0E7FA8D8);
        }
        for (int y = 0; y < height; y += step) {
            g.fill(0, y, width, y + 1, 0x0E7FA8D8);
        }

        // two slow diagonal aurora bands, drawn as soft strips
        aurora(g, width, height, 0.16F, 0.32F, 0x127FD8FF);
        aurora(g, width, height, 0.52F, 0.22F, 0x0E8F7FFF);

        g.fillGradient(0, 0, width, height / 5, 0x3301040A, 0x00000000);
        g.fillGradient(0, height - height / 4, width, height, 0x00000000, 0x4401040A);
        g.fill(0, 0, width, 1, 0x552F6BD8);
        g.fill(0, height - 1, width, height, 0x552F6BD8);
    }

    private static void glow(GuiGraphics g, int cx, int cy, int radius, int argb) {
        int steps = 7;
        int a = (argb >>> 24) & 0xFF;
        int rgb = argb & 0xFFFFFF;
        for (int i = steps; i >= 1; i--) {
            int r = Math.max(2, radius * i / steps);
            int alpha = Math.max(2, a / steps);
            int color = (alpha << 24) | rgb;
            roundedRect(g, cx - r, cy - r, r * 2, r * 2, r, color, color);
        }
    }

    private static void aurora(GuiGraphics g, int width, int height, float start, float slope, int argb) {
        int band = Math.max(60, width / 9);
        int alpha = (argb >>> 24) & 0xFF;
        int rgb = argb & 0xFFFFFF;
        for (int y = 0; y < height; y += 3) {
            int cx = (int) (width * start + y * slope);
            int color = (alpha << 24) | rgb;
            g.fillGradient(cx - band, y, cx + band, y + 3, color, 0x00000000);
        }
    }

    /**
     * Tints a container panel after its vanilla texture has been drawn. Items, slot highlights and
     * labels are rendered later, so they stay fully readable.
     */
    public static void containerPanel(GuiGraphics g, int x, int y, int w, int h) {
        if (!enabled() || w <= 0 || h <= 0) return;
        g.renderOutline(x, y, Math.max(1, w), Math.max(1, h), 0xCC2F6BD8);
        g.fill(x + 2, y, x + w - 2, y + 2, 0xFF62D7FF);
    }

    /** Container titles use dark grey; on the blue panel they need a light colour. */
    public static int labelColor(int color) {
        if (!enabled()) return color;
        return color == 4210752 ? 0xFFE8F0FF : color;
    }

    public static int drawLabel(GuiGraphics g, Font font, Component text,
                                int x, int y, int color) {
        return g.drawString(font, text, x, y, labelColor(color), false);
    }

    public static int drawLabel(GuiGraphics g, Font font, String text,
                                int x, int y, int color) {
        return g.drawString(font, text, x, y, labelColor(color), false);
    }

    /** Tints the vanilla container texture itself (keeps slots/borders visible, unlike a film). */
    public static void containerTint(GuiGraphics g) {
        g.setColor(0.62F, 0.72F, 0.92F, 1F);
    }

    public static void containerTintReset(GuiGraphics g) {
        g.setColor(1F, 1F, 1F, 1F);
    }

    /**
     * Replaces the two hotbar sprites (182x22 background and 24x22 selection frame) and passes
     * every other blit through unchanged.
     */
    public static void hotbarBlit(GuiGraphics g, net.minecraft.resources.ResourceLocation texture,
                                  int x, int y, int u, int v, int w, int h) {
        if (enabled()) {
            if (w == 182 && h == 22) {
                // Airy glass bar: mostly transparent, thin border, soft top highlight.
                roundedRect(g, x, y, w, h, 5, 0x992F6BD8, 0x662F6BD8);
                roundedRect(g, x + 1, y + 1, w - 2, h - 2, 4, 0x8C071426, 0x80040B16);
                g.fillGradient(x + 2, y + 1, x + w - 2, y + 8, 0x1EFFFFFF, 0x00FFFFFF);
                g.fill(x + 3, y + 1, x + w - 3, y + 2, 0x8862D7FF);
                for (int i = 1; i < 9; i++) {
                    int sx = x + 1 + i * 20;
                    g.fill(sx, y + 2, sx + 1, y + h - 2, 0x55335A8C);
                }
                return;
            }
            if (w == 24 && h == 22) {
                // Soft glow + light selection frame; interior stays transparent.
                roundedRect(g, x - 1, y - 1, w + 2, h + 2, 6, 0x2262D7FF, 0x2262D7FF);
                roundedRect(g, x, y, w, h, 5, 0xCC62D7FF, 0xCC62D7FF);
                roundedRect(g, x + 1, y + 1, w - 2, h - 2, 4, 0x330A1728, 0x330A1728);
                return;
            }
        }
        g.blit(texture, x, y, u, v, w, h);
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255F)));
        return (a << 24) | (color & 0xFFFFFF);
    }
}
