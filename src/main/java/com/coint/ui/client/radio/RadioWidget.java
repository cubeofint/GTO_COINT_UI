package com.coint.ui.client.radio;

import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.HudToasts;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Spotify-like compact radio widget drawn over the HUD.
 *
 * <p>The card itself is baked with Java2D (rounded corners, fonts, glyphs) and cached as a
 * dynamic texture; the equalizer is drawn per frame so it reacts to the real audio level.
 * Interaction (hover, clicks, dragging) only works in the free-cursor mode, because in normal
 * gameplay Minecraft keeps the mouse grabbed for the camera.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class RadioWidget {
    private static final int BASE_W = 400;
    private static final int BASE_H = 84;
    private static final int DEFAULT_X = 1920 - BASE_W - 24;
    private static final int DEFAULT_Y = 360;
    private static final int MAX_TEXTURES = 12;

    private static final Map<String, ResourceLocation> CACHE =
            new LinkedHashMap<>(16, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> eldest) {
                    if (size() > MAX_TEXTURES) {
                        Minecraft.getInstance().getTextureManager().release(eldest.getValue());
                        return true;
                    }
                    return false;
                }
            };

    private static boolean hovered;
    private static boolean dragging;
    private static int dragX;
    private static int dragY;
    private static double dragOffX;
    private static double dragOffY;
    private static RadioPlayer.State lastState;
    private static long playFxAt;
    private static long pressFxAt;
    private static final RadioText.Transition TITLE_TRANSITION = new RadioText.Transition();
    private static final RadioText.Transition TRACK_TRANSITION = new RadioText.Transition();

    private RadioWidget() {
    }

    @SubscribeEvent
    public static void onRender(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        if (!visible() || !HudToasts.hudAvailable()) return;
        renderWidget(event.getGuiGraphics(), -1, -1, false);
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        if (!visible()) return;
        renderWidget(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), true);
    }

    private static void renderWidget(GuiGraphics g, double mx, double my, boolean interactive) {
        Minecraft mc = Minecraft.getInstance();
        float k = g.guiWidth() / 1920F;
        int w = width(g.guiWidth());
        int h = Math.max(1, Math.round(w * (BASE_H / (float) BASE_W)));

        // A saved position from a taller window can fall outside the 1920x1080 artboard;
        // reset it instead of rendering the widget off-screen.
        repairBadPosition();

        int gx = dragging ? dragX : originX(g.guiWidth(), w);
        int gy = dragging ? dragY : originY(g.guiWidth(), g.guiHeight(), h);

        hovered = interactive && mx >= gx && mx <= gx + w && my >= gy && my <= gy + h;

        if (dragging && interactive) {
            updateDrag(mx, my);
            gx = dragX;
            gy = dragY;
        }

        int drawX = gx;
        int drawY = gy;
        int drawW = w;
        int drawH = h;

        int gs = Math.max(1, (int) mc.getWindow().getGuiScale());
        ResourceLocation texture = texture(drawW, drawH, hovered,
                RadioPlayer.station(), RadioPlayer.state(), gs);
        if (texture == null) return;

        float uiAlpha = ClientPrefs.menuOpacity();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1F, 1F, 1F, uiAlpha);
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 350F);
        drawTexture(g, texture, drawX, drawY, drawW, drawH);
        float fx = drawW / (float) BASE_W;
        float fy = drawH / (float) BASE_H;
        float level = RadioPlayer.state() == RadioPlayer.State.PLAYING ? RadioPlayer.level() : 0.2F;
        float energy = Math.max(level, 0.08F);
        float pulse = (float) (0.85D + 0.15D * Math.sin(System.currentTimeMillis() / 420.0));
        int logoX = drawX + Math.round(40 * fx);
        int logoY = drawY + Math.round(42 * fy);
        // Keep the whole neon inside the widget rectangle: no bleed, no scaling.
        g.enableScissor(drawX, drawY, drawX + drawW, drawY + drawH);
        RadioNeon.draw(g, logoX, logoY,
                Math.round((36 + energy * 4) * fx), RadioPlayer.station().accent(),
                0.10F + energy * 0.50F);
        int ringR = Math.round((34 + energy * 5) * fx);
        RadioNeon.drawRing(g, logoX, logoY, ringR, RadioPlayer.station().accent(),
                (0.32F + energy * 0.58F) * pulse);
        // Two offset rings give the rim a thickness that breathes with the music.
        RadioNeon.drawRing(g, logoX, logoY, ringR + Math.max(1, Math.round((1.5F + energy * 2F) * fx)),
                RadioPlayer.station().accent(), (0.14F + energy * 0.42F) * pulse);
        RadioNeon.drawRing(g, logoX, logoY, Math.max(1, ringR - Math.max(1, Math.round(fx))),
                RadioPlayer.station().accent(), 0.10F + energy * 0.30F);
        RadioPlayer.State state = RadioPlayer.state();
        if (state != lastState) {
            if (state == RadioPlayer.State.PLAYING) playFxAt = System.currentTimeMillis();
            lastState = state;
        }
        drawPlayFx(g, drawX, drawY, fx, fy, level);
        g.disableScissor();
        // RadioNeon restores the shader colour to opaque, so re-apply the menu opacity.
        RenderSystem.setShaderColor(1F, 1F, 1F, uiAlpha);
        drawTitle(g, drawX, drawY, drawW, drawH, gs);
        drawTrack(g, drawX, drawY, drawW, drawH, gs);
        drawLogoBars(g, drawX, drawY, drawW, drawH);
        drawLevelSweep(g, drawX, drawY, drawW, drawH, uiAlpha);
        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /** Thin accent line under the track that breathes with the actual audio level. */
    private static void drawLevelSweep(GuiGraphics g, int x, int y, int w, int h, float uiAlpha) {
        if (RadioPlayer.state() != RadioPlayer.State.PLAYING) return;
        float level = RadioPlayer.level();
        float fx = w / (float) BASE_W;
        float fy = h / (float) BASE_H;
        int accent = RadioPlayer.station().accent();
        long t = System.currentTimeMillis();
        float pulse = (float) (0.6 + 0.4 * Math.sin(t / 420.0));
        int maxW = Math.round(168 * fx);
        int lineW = Math.max(6, Math.round(maxW * (0.15F + 0.85F * level) * pulse));
        int left = x + Math.round(76 * fx);
        int lineY = y + Math.round(73 * fy);
        int lineH = Math.max(1, Math.round(2 * fy));
        int a = Math.round(255F * uiAlpha * (0.18F + 0.55F * level));
        g.fill(left, lineY, left + lineW, lineY + lineH, (a << 24) | (accent & 0xFFFFFF));
    }

    /* ------------------------------------------------------------------ mouse */

    @SubscribeEvent
    public static void onScreenPress(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        if (event.getButton() != 0 || !visible()) return;
        if (handleClick(event.getMouseX(), event.getMouseY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        if (event.getButton() != 0) return;
        if (finishDrag()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenDrag(ScreenEvent.MouseDragged.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        if (!dragging) return;
        updateDrag(event.getMouseX(), event.getMouseY());
        event.setCanceled(true);
    }

    private static boolean handleClick(double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        int gw = mc.getWindow().getGuiScaledWidth();
        int gh = mc.getWindow().getGuiScaledHeight();
        int w = width(gw);
        int h = Math.max(1, Math.round(w * (BASE_H / (float) BASE_W)));
        repairBadPosition();
        int x = originX(gw, w);
        int y = originY(gw, gh, h);

        if (mx < x || mx > x + w || my < y || my > y + h) return false;

        float fx = w / (float) BASE_W;
        float fy = h / (float) BASE_H;
        double dx = (mx - x) / fx;
        double dy = (my - y) / fy;

        if (inside(dx, dy, 252, 26, 28, 32)) {
            RadioPlayer.previous();
            ClientPrefs.setRadioStation(RadioPlayer.station().id());
            return true;
        }
        if (inside(dx, dy, 288, 22, 40, 40)) {
            pressFxAt = System.currentTimeMillis();
            RadioKeys.toggleRadio();
            return true;
        }
        if (inside(dx, dy, 336, 26, 28, 32)) {
            RadioPlayer.next();
            ClientPrefs.setRadioStation(RadioPlayer.station().id());
            return true;
        }
        if (inside(dx, dy, 382, 26, 16, 32)) {
            RadioScreen.open();
            return true;
        }

        dragging = true;
        dragX = x;
        dragY = y;
        dragOffX = mx - x;
        dragOffY = my - y;
        return true;
    }

    private static void updateDrag(double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        int gw = mc.getWindow().getGuiScaledWidth();
        int gh = mc.getWindow().getGuiScaledHeight();
        int w = width(gw);
        int h = Math.max(1, Math.round(w * (BASE_H / (float) BASE_W)));
        dragX = (int) Math.round(mx - dragOffX);
        dragY = (int) Math.round(my - dragOffY);
        dragX = Math.max(0, Math.min(gw - w, dragX));
        dragY = Math.max(0, Math.min(gh - h, dragY));
    }

    private static boolean finishDrag() {
        if (!dragging) return false;
        dragging = false;
        Minecraft mc = Minecraft.getInstance();
        int gw = mc.getWindow().getGuiScaledWidth();
        int gh = mc.getWindow().getGuiScaledHeight();
        int w = width(gw);
        int h = Math.max(1, Math.round(w * (BASE_H / (float) BASE_W)));
        float k = gw / 1920F;
        int cx = Math.max(0, Math.min(gw - w, dragX));
        int cy = Math.max(0, Math.min(gh - h, dragY));
        // Save back in design coordinates and never outside the 1920x1080 artboard.
        int maxDesignX = Math.max(0, Math.round(1920 - w / k));
        int maxDesignY = Math.max(0, Math.round(1080 - h / k));
        int dx = Math.max(0, Math.min(maxDesignX, Math.round(cx / k)));
        int dy = Math.max(0, Math.min(maxDesignY, Math.round(cy / k)));
        ClientPrefs.setRadioPosition(dx, dy);
        return true;
    }

    /* --------------------------------------------------------------- equalizer */

    /** Startup ring around the logo + press ripple and a soft heartbeat on the play button. */
    private static void drawPlayFx(GuiGraphics g, int x, int y, float fx, float fy, float level) {
        long now = System.currentTimeMillis();
        int accent = RadioPlayer.station().accent();

        float t = (now - playFxAt) / 700F;
        if (t >= 0F && t < 1F) {
            int cx = x + Math.round(40 * fx);
            int cy = y + Math.round(42 * fy);
            RadioNeon.drawRing(g, cx, cy, Math.round((22 + 16 * t) * fx), accent,
                    (1F - t) * 0.45F);
            float delayed = (now - playFxAt - 130L) / 700F;
            if (delayed >= 0F && delayed < 1F) {
                RadioNeon.drawRing(g, cx, cy, Math.round((21 + 15 * delayed) * fx), accent,
                        (1F - delayed) * 0.28F);
            }
        }

        float press = (now - pressFxAt) / 420F;
        if (press >= 0F && press < 1F) {
            RadioNeon.drawRing(g, x + Math.round(308 * fx), y + Math.round(42 * fy),
                    Math.round((20 + 12 * press) * fx), accent, (1F - press) * 0.55F);
        }

        if (RadioPlayer.state() == RadioPlayer.State.PLAYING) {
            float beat = (float) (0.5D + 0.5D * Math.sin(now / 520.0));
            RadioNeon.draw(g, x + Math.round(308 * fx), y + Math.round(42 * fy),
                    Math.round((25 + 3 * beat) * fx), accent,
                    0.035F + 0.035F * beat + level * 0.03F);
        }
    }


    private static void drawTitle(GuiGraphics g, int drawX, int drawY, int drawW, int drawH,
                                  int gs) {
        RadioStation station = RadioPlayer.station();
        float fx = drawW / (float) BASE_W;
        float fy = drawH / (float) BASE_H;
        float sc = drawW * gs / (float) BASE_W;

        RadioText.Transition title = TITLE_TRANSITION;
        title.update(station.name(), 24F * sc, true);
        title.draw(g, drawX + Math.round(76 * fx), drawY + Math.round(24 * fy),
                Math.round(170 * fx), gs, true);
    }

    private static void drawTrack(GuiGraphics g, int drawX, int drawY, int drawW, int drawH,
                                  int gs) {
        String track = RadioPlayer.nowPlaying();
        float fx = drawW / (float) BASE_W;
        float fy = drawH / (float) BASE_H;
        float sc = drawW * gs / (float) BASE_W;
        TRACK_TRANSITION.update(track, 17.5F * sc, false);
        TRACK_TRANSITION.draw(g, drawX + Math.round(76 * fx), drawY + Math.round(55 * fy),
                Math.round(168 * fx), gs, true);
    }

    private static void drawLogoBars(GuiGraphics g, int x, int y, int w, int h) {
        float fx = w / (float) BASE_W;
        float fy = h / (float) BASE_H;
        int bars = 5;
        int barW = Math.max(1, Math.round(3.4F * fx));
        int gap = Math.max(1, Math.round(2.2F * fx));
        int total = bars * barW + (bars - 1) * gap;
        int startX = x + Math.round(40F * fx) - total / 2;
        int baseY = y + Math.round(52F * fy);
        int maxH = Math.max(4, Math.round(20F * fy));
        float level = RadioPlayer.state() == RadioPlayer.State.PLAYING ? RadioPlayer.level() : 0.12F;
        long t = System.currentTimeMillis();
        int accent = RadioPlayer.station().accent();

        for (int i = 0; i < bars; i++) {
            double phase = t / 150.0 + i * 0.9;
            float shape = (float) (0.35 + 0.65 * Math.abs(Math.sin(phase)));
            int bh = Math.max(2, Math.round(maxH * (0.2F + 0.8F * level) * shape));
            int bx = startX + i * (barW + gap);
            g.fill(bx, baseY - bh, bx + barW, baseY, 0xFF000000 | (accent & 0xFFFFFF));
        }
    }

    private static void drawEqualizer(GuiGraphics g, int x, int y, int w, int h) {
        float fx = w / (float) BASE_W;
        float fy = h / (float) BASE_H;
        int bars = 9;
        int barW = Math.max(1, Math.round(4F * fx));
        int gap = Math.max(1, Math.round(2F * fx));
        int startX = x + Math.round(204F * fx);
        int baseY = y + Math.round(60F * fy);
        int maxH = Math.max(6, Math.round(30F * fy));
        float level = RadioPlayer.state() == RadioPlayer.State.PLAYING ? RadioPlayer.level() : 0.15F;
        long t = System.currentTimeMillis();
        int accent = RadioPlayer.station().accent();

        for (int i = 0; i < bars; i++) {
            double phase = t / 190.0 + i * 0.9;
            float shape = (float) (0.45 + 0.55 * Math.abs(Math.sin(phase)));
            int bh = Math.max(2, Math.round(maxH * (0.18F + 0.82F * level) * shape));
            int bx = startX + i * (barW + gap);
            int alpha = i % 2 == 0 ? 0xFF : 0xCC;
            g.fill(bx, baseY - bh, bx + barW, baseY, (alpha << 24) | (accent & 0xFFFFFF));
        }
    }

    /* ----------------------------------------------------------------- texture */

    private static ResourceLocation texture(int w, int h, boolean hover, RadioStation station,
                                            RadioPlayer.State state, int gs) {
        int pw = Math.max(1, w * gs);
        int ph = Math.max(1, h * gs);
        String key = RadioFonts.signature() + "|" + pw + "x" + ph + "|" + hover + "|"
                + station.id() + "|" + state;
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;

        try {
            float sc = pw / (float) BASE_W;
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            Color accent = new Color(station.accent());
            float radius = Math.max(3F, 20F * sc);
            float border = Math.max(1F, 1.2F * sc);

            g.setPaint(new GradientPaint(0, 0, new Color(0x101E36), 0, ph,
                    new Color(0x070D18)));
            g.fillRoundRect(0, 0, pw, ph, Math.round(radius * 2), Math.round(radius * 2));

            g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(),
                    hover ? 170 : 110));
            g.setStroke(new BasicStroke(border));
            g.drawRoundRect(Math.round(border / 2F), Math.round(border / 2F),
                    Math.round(pw - border), Math.round(ph - border),
                    Math.round(radius * 2), Math.round(radius * 2));

            // logo ring
            float cx = 40F * sc;
            float cy = 42F * sc;
            float r = 26F * sc;
            g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 36));
            g.fillOval(Math.round(cx - r * 1.16F), Math.round(cy - r * 1.16F),
                    Math.round(r * 2.32F), Math.round(r * 2.32F));
            g.setColor(new Color(0x0A1526));
            g.fillOval(Math.round(cx - r), Math.round(cy - r), Math.round(r * 2), Math.round(r * 2));
            g.setColor(accent);
            g.setStroke(new BasicStroke(1.3F * sc));
            g.drawOval(Math.round(cx - r), Math.round(cy - r), Math.round(r * 2), Math.round(r * 2));

            // status
            Color status = switch (state) {
                case PLAYING -> new Color(0x39D98A);
                case CONNECTING -> new Color(0xFFC857);
                case ERROR -> new Color(0xFF5C5C);
                default -> new Color(0x9FB3C8);
            };
            String statusText = switch (state) {
                case PLAYING -> "ONLINE";
                case CONNECTING -> "CONNECTING";
                case ERROR -> "OFFLINE";
                default -> "PAUSED";
            };
            g.setColor(status);
            g.fillOval(Math.round(76F * sc), Math.round(12F * sc),
                    Math.round(9F * sc), Math.round(9F * sc));
            g.setFont(RadioFonts.bold(14.5F * sc));
            g.drawString(statusText, 90F * sc, 24F * sc);

            // title + station (drawn dynamically as a marquee)

            // buttons
            button(g, sc, 252, 26, 28, 32, false, false, 0);
            button(g, sc, 288, 22, 40, 40, true, state == RadioPlayer.State.PLAYING, 1);
            button(g, sc, 336, 26, 28, 32, false, false, 2);
            chevron(g, sc, 382, 26, 16, 32);

            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "radio/" + Integer.toHexString(key.hashCode()) + "_" + pw + "x" + ph);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            return location;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[RADIO] widget texture failed: {}", t.toString());
            return null;
        }
    }

    private static void button(Graphics2D g, float sc, int x, int y, int w, int h,
                               boolean filled, boolean pause, int kind) {
        Color accent = new Color(0x2F80ED);
        g.setColor(filled ? accent : new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(w * sc),
                Math.round(h * sc), Math.round(10 * sc), Math.round(10 * sc));
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(),
                filled ? 255 : 120));
        g.setStroke(new BasicStroke(Math.max(1F, 1.2F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(w * sc),
                Math.round(h * sc), Math.round(10 * sc), Math.round(10 * sc));

        int cx = Math.round((x + w / 2F) * sc);
        int cy = Math.round((y + h / 2F) * sc);
        int s = Math.round(6 * sc);
        g.setColor(Color.WHITE);

        if (kind == 1) {
            if (pause) {
                int bw = Math.max(2, Math.round(2.4F * sc));
                g.fillRect(cx - s + 1, cy - s, bw, s * 2);
                g.fillRect(cx + s - bw - 1, cy - s, bw, s * 2);
            } else {
                g.fillPolygon(new int[]{cx - s + 1, cx - s + 1, cx + s},
                        new int[]{cy - s, cy + s, cy}, 3);
            }
            return;
        }

        int arrow = Math.round(5 * sc);
        int bar = Math.max(2, Math.round(2.4F * sc));
        if (kind == 0) {
            g.fillRect(cx - arrow - bar, cy - arrow, bar, arrow * 2);
            g.fillPolygon(new int[]{cx + arrow, cx + arrow, cx - arrow},
                    new int[]{cy - arrow, cy + arrow, cy}, 3);
        } else {
            g.fillRect(cx + arrow, cy - arrow, bar, arrow * 2);
            g.fillPolygon(new int[]{cx - arrow, cx - arrow, cx + arrow},
                    new int[]{cy - arrow, cy + arrow, cy}, 3);
        }
    }

    private static void chevron(Graphics2D g, float sc, int x, int y, int w, int h) {
        int cx = Math.round((x + w / 2F) * sc);
        int cy = Math.round((y + h / 2F) * sc);
        g.setColor(new Color(0xCFE3FF));
        g.setStroke(new BasicStroke(Math.max(1.5F, 2F * sc)));
        g.drawLine(cx - Math.round(5 * sc), cy + Math.round(2 * sc),
                cx, cy - Math.round(4 * sc));
        g.drawLine(cx + Math.round(5 * sc), cy + Math.round(2 * sc),
                cx, cy - Math.round(4 * sc));
    }

    private static void tinyButton(Graphics2D g, float sc, int x, int y, int w, int h,
                                   boolean plus) {
        g.setColor(new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(w * sc),
                Math.round(h * sc), Math.round(6 * sc), Math.round(6 * sc));
        g.setColor(new Color(0x2F6BD8));
        g.setStroke(new BasicStroke(Math.max(1F, 1.1F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(w * sc),
                Math.round(h * sc), Math.round(6 * sc), Math.round(6 * sc));

        int cx = Math.round((x + w / 2F) * sc);
        int cy = Math.round((y + h / 2F) * sc);
        int s = Math.round(4 * sc);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(Math.max(1.5F, 1.8F * sc)));
        g.drawLine(cx - s, cy, cx + s, cy);
        if (plus) {
            g.drawLine(cx, cy - s, cx, cy + s);
        }
    }

    /* ------------------------------------------------------------------ helpers */

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
    }

    /** Shown while a radio session exists; the panel toggle can hide it explicitly. */
    static boolean visible() {
        return ClientPrefs.radioOn() && !ClientPrefs.radioWidgetHidden();
    }

    private static int width(int guiWidth) {
        int design = ClientPrefs.radioWidth();
        if (design <= 0) design = 300;
        float k = guiWidth / 1920F;
        float scale = k * ClientPrefs.uiScale();
        // Proportional to the design canvas: absolute pixel floors (the old 160 px min /
        // 900 px max) swallowed several stepper steps on small windows or large UI scales,
        // so shrinking looked stuck and the size only appeared to grow.
        return Math.max(1, Math.round(design * scale));
    }

    private static void resize(int delta) {
        int current = ClientPrefs.radioWidth();
        if (current <= 0) current = BASE_W;
        ClientPrefs.setRadioWidth(Math.max(240, Math.min(640, current + delta)));
        com.coint.ui.client.UiSounds.click();
    }

    /** Resets a position saved outside the design artboard (e.g. after an aspect-ratio change). */
    private static void repairBadPosition() {
        int x = ClientPrefs.radioX();
        int y = ClientPrefs.radioY();
        if (x > 1920 || y > 1080) {
            ClientPrefs.setRadioPosition(-1, -1);
        }
    }

    private static int originX(int gw, int w) {
        int x = ClientPrefs.radioX() < 0
                ? gw - w - Math.round(24 * (gw / 1920F))
                : Math.round(prefX() * (gw / 1920F));
        return Math.max(0, Math.min(gw - w, x));
    }

    private static int originY(int gw, int gh, int h) {
        int y = ClientPrefs.radioY() < 0
                ? Math.round(DEFAULT_Y * (gw / 1920F))
                : Math.round(prefY() * (gw / 1920F));
        return Math.max(0, Math.min(gh - h, y));
    }

    private static int prefX() {
        int x = ClientPrefs.radioX();
        return x < 0 ? DEFAULT_X : x;
    }

    private static int prefY() {
        int y = ClientPrefs.radioY();
        return y < 0 ? DEFAULT_Y : y;
    }

    private static String trim(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    private static void drawTexture(GuiGraphics g, ResourceLocation texture,
                                    int x, int y, int w, int h) {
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
