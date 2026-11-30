package com.coint.ui.client.radio;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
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
 * Full-screen COINT Radio panel (the expandable "big" version of the HUD widget).
 *
 * <p>Drawn with the same Java2D method as the widget: the static card is baked into a dynamic
 * texture, while the equalizer and hover highlights are painted per frame. All hit testing is
 * done in design coordinates (920x560) so the panel scales with the window.</p>
 */
public final class RadioScreen extends Screen {
    private static final int PW = 920;
    private static final int PH = 560;
    private static final int ROWS = 6;
    private static final int ROW_START = 236;
    private static final int ROW_STEP = 46;

    private static Font MEDIUM;
    private static Font BOLD;
    private static String FONT_SIG;

    private static final Map<String, ResourceLocation> CACHE =
            new LinkedHashMap<>(8, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> eldest) {
                    if (size() > 6) {
                        Minecraft.getInstance().getTextureManager().release(eldest.getValue());
                        return true;
                    }
                    return false;
                }
            };

    private static final RadioText.Transition TRACK_TRANSITION = new RadioText.Transition();

    private int panelX;
    private int panelY;
    private float scale;
    private int scroll;
    private int hoverRow = -1;
    private boolean draggingVolume;
    private boolean draggingScroll;
    private boolean favoritesOnly;

    public RadioScreen() {
        super(Component.literal("COINT Radio"));
        int index = RadioStations.indexOf(RadioPlayer.station());
        scroll = Math.max(0, Math.min(Math.max(0, RadioStations.all().size() - ROWS), index - 2));
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof RadioScreen)) {
            mc.setScreen(new RadioScreen());
        }
    }

    private java.util.List<RadioStation> stations() {
        if (!favoritesOnly) return RadioStations.all();
        java.util.List<RadioStation> out = new java.util.ArrayList<>();
        for (RadioStation station : RadioStations.all()) {
            if (ClientPrefs.isRadioFavorite(station.id())) out.add(station);
        }
        return out;
    }

    private static boolean custom(RadioStation station) {
        return station.id() != null && station.id().startsWith("custom_");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        RadioPlayer.setSpectrumActive(true);
    }

    @Override
    public void removed() {
        RadioPlayer.setSpectrumActive(false);
        super.removed();
    }

    /* ------------------------------------------------------------------ render */

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x99040A14);

        scale = Math.min(width * 0.58F / PW, height * 0.64F / PH);
        int w = Math.round(PW * scale);
        int h = Math.round(PH * scale);
        panelX = (width - w) / 2;
        panelY = (height - h) / 2;

        double dx = (mouseX - panelX) / scale;
        double dy = (mouseY - panelY) / scale;
        hoverRow = rowAt(dx, dy);

        RadioStation station = RadioPlayer.station();
        int gs = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        float uiAlpha = ClientPrefs.menuOpacity();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        ResourceLocation texture = texture(w, h, station, RadioPlayer.state(), hoverRow, scroll, gs);
        if (texture != null) {
            RenderSystem.setShaderColor(1F, 1F, 1F, uiAlpha);
            drawTexture(g, texture, panelX, panelY, w, h);
        }

        float fx = w / (float) PW;
        float fy = h / (float) PH;
        float level = RadioPlayer.state() == RadioPlayer.State.PLAYING ? RadioPlayer.level() : 0.2F;
        RadioNeon.draw(g, panelX + Math.round(74 * fx), panelY + Math.round(62 * fy),
                Math.round((56 + level * 14) * fx), station.accent(),
                0.10F + level * 0.44F);
        RadioNeon.drawRing(g, panelX + Math.round(74 * fx), panelY + Math.round(62 * fy),
                Math.round((52 + level * 5) * fx), station.accent(),
                0.22F + level * 0.58F);
        RadioNeon.drawRing(g, panelX + Math.round(74 * fx), panelY + Math.round(62 * fy),
                Math.round((55 + level * 7) * fx), station.accent(),
                0.10F + level * 0.34F);

        // Soft breathing halo behind the transport: quiet when paused, alive with the music.
        float beat = (float) (0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 400.0));
        RadioNeon.draw(g, panelX + Math.round(464 * fx), panelY + Math.round(162 * fy),
                Math.round((44 + level * 16) * fx), station.accent(),
                (0.04F + level * 0.26F) * beat);

        // RadioNeon restores the shader colour to opaque, so re-apply the menu opacity.
        RenderSystem.setShaderColor(1F, 1F, 1F, uiAlpha);
        drawLogoBars(g, w, h);
        drawArtworkBars(g, w, h);

        String track = RadioPlayer.nowPlaying();
        if (track == null || track.isBlank()) {
            track = L10n.tr("coint_ui.radio.live");
        }
        float textSc = w * (float) gs / PW;
        TRACK_TRANSITION.update(track, 20F * textSc, false);
        TRACK_TRANSITION.drawCentered(g, panelX + Math.round(700 * fx),
                panelY + Math.round(504 * fy), Math.round(340 * fx), gs, true);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private void drawHeaderBars(GuiGraphics g, int w, int h) {
        float fx = w / (float) PW;
        float fy = h / (float) PH;
        int accent = RadioPlayer.station().accent();
        int baseY = panelY + Math.round(92 * fy);
        int bars = 14;
        int barW = Math.max(1, Math.round(6 * fx));
        int gap = Math.max(1, Math.round(4 * fx));
        int startX = panelX + Math.round(610 * fx);
        int maxH = Math.max(6, Math.round(56 * fy));
        float level = RadioPlayer.state() == RadioPlayer.State.PLAYING ? RadioPlayer.level() : 0.15F;
        long t = System.currentTimeMillis();
        for (int i = 0; i < bars; i++) {
            double phase = t / 170.0 + i * 0.55;
            float shape = (float) (0.35 + 0.65 * Math.abs(Math.sin(phase)));
            int bh = Math.max(2, Math.round(maxH * (0.18F + 0.82F * level) * shape));
            int bx = startX + i * (barW + gap);
            int color = i % 3 == 0 ? 0xFF62D7FF : 0xFF2F80ED;
            g.fill(bx, baseY - bh, bx + barW, baseY, color | 0xFF000000);
        }
    }

    private void drawArtworkBars(GuiGraphics g, int w, int h) {
        RadioPlayer.tickSpectrum();
        float fx = w / (float) PW;
        float fy = h / (float) PH;
        int accent = RadioPlayer.station().accent();
        int baseY = panelY + Math.round(432 * fy);
        int bars = 28;
        int barW = Math.max(1, Math.round(6 * fx));
        int gap = Math.max(1, Math.round(4 * fx));
        int total = bars * barW + (bars - 1) * gap;
        int startX = panelX + Math.round(700 * fx) - total / 2;
        int maxH = Math.max(12, Math.round(212 * fy));
        boolean playing = RadioPlayer.state() == RadioPlayer.State.PLAYING;
        int bands = RadioPlayer.spectrumBands();

        for (int i = 0; i < bars; i++) {
            int band = Math.round(i * (bands - 1) / (float) Math.max(1, bars - 1));
            float value = playing ? RadioPlayer.spectrum(band) : 0F;
            int bh = Math.max(2, Math.round(maxH * (0.025F + 0.975F * value)));
            int bx = startX + i * (barW + gap);
            int alpha = 0xE6;
            g.fill(bx, baseY - bh, bx + barW, baseY, (alpha << 24) | (accent & 0xFFFFFF));
        }
    }

    /* ------------------------------------------------------------------- mouse */

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        double dx = (mx - panelX) / scale;
        double dy = (my - panelY) / scale;

        if (dx < 0 || dy < 0 || dx > PW || dy > PH) {
            onClose();
            return true;
        }

        if (in(dx, dy, 846, 26, 44, 44)) {
            UiSounds.click();
            onClose();
            return true;
        }
        if (in(dx, dy, 650, 34, 30, 30)) {
            resizeWidget(-40);
            return true;
        }
        if (in(dx, dy, 726, 34, 30, 30)) {
            resizeWidget(40);
            return true;
        }
        if (in(dx, dy, 790, 26, 44, 44)) {
            UiSounds.click();
            ClientPrefs.setRadioWidgetHidden(!ClientPrefs.radioWidgetHidden());
            return true;
        }
        if (in(dx, dy, 368, 134, 56, 56)) {
            UiSounds.click();
            RadioPlayer.previous();
            ClientPrefs.setRadioStation(RadioPlayer.station().id());
            ClientPrefs.setRadioOn(true);
            return true;
        }
        if (in(dx, dy, 432, 134, 56, 56)) {
            UiSounds.click();
            RadioKeys.toggleRadio();
            return true;
        }
        if (in(dx, dy, 496, 134, 56, 56)) {
            UiSounds.click();
            RadioPlayer.next();
            ClientPrefs.setRadioStation(RadioPlayer.station().id());
            ClientPrefs.setRadioOn(true);
            return true;
        }
        if (in(dx, dy, 300, 200, 116, 28)) {
            UiSounds.click();
            favoritesOnly = !favoritesOnly;
            scroll = 0;
            return true;
        }
        if (in(dx, dy, 424, 200, 40, 28)) {
            UiSounds.click();
            Minecraft.getInstance().setScreen(new RadioAddScreen(this));
            return true;
        }
        if (in(dx, dy, 680, 150, 200, 30)) {
            draggingVolume = true;
            setVolume(dx);
            return true;
        }
        if (dx >= 476 && dx <= 492 && dy >= ROW_START && dy <= ROW_START + ROWS * ROW_STEP) {
            draggingScroll = true;
            updateScroll(dy);
            return true;
        }

        int row = rowAt(dx, dy);
        if (row >= 0) {
            java.util.List<RadioStation> list = stations();
            int index = scroll + row;
            if (index >= list.size()) return true;
            RadioStation rowStation = list.get(index);

            // star: favourite toggle, does not change the playing station
            if (dx >= 392 && dx <= 416) {
                UiSounds.click();
                ClientPrefs.toggleRadioFavorite(rowStation.id());
                scroll = Math.max(0, Math.min(Math.max(0, stations().size() - ROWS), scroll));
                return true;
            }
            // trash: remove a custom station (dedicated button at the right edge)
            if (custom(rowStation) && dx >= 448 && dx <= 476) {
                UiSounds.click();
                ClientPrefs.removeRadioCustomStation(rowStation.id());
                scroll = Math.max(0, Math.min(Math.max(0, stations().size() - ROWS), scroll));
                return true;
            }

            UiSounds.click();
            RadioKeys.play(rowStation);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dragX, double dragY) {
        if (draggingVolume) {
            setVolume((mx - panelX) / scale);
            return true;
        }
        if (draggingScroll) {
            updateScroll((my - panelY) / scale);
            return true;
        }
        return super.mouseDragged(mx, my, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (draggingVolume) {
            draggingVolume = false;
            return true;
        }
        if (draggingScroll) {
            draggingScroll = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int max = Math.max(0, stations().size() - ROWS);
        scroll = Math.max(0, Math.min(max, scroll + (delta > 0 ? -1 : 1)));
        return true;
    }

    private void resizeWidget(int delta) {
        int current = ClientPrefs.radioWidth();
        if (current <= 0) current = 300;
        ClientPrefs.setRadioWidth(Math.max(240, Math.min(640, current + delta)));
        UiSounds.click();
    }

    private void setVolume(double designX) {
        int pct = (int) Math.round((designX - 680) / 200.0 * 100.0);
        pct = Math.max(0, Math.min(100, pct));
        ClientPrefs.setRadioVolume(pct);
        RadioPlayer.setVolume(pct);
    }

    private void updateScroll(double designY) {
        int max = Math.max(0, stations().size() - ROWS);
        if (max <= 0) {
            scroll = 0;
            return;
        }
        float t = (float) ((designY - ROW_START) / (ROWS * (float) ROW_STEP));
        t = Math.max(0F, Math.min(1F, t));
        scroll = Math.round(t * max);
    }

    private int rowAt(double dx, double dy) {
        if (dx < 32 || dx > 488) return -1;
        for (int i = 0; i < ROWS; i++) {
            int y = ROW_START + i * ROW_STEP;
            if (dy >= y && dy <= y + 42) {
                int index = scroll + i;
                return index < stations().size() ? i : -1;
            }
        }
        return -1;
    }

    private static boolean in(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x <= rx + rw && y >= ry && y <= ry + rh;
    }

    /* ----------------------------------------------------------------- texture */

    private ResourceLocation texture(int w, int h, RadioStation station,
                                            RadioPlayer.State state, int hoverRow, int scroll,
                                            int gs) {
        int pw = Math.max(1, w * gs);
        int ph = Math.max(1, h * gs);
        String key = RadioFonts.signature() + "|" + pw + "x" + ph + "|" + station.id() + "|"
                + state + "|" + hoverRow + "|" + scroll + "|" + ClientPrefs.radioVolume() + "|"
                + ClientPrefs.radioWidth() + "|" + ClientPrefs.radioWidgetHidden() + "|"
                + favoritesOnly + "|" + ClientPrefs.radioFavorites().hashCode() + "|"
                + ClientPrefs.radioCustomRevision();
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) return cached;

        try {
            float sc = pw / (float) PW;
            BufferedImage image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            Color accent = new Color(station.accent());
            float radius = 24 * sc;
            float border = Math.max(1F, 1.2F * sc);

            g.setPaint(new GradientPaint(0, 0, new Color(0x0D1A30), 0, ph, new Color(0x050A14)));
            g.fillRoundRect(0, 0, pw, ph, Math.round(radius * 2), Math.round(radius * 2));
            g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 140));
            g.setStroke(new BasicStroke(border));
            g.drawRoundRect(Math.round(border / 2F), Math.round(border / 2F),
                    Math.round(pw - border), Math.round(ph - border),
                    Math.round(radius * 2), Math.round(radius * 2));

            // header logo
            float cx = 74 * sc;
            float cy = 62 * sc;
            float r = 40 * sc;
            g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 34));
            g.fillOval(Math.round(cx - r * 1.16F), Math.round(cy - r * 1.16F),
                    Math.round(r * 2.32F), Math.round(r * 2.32F));
            g.setColor(new Color(0x0A1526));
            g.fillOval(Math.round(cx - r), Math.round(cy - r), Math.round(r * 2), Math.round(r * 2));
            g.setColor(accent);
            g.setStroke(new BasicStroke(1.6F * sc));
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
            g.fillOval(Math.round(140 * sc), Math.round(32 * sc),
                    Math.round(10 * sc), Math.round(10 * sc));
            g.setFont(bold().deriveFont(15 * sc));
            g.drawString(statusText, Math.round(156 * sc), Math.round(44 * sc));

            g.setFont(bold().deriveFont(32 * sc));
            g.setColor(new Color(0xF2F7FF));
            g.drawString(trim(station.name(), 22), Math.round(140 * sc), Math.round(80 * sc));

            g.setFont(medium().deriveFont(17 * sc));
            g.setColor(new Color(0x9FB3C8));
            g.drawString(trim(station.provider() + " · " + station.subtitle(), 48),
                    Math.round(140 * sc), Math.round(102 * sc));

            // header controls
            widgetToggle(g, sc, 790, 26);
            headerIcon(g, sc, 846, 26, true);

            // widget size stepper next to the widget toggle: same vertical centre as the header
            int radioWidth = ClientPrefs.radioWidth() > 0 ? ClientPrefs.radioWidth() : 300;
            sizeStepButton(g, sc, 650, 34, false);
            sizeStepButton(g, sc, 726, 34, true);
            g.setFont(bold().deriveFont(13 * sc));
            g.setColor(new Color(0xEAF6FF));
            drawCentered(g, String.valueOf(radioWidth), 703 * sc, 55 * sc);

            // transport, uniform 56x56 and centred on the panel
            transport(g, sc, 368, 134, 56, 56, 0);
            transport(g, sc, 432, 134, 56, 56, 1);
            transport(g, sc, 496, 134, 56, 56, 2);

            // volume, to the right
            drawSpeaker(g, sc, 640, 150);
            int vol = ClientPrefs.radioVolume();
            int volX = 680;
            int volW = 200;
            g.setColor(new Color(0x12233F));
            g.fillRoundRect(Math.round(volX * sc), Math.round(158 * sc), Math.round(volW * sc),
                    Math.round(8 * sc), Math.round(4 * sc), Math.round(4 * sc));
            g.setColor(accent);
            g.fillRoundRect(Math.round(volX * sc), Math.round(158 * sc),
                    Math.round(volW * sc * vol / 100F), Math.round(8 * sc),
                    Math.round(4 * sc), Math.round(4 * sc));
            int knobX = Math.round((volX + volW * vol / 100F) * sc);
            g.setColor(new Color(0xEAF6FF));
            g.fillOval(knobX - Math.round(8 * sc), Math.round(154 * sc),
                    Math.round(16 * sc), Math.round(16 * sc));

            // stations panel
            g.setColor(new Color(0x0A1424));
            g.fillRoundRect(Math.round(24 * sc), Math.round(196 * sc), Math.round(464 * sc),
                    Math.round(340 * sc), Math.round(16 * sc), Math.round(16 * sc));
            g.setColor(new Color(0x1B3157));
            g.setStroke(new BasicStroke(Math.max(1F, sc)));
            g.drawRoundRect(Math.round(24 * sc), Math.round(196 * sc), Math.round(464 * sc),
                    Math.round(340 * sc), Math.round(16 * sc), Math.round(16 * sc));

            g.setFont(bold().deriveFont(16 * sc));
            g.setColor(new Color(0xEAF6FF));
            g.drawString(L10n.tr("coint_ui.radio.stations"), Math.round(40 * sc),
                    Math.round(222 * sc));

            // favourites filter
            boolean fav = favoritesOnly;
            int filterX = 300;
            int filterY = 200;
            int filterW = 116;
            int filterH = 28;
            g.setColor(new Color(fav ? 0x1A2A48 : 0x0F1F36));
            g.fillRoundRect(Math.round(filterX * sc), Math.round(filterY * sc),
                    Math.round(filterW * sc), Math.round(filterH * sc),
                    Math.round(8 * sc), Math.round(8 * sc));
            g.setColor(new Color(fav ? 0xFFD166 : 0x2F6BD8));
            g.setStroke(new BasicStroke(Math.max(1F, sc)));
            g.drawRoundRect(Math.round(filterX * sc), Math.round(filterY * sc),
                    Math.round(filterW * sc), Math.round(filterH * sc),
                    Math.round(8 * sc), Math.round(8 * sc));
            g.setFont(bold().deriveFont(11.5F * sc));
            g.setColor(new Color(fav ? 0xFFD166 : 0x9FB3C8));
            drawCentered(g, L10n.tr(fav ? "coint_ui.radio.favorites" : "coint_ui.radio.all"),
                    (filterX + filterW / 2F) * sc, 219 * sc);

            // add custom station
            int addX = 424;
            int addY = 200;
            g.setColor(new Color(0x12233F));
            g.fillRoundRect(Math.round(addX * sc), Math.round(addY * sc),
                    Math.round(40 * sc), Math.round(28 * sc),
                    Math.round(9 * sc), Math.round(9 * sc));
            g.setColor(new Color(0x2F6BD8));
            g.drawRoundRect(Math.round(addX * sc), Math.round(addY * sc),
                    Math.round(40 * sc), Math.round(28 * sc),
                    Math.round(9 * sc), Math.round(9 * sc));
            g.setColor(new Color(0xEAF6FF));
            g.setStroke(new BasicStroke(Math.max(1.5F, 2F * sc)));
            g.drawLine(Math.round((addX + 20) * sc), Math.round((addY + 10) * sc),
                    Math.round((addX + 20) * sc), Math.round((addY + 18) * sc));
            g.drawLine(Math.round((addX + 16) * sc), Math.round((addY + 14) * sc),
                    Math.round((addX + 24) * sc), Math.round((addY + 14) * sc));

            java.util.List<RadioStation> list = stations();
            for (int i = 0; i < ROWS; i++) {
                int index = scroll + i;
                if (index >= list.size()) break;
                RadioStation row = list.get(index);
                int y = ROW_START + i * ROW_STEP;
                boolean sel = row.id().equals(station.id());
                boolean hover = i == hoverRow;
                if (sel || hover) {
                    g.setColor(sel ? new Color(0x142C4E) : new Color(0x0F1F36));
                    g.fillRoundRect(Math.round(32 * sc), Math.round(y * sc), Math.round(448 * sc),
                            Math.round(42 * sc), Math.round(10 * sc), Math.round(10 * sc));
                }
                if (sel) {
                    g.setColor(accent);
                    g.setStroke(new BasicStroke(Math.max(1.2F, 1.4F * sc)));
                    g.drawRoundRect(Math.round(32 * sc), Math.round(y * sc), Math.round(448 * sc),
                            Math.round(42 * sc), Math.round(10 * sc), Math.round(10 * sc));
                }
                // row icon
                g.setColor(sel ? accent : new Color(0x2F80ED));
                g.fillOval(Math.round(46 * sc), Math.round((y + 11) * sc),
                        Math.round(20 * sc), Math.round(20 * sc));
                g.setColor(new Color(0x08101C));
                g.fillRoundRect(Math.round(50 * sc), Math.round((y + 18) * sc),
                        Math.round(3 * sc), Math.round(8 * sc), Math.round(2 * sc), Math.round(2 * sc));
                g.fillRoundRect(Math.round(55 * sc), Math.round((y + 15) * sc),
                        Math.round(3 * sc), Math.round(11 * sc), Math.round(2 * sc), Math.round(2 * sc));
                g.fillRoundRect(Math.round(60 * sc), Math.round((y + 20) * sc),
                        Math.round(3 * sc), Math.round(6 * sc), Math.round(2 * sc), Math.round(2 * sc));

                g.setFont(medium().deriveFont(17 * sc));
                g.setColor(sel ? new Color(0xFFFFFF) : new Color(0xCFE3FF));
                drawStringFit(g, row.name(), 78 * sc, (y + 27) * sc, 300 * sc,
                        17 * sc, 10 * sc);

                // favourite star
                boolean favorite = ClientPrefs.isRadioFavorite(row.id());
                g.setColor(favorite ? new Color(0xFFD166) : new Color(0x5A6B82));
                star(g, Math.round(404 * sc), Math.round((y + 21) * sc), Math.round(8 * sc));

                // custom stations can be removed: a dedicated button, away from the star
                if (custom(row)) {
                    g.setColor(new Color(0x1A2230));
                    g.fillRoundRect(Math.round(452 * sc), Math.round((y + 10) * sc),
                            Math.round(20 * sc), Math.round(22 * sc),
                            Math.round(6 * sc), Math.round(6 * sc));
                    g.setColor(new Color(0xFF8A8A));
                    g.setStroke(new BasicStroke(Math.max(1F, 1.5F * sc)));
                    g.drawLine(Math.round(458 * sc), Math.round((y + 16) * sc),
                            Math.round(466 * sc), Math.round((y + 24) * sc));
                    g.drawLine(Math.round(466 * sc), Math.round((y + 16) * sc),
                            Math.round(458 * sc), Math.round((y + 24) * sc));
                }

                g.setColor(sel ? accent : new Color(0x1B3157));
                g.setStroke(new BasicStroke(Math.max(1F, 1.3F * sc)));
                g.drawOval(Math.round(428 * sc), Math.round((y + 14) * sc),
                        Math.round(14 * sc), Math.round(14 * sc));
                if (sel) {
                    g.fillOval(Math.round(432 * sc), Math.round((y + 18) * sc),
                            Math.round(6 * sc), Math.round(6 * sc));
                }
            }

            int total = list.size();
            if (total > ROWS) {
                int trackX = 482;
                int trackY = ROW_START;
                int trackW = 4;
                int trackH = ROWS * ROW_STEP;
                int thumbH = Math.max(26, Math.round(trackH * ROWS / (float) total));
                int max = total - ROWS;
                int thumbY = trackY + Math.round((trackH - thumbH) * (scroll / (float) max));
                g.setColor(new Color(0x1B3157));
                g.fillRoundRect(Math.round(trackX * sc), Math.round(trackY * sc),
                        Math.round(trackW * sc), Math.round(trackH * sc),
                        Math.round(3 * sc), Math.round(3 * sc));
                g.setColor(accent);
                g.fillRoundRect(Math.round(trackX * sc), Math.round(thumbY * sc),
                        Math.round(trackW * sc), Math.round(thumbH * sc),
                        Math.round(3 * sc), Math.round(3 * sc));
            }

            // artwork panel
            g.setColor(new Color(0x0A1424));
            g.fillRoundRect(Math.round(504 * sc), Math.round(196 * sc), Math.round(392 * sc),
                    Math.round(340 * sc), Math.round(16 * sc), Math.round(16 * sc));
            g.setColor(new Color(0x1B3157));
            g.setStroke(new BasicStroke(Math.max(1F, sc)));
            g.drawRoundRect(Math.round(504 * sc), Math.round(196 * sc), Math.round(392 * sc),
                    Math.round(340 * sc), Math.round(16 * sc), Math.round(16 * sc));

            g.setPaint(new GradientPaint(Math.round(520 * sc), Math.round(212 * sc),
                    new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 180),
                    Math.round(880 * sc), Math.round(444 * sc), new Color(0x0A1424)));
            g.fillRoundRect(Math.round(520 * sc), Math.round(212 * sc), Math.round(360 * sc),
                    Math.round(232 * sc), Math.round(12 * sc), Math.round(12 * sc));

            g.setFont(bold().deriveFont(24 * sc));
            g.setColor(new Color(0xFFFFFF));
            drawCenteredFit(g, station.name(), 700 * sc, 472 * sc, 344 * sc,
                    24 * sc, 14 * sc, true);
            g.setColor(new Color(0x9FB3C8));
            drawCenteredFit(g, station.provider() + " · " + station.subtitle(),
                    700 * sc, 492 * sc, 344 * sc, 16 * sc, 9 * sc, false);

            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation("coint_ui",
                    "radio_screen/" + Integer.toHexString(key.hashCode()) + "_" + pw + "x" + ph);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            CACHE.put(key, location);
            return location;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[RADIO] screen texture failed: {}", t.toString());
            return null;
        }
    }

    private void drawLogoBars(GuiGraphics g, int w, int h) {
        float fx = w / (float) PW;
        float fy = h / (float) PH;
        int accent = RadioPlayer.station().accent();
        int bars = 5;
        int barW = Math.max(1, Math.round(6 * fx));
        int gap = Math.max(1, Math.round(3.5F * fx));
        int total = bars * barW + (bars - 1) * gap;
        int startX = panelX + Math.round(74 * fx) - total / 2;
        int baseY = panelY + Math.round(86 * fy);
        int maxH = Math.max(4, Math.round(34 * fy));
        float level = RadioPlayer.state() == RadioPlayer.State.PLAYING ? RadioPlayer.level() : 0.15F;
        long t = System.currentTimeMillis();

        for (int i = 0; i < bars; i++) {
            double phase = t / 150.0 + i * 0.9;
            float shape = (float) (0.3 + 0.7 * Math.abs(Math.sin(phase)));
            int step = Math.max(1, Math.round((0.2F + 0.8F * level) * shape * 5F));
            int bh = Math.max(2, Math.round(maxH * step / 5F));
            int bx = startX + i * (barW + gap);
            g.fill(bx, baseY - bh, bx + barW, baseY, 0xFF000000 | (accent & 0xFFFFFF));
        }
    }

    private static void drawSpeaker(Graphics2D g, float sc, int x, int y) {
        int px = Math.round(x * sc);
        int py = Math.round((y + 12) * sc);
        int[] xs = {
                px + Math.round(1 * sc), px + Math.round(5 * sc),
                px + Math.round(10 * sc), px + Math.round(10 * sc),
                px + Math.round(5 * sc), px + Math.round(1 * sc)
        };
        int[] ys = {
                py - Math.round(4 * sc), py - Math.round(4 * sc),
                py - Math.round(9 * sc), py + Math.round(9 * sc),
                py + Math.round(4 * sc), py + Math.round(4 * sc)
        };
        g.setColor(new Color(0x9FB3C8));
        g.fillPolygon(xs, ys, 6);
        g.setStroke(new BasicStroke(Math.max(1F, 1.5F * sc)));
        g.drawArc(px + Math.round(7 * sc), py - Math.round(5 * sc),
                Math.round(10 * sc), Math.round(10 * sc), -52, 104);
        g.drawArc(px + Math.round(4 * sc), py - Math.round(8 * sc),
                Math.round(16 * sc), Math.round(16 * sc), -52, 104);
    }

    private static void sizeStepButton(Graphics2D g, float sc, int x, int y, boolean plus) {
        g.setColor(new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(30 * sc),
                Math.round(30 * sc), Math.round(9 * sc), Math.round(9 * sc));
        g.setColor(new Color(0x2F6BD8));
        g.setStroke(new BasicStroke(Math.max(1F, 1.2F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(30 * sc),
                Math.round(30 * sc), Math.round(9 * sc), Math.round(9 * sc));
        g.setColor(new Color(0xEAF6FF));
        g.setStroke(new BasicStroke(Math.max(1.5F, 2.1F * sc)));
        int cx = Math.round((x + 15) * sc);
        int cy = Math.round((y + 15) * sc);
        int r = Math.round(6 * sc);
        g.drawLine(cx - r, cy, cx + r, cy);
        if (plus) g.drawLine(cx, cy - r, cx, cy + r);
    }

    private static void sizeButton(Graphics2D g, float sc, int x, int y, boolean plus) {
        g.setColor(new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(44 * sc),
                Math.round(44 * sc), Math.round(10 * sc), Math.round(10 * sc));
        g.setColor(new Color(0x2F6BD8));
        g.setStroke(new BasicStroke(Math.max(1F, 1.2F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(44 * sc),
                Math.round(44 * sc), Math.round(10 * sc), Math.round(10 * sc));
        int cx = Math.round((x + 22) * sc);
        int cy = Math.round((y + 22) * sc);
        int s = Math.round(8 * sc);
        g.setColor(new Color(0xEAF6FF));
        g.setStroke(new BasicStroke(Math.max(2F, 2.4F * sc)));
        g.drawLine(cx - s, cy, cx + s, cy);
        if (plus) g.drawLine(cx, cy - s, cx, cy + s);
    }

    private static void widgetToggle(Graphics2D g, float sc, int x, int y) {
        boolean hidden = ClientPrefs.radioWidgetHidden();
        g.setColor(new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(44 * sc),
                Math.round(44 * sc), Math.round(10 * sc), Math.round(10 * sc));
        g.setColor(hidden ? new Color(0x8A4A55) : new Color(0x2F6BD8));
        g.setStroke(new BasicStroke(Math.max(1F, 1.2F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(44 * sc),
                Math.round(44 * sc), Math.round(10 * sc), Math.round(10 * sc));

        int cx = Math.round((x + 22) * sc);
        int cy = Math.round((y + 20) * sc);
        int bw = Math.round(18 * sc);
        int bh = Math.round(12 * sc);
        g.setColor(hidden ? new Color(0x7F8FA3) : new Color(0xEAF6FF));
        g.setStroke(new BasicStroke(Math.max(1F, 1.5F * sc)));
        g.drawRoundRect(cx - bw / 2, cy - bh / 2, bw, bh, Math.round(3 * sc),
                Math.round(3 * sc));
        g.drawLine(cx, cy + bh / 2, cx, cy + bh / 2 + Math.round(3 * sc));
        g.drawLine(cx - Math.round(4 * sc), cy + bh / 2 + Math.round(3 * sc),
                cx + Math.round(4 * sc), cy + bh / 2 + Math.round(3 * sc));
        if (hidden) {
            g.setColor(new Color(0xF07A7A));
            g.setStroke(new BasicStroke(Math.max(1.5F, 2.2F * sc)));
            g.drawLine(cx - Math.round(10 * sc), cy + Math.round(11 * sc),
                    cx + Math.round(10 * sc), cy - Math.round(11 * sc));
        }

        g.setFont(medium().deriveFont(11 * sc));
        g.setColor(new Color(0x9FB3C8));
        drawCentered(g, L10n.tr("coint_ui.radio.widget"), 812 * sc, 84 * sc);
    }

    private static void headerIcon(Graphics2D g, float sc, int x, int y, boolean close) {
        g.setColor(new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(44 * sc),
                Math.round(44 * sc), Math.round(10 * sc), Math.round(10 * sc));
        g.setColor(new Color(0x2F6BD8));
        g.setStroke(new BasicStroke(Math.max(1F, 1.2F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(44 * sc),
                Math.round(44 * sc), Math.round(10 * sc), Math.round(10 * sc));
        g.setColor(new Color(0xEAF6FF));
        g.setStroke(new BasicStroke(Math.max(2F, 2.4F * sc)));
        int cx = Math.round((x + 22) * sc);
        int cy = Math.round((y + 22) * sc);
        int s = Math.round(8 * sc);
        if (close) {
            g.drawLine(cx - s, cy - s, cx + s, cy + s);
            g.drawLine(cx + s, cy - s, cx - s, cy + s);
        } else {
            g.drawLine(cx - s, cy + Math.round(3 * sc), cx, cy - Math.round(5 * sc));
            g.drawLine(cx + s, cy + Math.round(3 * sc), cx, cy - Math.round(5 * sc));
        }
    }

    private static void transport(Graphics2D g, float sc, int x, int y, int w, int h, int kind) {
        Color accent = new Color(0x2F80ED);
        boolean filled = kind == 1;
        g.setColor(filled ? accent : new Color(0x12233F));
        g.fillRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(w * sc),
                Math.round(h * sc), Math.round(12 * sc), Math.round(12 * sc));
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(),
                filled ? 255 : 120));
        g.setStroke(new BasicStroke(Math.max(1F, 1.3F * sc)));
        g.drawRoundRect(Math.round(x * sc), Math.round(y * sc), Math.round(w * sc),
                Math.round(h * sc), Math.round(12 * sc), Math.round(12 * sc));

        int cx = Math.round((x + w / 2F) * sc);
        int cy = Math.round((y + h / 2F) * sc);
        int s = Math.round((kind == 1 ? 12 : 10) * sc);
        g.setColor(Color.WHITE);
        if (kind == 1) {
            if (RadioPlayer.state() == RadioPlayer.State.PLAYING) {
                int bw = Math.max(2, Math.round(4 * sc));
                g.fillRect(cx - s + 1, cy - s, bw, s * 2);
                g.fillRect(cx + s - bw - 1, cy - s, bw, s * 2);
            } else {
                g.fillPolygon(new int[]{cx - s + 2, cx - s + 2, cx + s},
                        new int[]{cy - s, cy + s, cy}, 3);
            }
            return;
        }
        int arrow = Math.round(9 * sc);
        int bar = Math.max(2, Math.round(3 * sc));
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

    /* ------------------------------------------------------------------ helpers */

    private static void drawCentered(Graphics2D g, String text, float cx, float baseline) {
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, cx - w / 2F, baseline);
    }

    /** Centred text that shrinks to fit a fixed box, so any font family stays readable. */
    private static void drawCenteredFit(Graphics2D g, String text, float cx, float baseline,
                                        float maxWidth, float startPx, float minPx,
                                        boolean boldFace) {
        Font base = boldFace ? bold() : medium();
        float size = startPx;
        Font font = base.deriveFont(size);
        g.setFont(font);
        while (size > minPx && g.getFontMetrics().stringWidth(text) > maxWidth) {
            size -= 0.5F;
            font = base.deriveFont(size);
            g.setFont(font);
        }
        if (g.getFontMetrics().stringWidth(text) > maxWidth) {
            text = ellipsize(g, text, maxWidth);
        }
        drawCentered(g, text, cx, baseline);
    }

    private static String ellipsize(Graphics2D g, String text, float maxWidth) {
        String suffix = "…";
        int length = text.length();
        while (length > 0
                && g.getFontMetrics().stringWidth(text.substring(0, length) + suffix) > maxWidth) {
            length--;
        }
        return length <= 0 ? "" : text.substring(0, length) + suffix;
    }

    /** Left-aligned text that shrinks to fit a fixed box. */
    private static void drawStringFit(Graphics2D g, String text, float x, float baseline,
                                      float maxWidth, float startPx, float minPx) {
        Font base = medium();
        float size = startPx;
        Font font = base.deriveFont(size);
        g.setFont(font);
        while (size > minPx && g.getFontMetrics().stringWidth(text) > maxWidth) {
            size -= 0.5F;
            font = base.deriveFont(size);
            g.setFont(font);
        }
        if (g.getFontMetrics().stringWidth(text) > maxWidth) {
            text = ellipsize(g, text, maxWidth);
        }
        g.drawString(text, x, baseline);
    }

    private static void star(Graphics2D g, int cx, int cy, int radius) {
        int[] xs = new int[10];
        int[] ys = new int[10];
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2D + i * Math.PI / 5D;
            double r = (i & 1) == 0 ? radius : radius * 0.45D;
            xs[i] = (int) Math.round(cx + Math.cos(angle) * r);
            ys[i] = (int) Math.round(cy + Math.sin(angle) * r);
        }
        g.fillPolygon(xs, ys, 10);
    }

    private static String trim(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    private static Font medium() {
        syncFonts();
        return MEDIUM;
    }

    private static Font bold() {
        syncFonts();
        return BOLD;
    }

    private static void syncFonts() {
        String sig = RadioFonts.signature();
        if (sig.equals(FONT_SIG) && MEDIUM != null) return;
        FONT_SIG = sig;
        MEDIUM = RadioFonts.regular(16F);
        BOLD = RadioFonts.bold(16F);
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
