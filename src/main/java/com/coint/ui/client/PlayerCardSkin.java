package com.coint.ui.client;

import com.coint.ui.client.radio.RadioFonts;
import com.coint.ui.leaderboard.LeaderboardService;
import com.coint.ui.playerinfo.PlayerCardData;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Compact player card: soft depth, blue-tinted glass, six flat actions, no dropdown. */
final class PlayerCardSkin {
    static final int BASE_W = 156;
    static final int BASE_H = 177;
    static final int PAD = 6;

    static final int[][] BUTTONS = {
            {12, 105, 63, 20},
            {81, 105, 63, 20},
            {12, 129, 63, 20},
            {81, 129, 63, 20},
            {12, 153, 63, 20},
            {81, 153, 63, 20},
    };

    static final int AVATAR_X = 12;
    static final int AVATAR_Y = 10;
    static final int AVATAR_PLATE = 30;
    static final int AVATAR_SIZE = 28;

    static final int W = BASE_W;
    static final int H = BASE_H;

    /** Tag line font size (privilege + PREMIUM suffix). */
    static final float TAG_FONT = 8.5f;

    private static final int MIN_K = 3;
    private static final int MAX_K = 6;

    private static final Color TEXT = new Color(0xEF, 0xF4, 0xFC);
    private static final Color MUTED = new Color(0x7C, 0x8A, 0xA1);
    private static final Color GREEN = new Color(0x35, 0xD0, 0x7F);
    private static final Color GOLD = new Color(0xE8, 0xC3, 0x6A);
    private static final Color RED = new Color(0xF0, 0x7A, 0x7A);

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();

    private PlayerCardSkin() {}

    static int factor() {
        int scale = (int) Math.ceil(Minecraft.getInstance().getWindow().getGuiScale());
        return Math.max(MIN_K, Math.min(MAX_K, scale + 1));
    }

    /** Physical pixels per tag unit: exactly the GUI scale, so thin text stays crisp. */
    static int tagFactor() {
        return Math.max(3, (int) Math.ceil(Minecraft.getInstance().getWindow().getGuiScale()));
    }

