package com.coint.ui.client.menu;

import com.coint.ui.client.L10n;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;

import java.io.FileNotFoundException;
import java.io.InputStream;

/**
 * The COINT loading screen: rendered straight on top of Minecraft's own loading overlay.
 *
 * <p>No resource-pack lookups: the wordmark and the atom mark are read from the mod jar into
 * {@link DynamicTexture}s, so the screen works even before the first resource reload finished.</p>
 *
 * <p>Everything is laid out on a 1920x1080 artboard and scaled with one factor, so the splash
 * looks the same at 1280x720 and at 4K.</p>
 */
public final class CointSplash {
    private static final ResourceLocation MARK = rl("coint_mark");
    private static final ResourceLocation WORD = rl("coint_wordmark");
    private static final ResourceLocation SUB = rl("coint_sub");
    private static final ResourceLocation GLOW = rl("coint_glow");
    private static final ResourceLocation BAR_TRACK = rl("coint_bar_track");
    private static final ResourceLocation BAR_FILL = rl("coint_bar_fill");

    private static final int STARS = 70;

    private static final int MARK_W = 512;
    private static final int MARK_H = 512;
    private static final int WORD_W = 3757;
    private static final int WORD_H = 280;
    private static final int SUB_W = 775;
    private static final int SUB_H = 45;

    private static final int INK = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFF64789C;
    private static final int CYAN = 0xFF62D7FF;
    private static final int BLUE = 0xFF4169F5;

    private static boolean installed;
    private static boolean failed;
    private static long firstFrame;
    private static String version = "dev";

    private CointSplash() {}

    private static ResourceLocation rl(String name) {
        return new ResourceLocation("coint_ui", "textures/gui/menu/" + name + ".png");
    }

    /** {@code false} means the art could not be loaded and the vanilla splash should be used. */
    public static boolean available() {
        return installed && !failed;
    }

