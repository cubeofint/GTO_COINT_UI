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
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Admin notifications ("/cointui notification ..."), shown in the left-middle zone.
 *
 * <p>The whole card is rendered with Java2D at the physical size and blitted 1:1, same recipe as
 * the other toasts. Notifications have their own queue so they never delay level-up / quest
 * toasts that live in the top centre.</p>
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class NotificationToast {
    public static final long DURATION = 6000L;

    private static final int MAX_LINES = 5;
    private static final float PANEL_W = 520F;

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static final Deque<Item> QUEUE = new ArrayDeque<>();

    private record Item(String text, int sound) {}

    private static Font alumni;
    private static Font alumniBold;

    private static String text = null;
    private static long shownAt = -1L;
    private static BufferedImage cooked;

    private NotificationToast() {}

    /** Queues a notification; consecutive ones are shown one after another. */
    public static void show(String message) {
        show(message, 0);
    }

    /** @param sound 0 = notice chime, 1 = achievement chime, 2 = silent */
    public static void show(String message, int sound) {
        if (message == null) return;
        String trimmed = message.trim();
        if (trimmed.isEmpty()) return;
        QUEUE.addLast(new Item(trimmed, sound));
    }

    @SubscribeEvent
    public static void onRender(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!HudToasts.hudAvailable()) return;

        long now = System.currentTimeMillis();
        if (shownAt > 0L && now - shownAt > DURATION) {
            shownAt = -1L;
            text = null;
        }
        if (shownAt < 0L) {
            Item next = QUEUE.pollFirst();
            if (next == null) return;
            text = next.text();
            shownAt = now;
            if (next.sound() == 1) UiSounds.achievement();
            else if (next.sound() == 0) UiSounds.notice();
        }

        long elapsed = now - shownAt;
        float alpha = 1F;
        if (elapsed < 220L) alpha = elapsed / 220F;
        else if (elapsed > DURATION - 500L) alpha = (DURATION - elapsed) / 500F;
        alpha = Math.max(0F, Math.min(1F, alpha));

        GuiGraphics g = event.getGuiGraphics();
        float k = g.guiWidth() / 1920F;
        int gs = Math.max(1, (int) mc.getWindow().getGuiScale());

        int pw = Math.round(PANEL_W * k * gs);
        ResourceLocation texture = texture(text, pw, gs);
        if (texture == null) return;

        BufferedImage layout = cooked;
        if (layout == null) return;
        int w = Math.round(PANEL_W * k);
        // The texture is rendered at designHeight * k * gs pixels; convert back to GUI units.
        int h = Math.max(1, Math.round(layout.getHeight() / (float) gs));

        int x = Math.round(22F * k);
        // slide in from the left
        float slide = (1F - Math.min(1F, elapsed / 260F)) * 18F;
        int y = (g.guiHeight() - h) / 2;   // vertically centred on screen

        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        g.pose().pushPose();
        g.pose().translate(-slide * k, 0F, 400F);
        drawTexture(g, texture, x, y, w, h);
        g.pose().popPose();
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /* -------------------------------------------------------------- texture */

    private static ResourceLocation texture(String message, int pw, int gs) {
        String key = pw + "|" + message;
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) {
            cooked = LAYOUT.get(key);
            return cached;
        }
        try {
            float sc = pw / PANEL_W;
            List<List<Run>> lines = layout(message, 24F * sc, (PANEL_W - 44F) * sc);
            if (lines.size() > MAX_LINES) lines = lines.subList(0, MAX_LINES);

            int ph = Math.round((60F + lines.size() * 32F) * sc);
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int radius = Math.max(3, Math.round(14F * sc));
            g.setColor(new Color(0xFFB347));
            g.fillRoundRect(0, 0, pw, ph, radius * 2, radius * 2);
            g.setPaint(new GradientPaint(0, 0, new Color(0x0E1B33), 0, ph, new Color(0x060D18)));
            g.fillRoundRect(Math.max(1, Math.round(1.5F * sc)), Math.max(1, Math.round(1.5F * sc)),
                    pw - Math.max(2, Math.round(3F * sc)), ph - Math.max(2, Math.round(3F * sc)),
                    radius * 2, radius * 2);

            // left accent bar
            g.setColor(new Color(0xFFB347));
            g.fillRoundRect(Math.max(2, Math.round(2F * sc)), Math.round(16F * sc),
                    Math.max(3, Math.round(4F * sc)), ph - Math.round(32F * sc),
                    Math.round(2F * sc), Math.round(2F * sc));

            g.setFont(bold().deriveFont(18F * sc));
            g.setColor(new Color(0xFFB347));
            drawTracked(g, L10n.tr("coint_ui.notify.title"), 24F * sc, 26F * sc, 2.0F * sc);

            g.setColor(new Color(0xEAF0FF));
            float y = 44F * sc;
            for (List<Run> line : lines) {
                float x = 24F * sc;
                for (Run run : line) {
                    Font font = (run.bold() ? bold() : medium()).deriveFont(24F * sc);
                    g.setFont(font);
                    g.setColor(new Color(run.color()));
                    g.drawString(run.text(), x, y + g.getFontMetrics().getAscent());
                    x += g.getFontMetrics().stringWidth(run.text());
                }
                y += 32F * sc;
            }
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "notify/" + Integer.toHexString(key.hashCode()) + "_" + pw);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            LAYOUT.put(key, image);
            cooked = image;
            return location;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[HUD] notification texture failed: {}", t.toString());
            return null;
        }
    }

    private static final Map<String, BufferedImage> LAYOUT = new HashMap<>();

    /** A piece of text with its own weight and colour. */
    private record Run(String text, boolean bold, int color) {
    }

    private static final int DEFAULT_TEXT = 0xFFEAF0FF;
    private static final int[] LEGACY_COLORS = {
            0xFF000000, 0xFF0000AA, 0xFF00AA00, 0xFF00AAAA,
            0xFFAA0000, 0xFFAA00AA, 0xFFFFAA00, 0xFFAAAAAA,
            0xFF555555, 0xFF5555FF, 0xFF55FF55, 0xFF55FFFF,
            0xFFFF5555, 0xFFFF55FF, 0xFFFFFF55, 0xFFFFFFFF
    };

    /**
     * Splits a message into wrapped lines of styled runs.
     *
     * <p>Supports explicit {@code \n} line breaks and legacy {@code §}/{@code &} colour codes
     * plus bold/reset, so admin notifications may use either marker.</p>
     */
    private static List<List<Run>> layout(String message, float size, float maxWidth) {
        java.awt.image.BufferedImage probe = new java.awt.image.BufferedImage(1, 1,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = probe.createGraphics();
        List<List<Run>> lines = new ArrayList<>();
        List<Run> line = new ArrayList<>();
        float width = 0F;

        for (String paragraph : message.split("\n", -1)) {
            for (Run run : parseRuns(paragraph)) {
                Font font = (run.bold() ? bold() : medium()).deriveFont(size);
                for (String word : run.text().split("\\s+")) {
                    if (word.isEmpty()) {
                        continue;
                    }
                    float wordWidth = widthOf(g, font, word);
                    float spaceWidth = line.isEmpty() ? 0F : widthOf(g, font, " ");
                    if (!line.isEmpty() && width + spaceWidth + wordWidth > maxWidth) {
                        lines.add(line);
                        line = new ArrayList<>();
                        width = 0F;
                        spaceWidth = 0F;
                    }
                    if (spaceWidth > 0F) {
                        line.add(new Run(" ", run.bold(), run.color()));
                        width += spaceWidth;
                    }
                    line.add(new Run(word, run.bold(), run.color()));
                    width += wordWidth;
                }
            }
            lines.add(line);
            line = new ArrayList<>();
            width = 0F;
        }
        g.dispose();
        if (lines.isEmpty()) {
            lines.add(new ArrayList<>());
        }
        return lines;
    }

    private static float widthOf(Graphics2D g, Font font, String text) {
        g.setFont(font);
        return g.getFontMetrics().stringWidth(text);
    }

    private static List<Run> parseRuns(String paragraph) {
        List<Run> runs = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        boolean bold = false;
        int color = DEFAULT_TEXT;
        for (int i = 0; i < paragraph.length(); i++) {
            char c = paragraph.charAt(i);
            if ((c == '§' || c == '&') && i + 1 < paragraph.length()) {
                char code = Character.toLowerCase(paragraph.charAt(i + 1));
                i++;
                if (code == 'l') {
                    if (buffer.length() > 0) {
                        runs.add(new Run(buffer.toString(), bold, color));
                        buffer.setLength(0);
                    }
                    bold = true;
                    continue;
                }
                if (code == 'r') {
                    if (buffer.length() > 0) {
                        runs.add(new Run(buffer.toString(), bold, color));
                        buffer.setLength(0);
                    }
                    bold = false;
                    color = DEFAULT_TEXT;
                    continue;
                }
                int index = "0123456789abcdef".indexOf(code);
                if (index >= 0) {
                    if (buffer.length() > 0) {
                        runs.add(new Run(buffer.toString(), bold, color));
                        buffer.setLength(0);
                    }
                    color = LEGACY_COLORS[index];
                    continue;
                }
                // k/m/n/o style codes are dropped together with their marker
                continue;
            }
            buffer.append(c);
        }
        if (buffer.length() > 0) {
            runs.add(new Run(buffer.toString(), bold, color));
        }
        return runs;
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
        if (alumni == null) alumni = load("/assets/coint_ui/fonts/AlumniSans-Medium.ttf", 14F);
        return alumni;
    }

    private static Font bold() {
        if (alumniBold == null) alumniBold = load("/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf", 18F);
        return alumniBold;
    }

    private static Font load(String path, float size) {
        try (InputStream in = NotificationToast.class.getResourceAsStream(path)) {
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(size);
        } catch (Throwable ignored) {
            // fall back to a system font
        }
        return new Font("SansSerif", Font.PLAIN, Math.round(size));
    }
}