    static synchronized ResourceLocation get(PlayerCardData card, int k, int hovered) {
        String key = "c|" + signature(card) + "|" + k + "|" + hovered + "|"
                + RadioFonts.signature() + "|" + ClientPrefs.menuOpacityPct();
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            ResourceLocation location = register(render(card, k, hovered), k,
                    "card/" + Integer.toHexString(key.hashCode()));
            if (location == null) return null;
            CACHE.put(key, location);
            trim(key);
            return location;
        } catch (Throwable throwable) {
            com.coint.ui.CointUiMod.LOGGER.warn("[Card] skin bake failed: {}", throwable.toString());
            return null;
        }
    }

    private static ResourceLocation register(BufferedImage image, int k, String path) throws Exception {
        byte[] png = png(image);
        NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(png));
        DynamicTexture texture = new DynamicTexture(nativeImage);
        texture.setFilter(true, false);
        ResourceLocation location = new ResourceLocation("coint_ui", path);
        Minecraft.getInstance().getTextureManager().register(location, texture);
        return location;
    }

    private static void trim(String keepKey) {
        if (CACHE.size() <= 8) return;
        var it = CACHE.entrySet().iterator();
        while (it.hasNext() && CACHE.size() > 8) {
            var entry = it.next();
            if (entry.getKey().equals(keepKey)) continue;
            it.remove();
            Minecraft.getInstance().getTextureManager().release(entry.getValue());
        }
    }

    private static String signature(PlayerCardData c) {
        return c.uuid + "|" + c.name + "|" + c.online + "|" + c.premium + "|" + c.level
                + "|" + c.gluons + "|" + c.repUp + "|" + c.repDown
                + "|" + c.scoreCombined / 60L + "|" + c.scoreOnline / 60L
                + "|" + c.privilege + "|" + c.privilegeColor;
    }

    private static BufferedImage render(PlayerCardData card, int k, int hovered) {
        BufferedImage image = new BufferedImage((BASE_W + PAD * 2) * k, (BASE_H + PAD * 2) * k,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        hints(g);
        g.scale(k, k);
        g.translate(PAD, PAD);

        float W = BASE_W;
        float H = BASE_H;
        float opacity = Math.max(0.4f, Math.min(0.85f, ClientPrefs.menuOpacity()));
        panel(g, 0, 0, W, H, Math.round(244 * opacity), opacity);

        // avatar: squircle plate, face is drawn by the overlay
        g.setColor(new Color(0x1A, 0x24, 0x3A, Math.round(235 * opacity)));
        g.fill(new RoundRectangle2D.Float(AVATAR_X, AVATAR_Y, AVATAR_PLATE, AVATAR_PLATE, 10, 10));
        g.setColor(new Color(0, 0, 0, Math.round(45 * opacity)));
        g.fill(new RoundRectangle2D.Float(AVATAR_X + 2, AVATAR_Y + AVATAR_PLATE - 7f,
                AVATAR_PLATE - 4, 6f, 8, 8));

        g.setFont(RadioFonts.bold(13.6f));
        g.setColor(TEXT);
        g.drawString(card.name, 50f, 27f);

        if (!animated(card.privilege)) {
            drawTagLine(g, card);
        }

        hairline(g, 12, 46, W - 24, opacity);

        row(g, W, "БАЛАНС", compact(card.gluons) + " G", TEXT, 58);
        row(g, W, "РЕПУТАЦИЯ", "+" + card.repUp + " / −" + card.repDown,
                card.repDown > card.repUp ? RED : GREEN, 71);
        row(g, W, "УРОВЕНЬ", card.level <= 0 ? "—"
                : card.level + (card.premium ? " · P" : ""),
                card.premium ? GOLD : TEXT, 84);
        row(g, W, "В ИГРЕ", hours(card.scoreOnline), TEXT, 97);

        action(g, 12, 105, 63, "Написать", true, hovered == 0, opacity);
        action(g, 81, 105, 63, "Трейд", false, hovered == 1, opacity);
        action(g, 12, 129, 63, "Перевод", false, hovered == 2, opacity);
        action(g, 81, 129, 63, "К игроку", false, hovered == 3, opacity);
        action(g, 12, 153, 63, "К себе", false, hovered == 4, opacity);
        action(g, 81, 153, 63, "Закрыть", false, hovered == 5, opacity);

        g.dispose();
        return image;
    }

    /** Top tiers get an animated shader-tinted tag instead of the static baked one. */
    static boolean animated(String privilege) {
        return "Singularity".equalsIgnoreCase(privilege) || "Fusion".equalsIgnoreCase(privilege);
    }

    /** Privilege label plus the gold PREMIUM suffix when the battle pass is also active. */
    private static void drawTagLine(Graphics2D g, PlayerCardData card) {
        g.setFont(RadioFonts.bold(TAG_FONT));
        String label = card.privilege == null ? "Игрок" : card.privilege;
        float x = 50f;
        g.setColor(new java.awt.Color(card.privilegeColor, true));
        x += drawSpaced(g, label, x, 37.5f) + 6f;
        if (card.premium && !"Premium".equalsIgnoreCase(label)) {
            g.setColor(GOLD);
            drawSpaced(g, "· Premium", x, 37.5f);
        }
    }

    /** Width of the privilege label at the tag font size, used to place the PREMIUM suffix. */
    static int tagWidth(String privilege) {
        String label = privilege == null ? "Игрок" : privilege;
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = probe.createGraphics();
        hints(g);
        g.setFont(RadioFonts.bold(TAG_FONT));
        int width = Math.round(spacedWidth(g.getFontMetrics(), label));
        g.dispose();
        return width;
    }

    /** Gold "· PREMIUM" suffix, drawn by the overlay next to the animated tag. */
    static synchronized ResourceLocation premiumTag(int k) {
        String key = "p|" + k + "|" + RadioFonts.signature();
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            int w = 90;
            int h = 16;
            BufferedImage image = new BufferedImage(w * k, h * k, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            hints(g);
            g.scale(k, k);
            g.setFont(RadioFonts.bold(TAG_FONT));
            g.setColor(GOLD);
            drawSpaced(g, "· Premium", 0f, 10.5f);
            g.dispose();
            ResourceLocation location = register(image, k,
                    "card/premium_" + Integer.toHexString(key.hashCode()));
            if (location != null) CACHE.put(key, location);
            return location;
        } catch (Throwable throwable) {
            return null;
        }
    }

    /** White tag text, tinted at draw time so the colour can flow. */
    static synchronized ResourceLocation tag(String privilege, int k) {
        String key = "t|" + privilege + "|" + k + "|" + RadioFonts.signature();
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;
        try {
            int w = 170;
            int h = 16;
            BufferedImage image = new BufferedImage(w * k, h * k, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            hints(g);
            g.scale(k, k);
            g.setFont(RadioFonts.bold(TAG_FONT));
            g.setColor(Color.WHITE);
            drawSpaced(g, privilege == null ? "Игрок" : privilege, 0f, 10.5f);
            g.dispose();
            ResourceLocation location = register(image, k,
                    "card/tag_" + Integer.toHexString(key.hashCode()));
            if (location != null) CACHE.put(key, location);
            return location;
        } catch (Throwable throwable) {
            return null;
        }
    }

    /** Letter-spacing used by the tag line. */
    private static final float TAG_TRACKING = 0f;

    private static float drawSpaced(Graphics2D g, String text, float x, float y) {
        FontMetrics fm = g.getFontMetrics();
        if (TAG_TRACKING <= 0f) {
            g.drawString(text, x, y);
            return fm.stringWidth(text);
        }
        float cursor = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            g.drawString(ch, cursor, y);
            cursor += fm.stringWidth(ch) + TAG_TRACKING;
        }
        return Math.max(0f, cursor - x - TAG_TRACKING);
    }

    private static float spacedWidth(FontMetrics fm, String text) {
        if (text == null || text.isEmpty()) return 0f;
        if (TAG_TRACKING <= 0f) return fm.stringWidth(text);
        float width = 0f;
        for (int i = 0; i < text.length(); i++) {
            width += fm.stringWidth(String.valueOf(text.charAt(i))) + TAG_TRACKING;
        }
        return width - TAG_TRACKING;
    }

    private static void panel(Graphics2D g, float x, float y, float w, float h,
                              int alpha, float opacity) {
        for (int i = 4; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, Math.round(7 * opacity)));
            g.fill(new RoundRectangle2D.Float(x - i * 1.1f, y - i * 1.1f + 1.8f,
                    w + i * 2.2f, h + i * 2.2f, 15 + i * 2.2f, 15 + i * 2.2f));
        }
        // blue-tinted glass instead of neutral black
        g.setPaint(new GradientPaint(0, y, new Color(0x10, 0x1D, 0x36, alpha), 0, y + h,
                new Color(0x06, 0x0C, 0x18, alpha)));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 15, 15));
        g.setColor(new Color(255, 255, 255, Math.round(18 * opacity)));
        g.fill(new RoundRectangle2D.Float(x + 10, y + 1f, w - 20, 0.7f, 1, 1));
        g.setColor(new Color(0, 0, 0, Math.round(28 * opacity)));
        g.fill(new RoundRectangle2D.Float(x + 10, y + h - 1.7f, w - 20, 0.7f, 1, 1));
    }

    private static void hairline(Graphics2D g, float x, float y, float w, float opacity) {
        g.setColor(new Color(255, 255, 255, Math.round(16 * opacity)));
        g.fill(new RoundRectangle2D.Float(x, y, w, 0.7f, 1, 1));
    }

    private static void row(Graphics2D g, float W, String label, String value,
                            Color color, float y) {
        g.setFont(RadioFonts.regular(8.2f));
        g.setColor(MUTED);
        g.drawString(label, 12f, y);
        g.setFont(RadioFonts.bold(8.8f));
        g.setColor(color);
        String shown = value;
        float max = W - 24 - 56;
        while (g.getFontMetrics().stringWidth(shown) > max && shown.length() > 1) {
            shown = shown.substring(0, shown.length() - 1);
        }
        if (!shown.equals(value)) shown = shown + "…";
        g.drawString(shown, W - 12 - g.getFontMetrics().stringWidth(shown), y);
    }

    private static void action(Graphics2D g, float x, float y, float w, String label,
                               boolean primary, boolean hover, float opacity) {
        if (primary) {
            int a = Math.round(255 * Math.max(0.6f, opacity));
            g.setPaint(new GradientPaint(x, y, new Color(0x72, 0x9D, 0xFF, a),
                    x, y + 20, new Color(0x46, 0x74, 0xE8, a)));
            g.fill(new RoundRectangle2D.Float(x, y, w, 20, 10, 10));
            if (hover) {
                g.setColor(new Color(255, 255, 255, 26));
                g.fill(new RoundRectangle2D.Float(x, y, w, 20, 10, 10));
            }
        } else {
            g.setColor(new Color(255, 255, 255, hover ? 24 : 14));
            g.fill(new RoundRectangle2D.Float(x, y, w, 20, 10, 10));
        }
        g.setFont(RadioFonts.bold(8.4f));
        g.setColor(primary ? Color.WHITE : TEXT);
        FontMetrics fm = g.getFontMetrics();
        String shown = label;
        while (fm.stringWidth(shown) > w - 8 && shown.length() > 1) {
            shown = shown.substring(0, shown.length() - 1);
        }
        g.drawString(shown, x + (w - fm.stringWidth(shown)) / 2f, y + 13.4f);
    }

    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private static String compact(long value) {
        return value <= 0L ? "0" : LeaderboardService.group(value);
    }

    private static String hours(long seconds) {
        if (seconds <= 0L) return "—";
        long h = seconds / 3600L;
        long m = (seconds % 3600L) / 60L;
        return h > 0 ? h + " ч " + m + " м" : m + " м";
    }

    private static byte[] png(BufferedImage image) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