    public static void disable(Throwable reason) {
        if (!failed) {
            failed = true;
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] splash disabled: {}", reason.toString());
        }
    }

    /** Registers the textures once. Called from the overlay constructor on the render thread. */
    public static void install() {
        if (installed || failed) return;
        installed = true;
        try {
            var tm = Minecraft.getInstance().getTextureManager();
            tm.register(MARK, load("coint_mark.png"));
            tm.register(WORD, load("coint_wordmark.png"));
            tm.register(SUB, load("coint_sub.png"));
            tm.register(GLOW, load("coint_glow.png"));
            tm.register(BAR_TRACK, load("coint_bar_track.png"));
            tm.register(BAR_FILL, load("coint_bar_fill.png"));
            try {
                version = ModList.get().getModContainerById("coint_ui")
                        .map(c -> c.getModInfo().getVersion().toString())
                        .orElse("dev");
            } catch (Throwable ignored) {
                // keep "dev"
            }
        } catch (Throwable t) {
            failed = true;
            installed = false;
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] splash textures unavailable: {}", t.toString());
        }
    }

    private static DynamicTexture load(String name) throws Exception {
        String path = "/assets/coint_ui/textures/gui/menu/" + name;
        try (InputStream in = CointSplash.class.getResourceAsStream(path)) {
            if (in == null) throw new FileNotFoundException(path);
            NativeImage image = NativeImage.read(in);
            DynamicTexture texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            return texture;
        }
    }

    /**
     * @param progress reload progress 0..1
     * @param alpha    overall opacity (fade in/out)
     * @param now      {@link net.minecraft.Util#getMillis()}
     */
    public static void render(GuiGraphics g, int width, int height, float progress, float alpha, long now) {
        render(g, width, height, progress, alpha, now, null);
    }

    /**
     * @param statusText vanilla status line for world/server loading ({@code null} keeps the
     *                   default {@code ЗАГРУЗКА — N%} text); a negative progress draws an
     *                   indeterminate moving bar (no real progress available while connecting).
     */
    public static void render(GuiGraphics g, int width, int height, float progress, float alpha,
                              long now, String statusText) {
        if (alpha <= 0.003F) return;
        if (firstFrame == 0L) firstFrame = now;
        float intro = Mth.clamp((now - firstFrame) / 800F, 0F, 1F);
        intro = 1F - (1F - intro) * (1F - intro) * (1F - intro);

        float s = Math.max(0.35F, Math.min(width / 1920F, height / 1080F));
        float cx = width / 2F;
        float t = now / 1000F;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Procedural backdrop: gradients and particles only, no raster planet.
        // Always opaque; the fade is a separate black overlay at the end.
        g.fillGradient(0, 0, width, height, 0xFF03060C, 0xFF0B1626);

        drawBackdrop(g, width, height, s, t, alpha, now);

        // ------------------------------------------------------------ centered lockup
        float wordW = Math.min(760F * s, width * 0.64F);
        float wordH = wordW * WORD_H / WORD_W;
        float wordY = height * 0.33F - wordH / 2F;
        float logoAlpha = alpha * intro;
        blit(g, WORD, cx - wordW / 2F, wordY, wordW, wordH, WORD_W, WORD_H,
                logoAlpha, 1F);
        drawSweep(g, cx - wordW / 2F, wordY, wordW, wordH, t, logoAlpha);

        // --------------------------------------------------------------- progress
        if (statusText == null) {
            int pct = Math.round(Mth.clamp(progress, 0F, 1F) * 100F);
            drawCentered(g, L10n.tr("coint_ui.splash.loading", pct), cx, height * 0.615F,
                    2.0F * s, INK, alpha);
        } else {
            drawCentered(g, statusText, cx, height * 0.615F, 2.0F * s, INK, alpha);
        }

        float barW = Math.min(620F * s, width * 0.55F);
        float barH = Math.max(9F, 14F * s);
        float barX = cx - barW / 2F;
        float barY = height * 0.672F;
        blit(g, BAR_TRACK, barX, barY, barW, barH, 1024, 44, alpha, 1F);

        if (progress < 0F) {
            // Connecting to a server: no progress number exists, run a soft ping-pong fill.
            float fillW = barW * 0.30F;
            float pos = 0.5F + 0.5F * (float) Math.sin(t * 2.1D);
            float x = barX + (barW - fillW) * pos;
            blit(g, BAR_FILL, x, barY, fillW, barH, 1024, 44, alpha, 1F);
        } else {
            float fill = Mth.clamp(progress, 0F, 1F);
            if (fill > 0.001F) {
                float fillW = Math.max(barH * 1.6F, barW * fill);
                blit(g, BAR_FILL, barX, barY, fillW, barH, 1024, 44, alpha, 1F);
                float head = barX + fillW;
                g.fill(Math.round(head - 1F), Math.round(barY - 2F),
                        Math.round(head + 1F), Math.round(barY + barH + 2F),
                        withAlpha(0xFFEAF7FF, alpha * 0.85F));
            }
        }

        // ------------------------------------------------------------------ footer
        float margin = Math.max(40F, width * 0.035F);
        drawLeft(g, L10n.tr("coint_ui.menu.legal1"), margin, height - 34F * s, 0.78F * s, DIM, alpha * 0.75F);
        drawLeft(g, L10n.tr("coint_ui.menu.legal2"), margin, height - 22F * s, 0.78F * s, MUTED, alpha * 0.75F);
        drawRight(g, "COINT GTO  " + version, width - margin, height - 30F * s, 0.9F * s, MUTED, alpha * 0.75F);

        if (alpha < 0.999F) {
            g.fill(0, 0, width, height, withAlpha(0xFF000000, 1F - alpha));
        }
    }

    /**
     * Error variant for the disconnect screen: same backdrop and wordmark, no progress bar.
     * Title, reason and details are vanilla texts passed by the caller.
     */
    public static void renderError(GuiGraphics g, int width, int height, String title,
                                   String reason, String details, long now) {
        if (firstFrame == 0L) firstFrame = now;
        float s = Math.max(0.35F, Math.min(width / 1920F, height / 1080F));
        float cx = width / 2F;
        float t = now / 1000F;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.fillGradient(0, 0, width, height, 0xFF03060C, 0xFF0B1626);
        drawBackdrop(g, width, height, s, t, 1F, now);

        // Wordmark sits higher: the error card owns the centre of the screen.
        float wordW = Math.min(620F * s, width * 0.50F);
        float wordH = wordW * WORD_H / WORD_W;
        float wordY = height * 0.145F - wordH / 2F;
        blit(g, WORD, cx - wordW / 2F, wordY, wordW, wordH, WORD_W, WORD_H, 1F, 1F);

        // One readable block instead of three far-apart lines.
        float cardW = Math.min(940F * s, width * 0.80F);
        float cardH = Math.min(340F * s, height * 0.48F);
        float cardX = cx - cardW / 2F;
        float cardY = height * 0.315F;
        drawErrorCard(g, cardX, cardY, cardW, cardH, s);

        // Scales have a floor: on small windows the vanilla 8 px font stays unreadable.
        float titleScale = Math.max(1.8F, 3.0F * s);
        float reasonScale = Math.max(1.25F, 2.0F * s);
        float detailScale = Math.max(0.95F, 1.35F * s);

        String detail = details == null ? "" : details.trim();
        if (detail.equals(reason)) detail = "";
        if (detail.length() > 140) detail = detail.substring(0, 139) + "…";

        float gap1 = 12F + 6F * s;
        float gap2 = 8F + 4F * s;
        float block = 9F * titleScale + gap1 + 9F * reasonScale
                + (detail.isEmpty() ? 0F : gap2 + 9F * detailScale);
        float y = cardY + Math.max(16F * s, (cardH - block) / 2F);

        // Accent rule above the headline (fades out at both ends).
        float ruler = Math.min(150F * s, cardW * 0.22F);
        int ruleY0 = Math.round(y - 15F * s);
        int ruleY1 = Math.round(y - 12F * s);
        g.fillGradient(Math.round(cx - ruler / 2F), ruleY0, Math.round(cx - ruler / 8F), ruleY1,
                0x00FF6B6B, 0xFFFF6B6B);
        g.fillGradient(Math.round(cx + ruler / 8F), ruleY0, Math.round(cx + ruler / 2F), ruleY1,
                0xFFFF6B6B, 0x00FF6B6B);

        drawCentered(g, title, cx, y, fit(title, cardW * 0.86F, titleScale), 0xFFFF8A9A, 1F);
        y += 9F * titleScale + gap1;
        drawCentered(g, reason, cx, y, fit(reason, cardW * 0.86F, reasonScale), 0xFFEAF0FF, 1F);
        if (!detail.isEmpty()) {
            y += 9F * reasonScale + gap2;
            drawCentered(g, detail, cx, y, fit(detail, cardW * 0.90F, detailScale), 0xFF8FA4C8, 1F);
        }

        float margin = Math.max(40F, width * 0.035F);
        drawLeft(g, L10n.tr("coint_ui.menu.legal1"), margin, height - 34F * s, 0.78F * s, DIM, 0.75F);
        drawLeft(g, L10n.tr("coint_ui.menu.legal2"), margin, height - 22F * s, 0.78F * s, MUTED, 0.75F);
    }

    /** Rounded plate in the design-system palette: 1 px border, vertical gradient, red accent. */
    private static void drawErrorCard(GuiGraphics g, float x, float y, float w, float h, float s) {
        int x0 = Math.round(x);
        int y0 = Math.round(y);
        int x1 = Math.round(x + w);
        int y1 = Math.round(y + h);
        int radius = Math.max(8, Math.round(14F * s));
        fillRoundRect(g, x0, y0, x1, y1, radius, 0xCC2F6BD8);
        fillRoundRectGradient(g, x0 + 1, y0 + 1, x1 - 1, y1 - 1, Math.max(2, radius - 1),
                0xFF061020, 0xFF0A1A33);
        int inset = Math.max(2, radius / 2);
        g.fillGradient(x0 + inset, y0 + 2, x1 - inset, y0 + 4, 0x55FF6B6B, 0x00FF6B6B);
    }

    /** Rounded rectangle, solid colour, drawn as scanlines so it sits in one batch. */
    public static void fillRoundRect(GuiGraphics g, int x0, int y0, int x1, int y1,
                                     int radius, int color) {
        if (x1 <= x0 || y1 <= y0) return;
        int r = Math.max(0, Math.min(radius, Math.min((x1 - x0) / 2, (y1 - y0) / 2)));
        if (r == 0) {
            g.fill(x0, y0, x1, y1, color);
            return;
        }
        int coreTop = y0 + r;
        int coreBottom = y1 - r;
        if (coreBottom > coreTop) g.fill(x0, coreTop, x1, coreBottom, color);
        for (int y = y0; y < Math.min(coreTop, y1); y++) {
            int inset = roundInset(y, y0, y1, r);
            g.fill(x0 + inset, y, x1 - inset, y + 1, color);
        }
        for (int y = Math.max(coreBottom, y0); y < y1; y++) {
            int inset = roundInset(y, y0, y1, r);
            g.fill(x0 + inset, y, x1 - inset, y + 1, color);
        }
    }

    /** Rounded rectangle with a vertical gradient. */
    public static void fillRoundRectGradient(GuiGraphics g, int x0, int y0, int x1, int y1,
                                             int radius, int top, int bottom) {
        if (x1 <= x0 || y1 <= y0) return;
        int r = Math.max(0, Math.min(radius, Math.min((x1 - x0) / 2, (y1 - y0) / 2)));
        int height = y1 - y0;
        if (r == 0) {
            g.fillGradient(x0, y0, x1, y1, top, bottom);
            return;
        }
        int coreTop = y0 + r;
        int coreBottom = y1 - r;
        float span = Math.max(1F, height - 1F);
        if (coreBottom > coreTop) {
            g.fillGradient(x0, coreTop, x1, coreBottom,
                    mixColor(top, bottom, (coreTop - y0) / span),
                    mixColor(top, bottom, (coreBottom - y0) / span));
        }
        for (int y = y0; y < Math.min(coreTop, y1); y++) {
            int inset = roundInset(y, y0, y1, r);
            g.fill(x0 + inset, y, x1 - inset, y + 1, mixColor(top, bottom, (y - y0) / span));
        }
        for (int y = Math.max(coreBottom, y0); y < y1; y++) {
            int inset = roundInset(y, y0, y1, r);
            g.fill(x0 + inset, y, x1 - inset, y + 1, mixColor(top, bottom, (y - y0) / span));
        }
    }

    private static int roundInset(int y, int y0, int y1, int r) {
        int fromEdge = Math.min(y - y0, y1 - 1 - y);
        if (fromEdge >= r) return 0;
        double dy = r - fromEdge - 0.5D;
        return (int) Math.round(r - Math.sqrt(Math.max(0D, (double) r * r - dy * dy)));
    }

    private static int mixColor(int from, int to, float t) {
        t = Mth.clamp(t, 0F, 1F);
        int a = Math.round(((from >>> 24) & 255)
                + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * t);
        int r = Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
        int g = Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static float fit(String text, float maxWidth, float preferred) {
        if (text == null || text.isBlank()) return preferred;
        float natural = Minecraft.getInstance().font.width(text) * preferred;
        return natural <= maxWidth ? preferred : preferred * (maxWidth / natural);
    }

    private static void drawBackdrop(GuiGraphics g, int w, int h, float s, float t, float alpha, long now) {
        // starfield
        for (int i = 0; i < STARS; i++) {
            float px = hash(i, 1) * w;
            float py = hash(i, 2) * h;
            float twinkle = 0.25F + 0.75F * (0.5F + 0.5F * (float) Math.sin(t * (0.6D + (i % 5) * 0.13D)
                    + i * 1.9D));
            int size = i % 11 == 0 ? 2 : 1;
            g.fill(Math.round(px), Math.round(py), Math.round(px) + size, Math.round(py) + size,
                    withAlpha(i % 4 == 0 ? 0xFF9EC5FF : 0xFFEAF0FF, alpha * 0.42F * twinkle));
        }

        // photons: fast bright streaks with a fading tail
        for (int i = 0; i < 12; i++) {
            float dir = (i % 2 == 0) ? 1F : -1F;
            float speed = 60F + (i % 4) * 20F;
            float raw = hash(i, 3) * (w + 200F) + t * speed * dir;
            float px = ((raw % (w + 200F)) + (w + 200F)) % (w + 200F) - 100F;
            float py = hash(i, 4) * h + (float) Math.sin(t * 0.45D + i) * 20F;
            float vy = ((i % 3) - 1) * 0.3F;
            for (int trail = 0; trail < 4; trail++) {
                float tx = px - dir * trail * 4F;
                float ty = py - vy * trail * 4F;
                int size = trail == 0 ? 2 : 1;
                g.fill(Math.round(tx), Math.round(ty), Math.round(tx) + size, Math.round(ty) + size,
                        withAlpha(i % 3 == 0 ? CYAN : 0xFFEAF0FF,
                                alpha * (0.45F - trail * 0.08F)));
            }
        }

        // quarks: drifting points with short trails
        for (int i = 0; i < 24; i++) {
            float px = hash(i, 5) * w + (float) Math.sin(t * 0.28D + i) * 32F;
            float py = hash(i, 6) * h + (float) Math.cos(t * 0.22D + i * 0.7D) * 24F;
            for (int trail = 2; trail >= 0; trail--) {
                float tx = px - (float) Math.cos(t * 0.4D + i) * trail * 4F;
                float ty = py - (float) Math.sin(t * 0.4D + i) * trail * 4F;
                g.fill(Math.round(tx), Math.round(ty), Math.round(tx) + 2, Math.round(ty) + 2,
                        withAlpha(trail == 0 ? 0xFFEAF7FF : (i % 4 == 0 ? CYAN : 0xFF8FB4FF),
                                alpha * (trail == 0 ? 0.75F : 0.25F - trail * 0.07F)));
            }
        }
    }

    /** Tilted atom rings, electrons and a slowly expanding pulse ring behind the logo. */
    private static void drawAtom(GuiGraphics g, float cx, float cy, float size, float t, float alpha) {
        float rx = size * 0.78F;
        float ry = rx * 0.30F;
        for (int i = 0; i < 2; i++) {
            float rot = (float) (t * 0.18D) + i * (float) Math.PI / 2.4F;
            int color = i % 2 == 0 ? 0xFF4169F5 : 0xFF62D7FF;
            ellipse(g, cx, cy, rx * (1F - i * 0.10F), ry, rot, color, alpha * (0.34F - i * 0.06F));
        }

        // electrons: a bright head and three faded trail dots on each ring
        for (int i = 0; i < 2; i++) {
            float rot = (float) (t * 0.18D) + i * (float) Math.PI / 3F;
            float speed = 1.1F + i * 0.35F;
            for (int trail = 3; trail >= 0; trail--) {
                double a = t * speed + i * 2.1D - trail * 0.055D;
                float px = cx + (float) (Math.cos(a) * rx * (1F - i * 0.10F) * Math.cos(rot)
                        - Math.sin(a) * ry * Math.sin(rot));
                float py = cy + (float) (Math.cos(a) * rx * (1F - i * 0.10F) * Math.sin(rot)
                        + Math.sin(a) * ry * Math.cos(rot));
                int dot = trail == 0 ? Math.max(2, Math.round(3F * (size / 128F))) : 1;
                g.fill(Math.round(px), Math.round(py), Math.round(px) + dot, Math.round(py) + dot,
                        withAlpha(trail == 0 ? 0xFFEAF7FF : 0xFF62D7FF,
                                alpha * (trail == 0 ? 0.95F : 0.30F - trail * 0.07F)));
            }
        }

        // one pulse every 3.4s: a ring leaving the logo
        float phase = (t % 3.4F) / 3.4F;
        float radius = size * (0.55F + phase * 1.25F);
        float pulse = (1F - phase) * (1F - phase) * 0.28F * alpha;
        if (pulse > 0.01F) ellipse(g, cx, cy, radius, radius * 0.94F, 0F, 0xFF62D7FF, pulse);
    }

    /**
     * Dense 1 px steps overlap into a continuous hairline: GuiGraphics has no line primitive and
     * sparser dots read as "outlines", which looked cheap.
     */
    private static void ellipse(GuiGraphics g, float cx, float cy, float rx, float ry,
                                float rot, int rgb, float alpha) {
        if (alpha <= 0.01F) return;
        int steps = 420;
        float cos = (float) Math.cos(rot);
        float sin = (float) Math.sin(rot);
        int color = withAlpha(rgb, alpha);
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2D / steps;
            float ex = (float) Math.cos(a) * rx;
            float ey = (float) Math.sin(a) * ry;
            float px = cx + ex * cos - ey * sin;
            float py = cy + ex * sin + ey * cos;
            int x = Math.round(px);
            int y = Math.round(py);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static float hash(int i, int salt) {
        double v = Math.sin(i * 12.9898D + salt * 78.233D) * 43758.5453D;
        return (float) (v - Math.floor(v));
    }

    private static void drawSweep(GuiGraphics g, float x, float y, float w, float h, float t, float alpha) {
        float period = 3.6F;
        float phase = (t % period) / period;
        float band = 150F;
        float sx = x - band + (w + band * 2F) * phase;
        int strips = 12;
        float strip = band / strips;
        g.enableScissor(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
        for (int i = 0; i < strips; i++) {
            float f = (i + 0.5F) / strips;
            float a = (float) Math.sin(f * Math.PI) * 0.16F * alpha;
            int xa = Math.round(sx - band / 2F + strip * i);
            g.fill(xa, Math.round(y), xa + Math.max(1, Math.round(strip)), Math.round(y + h),
                    withAlpha(0xFFEAF7FF, a));
        }
        g.disableScissor();
    }

    /* ------------------------------------------------------------------ helpers */

    private static String statusText(int index) {
        String[] keys = {
                "coint_ui.splash.status1",
                "coint_ui.splash.status2",
                "coint_ui.splash.status3",
                "coint_ui.splash.status4",
                "coint_ui.splash.status5"
        };
        return L10n.tr(keys[Math.floorMod(index, keys.length)]);
    }

    private static void drawGlow(GuiGraphics g, float cx, float cy, float size, int color, float alpha) {
        if (alpha <= 0.004F) return;
        blitTinted(g, GLOW, cx - size / 2F, cy - size / 2F, size, size, 512, 512,
                (color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F,
                alpha, 1F);
    }

    private static void blit(GuiGraphics g, ResourceLocation tex, float x, float y,
                             float w, float h, int texW, int texH, float alpha, float scale) {
        blitTinted(g, tex, x, y, w, h, texW, texH, 1F, 1F, 1F, alpha, scale);
    }

    /** Draws at exactly (x,y,w,h) with the caller's pose already applied (for rotation). */
    private static void blitAt(GuiGraphics g, ResourceLocation tex, float x, float y,
                               float w, float h, int texW, int texH, float alpha) {
        if (alpha <= 0.004F) return;
        g.setColor(1F, 1F, 1F, alpha);
        g.pose().pushPose();
        g.pose().translate(x, y, 0F);
        g.pose().scale(w / texW, h / texH, 1F);
        g.blit(tex, 0, 0, 0, 0, texW, texH, texW, texH);
        g.pose().popPose();
        g.flush();
        g.setColor(1F, 1F, 1F, 1F);
    }

    private static void blitTinted(GuiGraphics g, ResourceLocation tex, float x, float y,
                                   float w, float h, int texW, int texH,
                                   float r, float green, float blue, float alpha, float scale) {
        if (alpha <= 0.004F) return;
        g.setColor(r, green, blue, alpha);
        g.pose().pushPose();
        float sw = w * scale;
        float sh = h * scale;
        g.pose().translate(x + (w - sw) / 2F, y + (h - sh) / 2F, 0F);
        g.pose().scale(sw / texW, sh / texH, 1F);
        g.blit(tex, 0, 0, 0, 0, texW, texH, texW, texH);
        g.pose().popPose();
        // Flush while the tint is still the active shader colour: batch flushing happens on the
        // *next* setColor, and the reset below would otherwise draw an untinted quad.
        g.flush();
        g.setColor(1F, 1F, 1F, 1F);
    }

    private static void drawLeft(GuiGraphics g, String text, float x, float y, float scale, int color, float alpha) {
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(x, y, 0F);
        g.pose().scale(scale, scale, 1F);
        g.drawString(font, text, 0, 0, withAlpha(color, alpha), false);
        g.pose().popPose();
    }

    private static void drawRight(GuiGraphics g, String text, float right, float y, float scale, int color, float alpha) {
        var font = Minecraft.getInstance().font;
        float w = font.width(text) * scale;
        drawLeft(g, text, right - w, y, scale, color, alpha);
    }

    private static void drawCentered(GuiGraphics g, String text, float cx, float y, float scale, int color, float alpha) {
        var font = Minecraft.getInstance().font;
        float w = font.width(text) * scale;
        drawLeft(g, text, cx - w / 2F, y, scale, color, alpha);
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.round(Mth.clamp(alpha, 0F, 1F) * (rgb >>> 24));
        if ((rgb >>> 24) == 0) a = Math.round(Mth.clamp(alpha, 0F, 1F) * 255F);
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    /** Keeps the GL state clean for the screens that render after the splash. */
    public static void cleanup() {
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
