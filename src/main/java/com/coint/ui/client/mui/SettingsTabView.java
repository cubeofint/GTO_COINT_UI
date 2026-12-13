package com.coint.ui.client.mui;

import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Settings tab: sounds, interface switches, menu scale / opacity and language. */
public final class SettingsTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int PURPLE = 0xFFBB63FF;
    private static final int CARD_EDGE = 0xFF13264E;

    private static final float COL_W = 512F;
    private static final float ROW_H = 40F;
    private static final float ROW_STEP = 44F;
    private static final float LEFT_X = 30F;
    private static final float RIGHT_X = 557F;
    private static final float ROWS_Y = 88F;
    private static final float FONT_W = 230F;
    /** Six rows are visible; the rest is reachable with the mouse wheel. */
    private static final float RIGHT_VIEW_H = 6F * ROW_STEP - 4F;

    private AbsoluteLayout fontMenu;
    private View fontScrim;
    private AbsoluteLayout skinMenu;
    private View skinScrim;
    private AbsoluteLayout rightContent;
    private View rightBar;
    private int rightRowCount;
    private float rightScroll;
    private icyllis.modernui.animation.ValueAnimator scrollAnim;
    private AbsoluteLayout rightViewport;
    private final icyllis.modernui.mc.MuiModApi.OnScrollListener scrollListener = this::onScrollDelta;

    private final float s;
    private final Runnable onRebuild;
    private final java.util.function.IntConsumer opacityPreview;
    private final java.util.function.IntConsumer scalePreview;

    public SettingsTabView(Context ctx, float scale, Runnable onRebuild,
                           java.util.function.IntConsumer opacityPreview,
                           java.util.function.IntConsumer scalePreview) {
        super(ctx);
        this.s = scale;
        this.onRebuild = onRebuild;
        this.opacityPreview = opacityPreview;
        this.scalePreview = scalePreview;
        build();
    }

    private void build() {
        addText(this, L10n.tr("coint_ui.settings.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(600), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.settings.subtitle"), 17F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(560), d(22), Gravity.START);

        /* ------------------------------------------------------------- sounds */
        addText(this, L10n.tr("coint_ui.settings.section.sound"), 17F, MuiUi.alumniBold(), GOLD,
                d(LEFT_X), d(64), d(320), d(20), Gravity.START);

        toggleRow(this, LEFT_X, ROWS_Y, "coint_ui.settings.sound.master",
                ClientPrefs.soundMaster(), v -> {
                    ClientPrefs.setAllSounds(v);
                    rebuildScreen();
                });
        toggleRow(this, LEFT_X, ROWS_Y + ROW_STEP, "coint_ui.settings.sound.levelup",
                ClientPrefs.soundSetting(ClientPrefs.Sound.LEVEL_UP),
                v -> soundCategory(ClientPrefs.Sound.LEVEL_UP, v));
        toggleRow(this, LEFT_X, ROWS_Y + 2 * ROW_STEP, "coint_ui.settings.sound.quests",
                ClientPrefs.soundSetting(ClientPrefs.Sound.QUESTS),
                v -> soundCategory(ClientPrefs.Sound.QUESTS, v));
        toggleRow(this, LEFT_X, ROWS_Y + 3 * ROW_STEP, "coint_ui.settings.sound.notices",
                ClientPrefs.soundSetting(ClientPrefs.Sound.NOTICES),
                v -> soundCategory(ClientPrefs.Sound.NOTICES, v));
        toggleRow(this, LEFT_X, ROWS_Y + 4 * ROW_STEP, "coint_ui.settings.sound.clicks",
                ClientPrefs.soundSetting(ClientPrefs.Sound.CLICKS),
                v -> soundCategory(ClientPrefs.Sound.CLICKS, v));

        /* ------------------------------------------------------------- quality of life */
        toggleRow(this, LEFT_X, ROWS_Y + 5 * ROW_STEP, "coint_ui.settings.ui.dnd",
                ClientPrefs.hudDnd(), v -> {
                    ClientPrefs.setHudDnd(v);
                    if (v) com.coint.ui.client.HudToasts.clear();
                    rebuildScreen();
                });
        toggleRow(this, LEFT_X, ROWS_Y + 6 * ROW_STEP, "coint_ui.settings.ui.hide_cosmetics",
                ClientPrefs.hideOtherCosmetics(), v -> {
                    ClientPrefs.setHideOtherCosmetics(v);
                    rebuildScreen();
                });

        /* ---------------------------------------------------------- interface */
        addText(this, L10n.tr("coint_ui.settings.section.ui"), 17F, MuiUi.alumniBold(), CYAN,
                d(RIGHT_X), d(64), d(320), d(20), Gravity.START);

        // The right column lives in a clipped viewport: the wheel scrolls it instead of the tab
        // growing every time another option is added.
        AbsoluteLayout rightView = new ClipLayout(getContext());
        rightView.setClipChildren(true);
        rightViewport = rightView;
        rightContent = new AbsoluteLayout(getContext());
        rightView.addView(rightContent,
                new AbsoluteLayout.LayoutParams(d(COL_W), d(RIGHT_VIEW_H), 0, 0));
        addView(rightView, at(COL_W, RIGHT_VIEW_H, RIGHT_X, ROWS_Y));

        rightBar = new View(getContext());
        rightBar.setBackground(MuiUi.solid(0x332F6BD8, d(2)));
        addView(rightBar, at(3F, RIGHT_VIEW_H, RIGHT_X + COL_W + 6F, ROWS_Y));

        toggleRow(rightContent, 0F, 0F, "coint_ui.settings.ui.animation",
                ClientPrefs.pageAnimation(), ClientPrefs::setPageAnimation);
        toggleRow(rightContent, 0F, ROW_STEP, "coint_ui.settings.ui.hud",
                ClientPrefs.hudToasts(), ClientPrefs::setHudToasts);
        toggleRow(rightContent, 0F, 7F * ROW_STEP, "coint_ui.settings.ui.motion",
                ClientPrefs.motionFx(), ClientPrefs::setMotionFx);
        toggleRow(rightContent, 0F, 8F * ROW_STEP, "coint_ui.settings.ui.ambient",
                ClientPrefs.ambientFx(), ClientPrefs::setAmbientFx);

        /* -------------------------------------------------------------- radio */
        toggleRow(rightContent, 0F, 9F * ROW_STEP, "coint_ui.settings.radio.on",
                com.coint.ui.client.radio.RadioPlayer.isOn(), v -> {
                    if (v != com.coint.ui.client.radio.RadioPlayer.isOn()) {
                        com.coint.ui.client.radio.RadioKeys.toggleRadio();
                    }
                    rebuildScreen();
                });

        sliderRow(rightContent, 0F, 10F * ROW_STEP, "coint_ui.settings.radio.volume",
                0, 100, ClientPrefs.radioVolume(), "%", pct -> {
                    ClientPrefs.setRadioVolume(pct);
                    com.coint.ui.client.radio.RadioPlayer.setVolume(pct);
                });

        comboRow(rightContent, 0F, 11F * ROW_STEP, "coint_ui.settings.radio.key",
                () -> com.coint.ui.client.KeyCapture.comboName(
                        ClientPrefs.radioKey(), ClientPrefs.radioMods()),
                (key, mods) -> ClientPrefs.setRadioCombo(key, mods));

        int scalePct = ClientPrefs.uiScalePct();
        sliderRow(rightContent, 0F, 2F * ROW_STEP, "coint_ui.settings.menu.scale", 40, 200, scalePct, "%",
                pct -> { ClientPrefs.setUiScalePct(pct); rebuildScreen(); },
                pct -> { if (scalePreview != null) scalePreview.accept(pct); });

        int opacityPct = ClientPrefs.menuOpacityPct();
        sliderRow(rightContent, 0F, 3F * ROW_STEP, "coint_ui.settings.menu.opacity", 20, 100, opacityPct, "%",
                pct -> { ClientPrefs.setMenuOpacityPct(pct); rebuildScreen(); },
                pct -> { if (opacityPreview != null) opacityPreview.accept(pct); });

        valueRow(rightContent, 0F, 4F * ROW_STEP, "coint_ui.settings.menu.language", languageLabel(), () -> {
            ClientPrefs.cycleLanguage();
            UiSounds.click();
            // rebuild the whole menu so tabs and every open view pick up the new locale at once
            if (onRebuild != null) onRebuild.run();
        });

        /* ------------------------------------------------------- typography */
        fontRow(rightContent, 0F, 5F * ROW_STEP);
        keyRow(rightContent, 0F, 6F * ROW_STEP);
        skinRow(rightContent, 0F, 12F * ROW_STEP);
        // Text size preset is parked for now: the font picker is enough.
        // sizeRow(rightContent, 0F, 7F * ROW_STEP);

        toggleRow(rightContent, 0F, 13F * ROW_STEP, "coint_ui.settings.ui.trade_notify",
                ClientPrefs.tradeNotifications(), ClientPrefs::setTradeNotifications);

        finishRightColumn(14);

        /* ------------------------------------------------------------ buttons */
        AbsoluteLayout reset = pill(L10n.tr("coint_ui.settings.reset"), CYAN, 250F);
        reset.setOnClickListener(v -> {
            UiSounds.click();
            ClientPrefs.reset();
            if (onRebuild != null) onRebuild.run();
        });
        addView(reset, at(250F, 40F, LEFT_X, 396F));

        String version = net.minecraftforge.fml.ModList.get().getModContainerById("coint_ui")
                .map(c -> c.getModInfo().getVersion().toString()).orElse("?");
        addText(this, L10n.tr("coint_ui.settings.key.hint"), 12F, MuiUi.alumni(), MUTED,
                d(600), d(436), d(469), d(18), Gravity.END);
        addText(this, L10n.tr("coint_ui.settings.version", version), 14F, MuiUi.alumni(), MUTED,
                d(600), d(458), d(469), d(22), Gravity.END);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        icyllis.modernui.mc.MuiModApi.addOnScrollListener(scrollListener);
    }

    @Override
    protected void onDetachedFromWindow() {
        com.coint.ui.client.KeyCapture.cancel();
        icyllis.modernui.mc.MuiModApi.removeOnScrollListener(scrollListener);
        closeFontMenu();
        closeSkinMenu();
        super.onDetachedFromWindow();
    }

    /* ------------------------------------------------------- right column scroll */

    private void finishRightColumn(int rows) {
        rightRowCount = rows;
        rightScroll = 0F;
        if (rightContent != null) {
            rightContent.setTranslationY(0F);
            rightContent.setLayoutParams(new AbsoluteLayout.LayoutParams(
                    d(COL_W), d(rows * ROW_STEP), 0, 0));
            rightContent.requestLayout();
        }
        updateRightBar();
    }

    private void onScrollDelta(double dx, double dy) {
        if (Math.abs(dy) < 0.01D) return;
        final boolean down = dy < 0D;
        icyllis.modernui.mc.MuiModApi.postToUiThread(() -> scrollRight(down ? 1 : -1));
    }

    private void scrollRight(int rows) {
        if (rightContent == null) return;
        float viewH = d(RIGHT_VIEW_H);
        float contentH = d(rightRowCount * ROW_STEP);
        float max = Math.max(0F, contentH - viewH);
        float next = Math.max(0F, Math.min(max, rightScroll + rows * d(ROW_STEP)));
        if (Math.abs(next - rightScroll) < 0.5F) return;
        rightScroll = next;
        closeFontMenu();   // the list is anchored to a row, so it would drift while scrolling
        closeSkinMenu();
        if (rightContent != null) {
            if (com.coint.ui.client.ClientPrefs.motionFx()) {
                if (scrollAnim != null) scrollAnim.cancel();
                float from = rightContent.getTranslationY();
                scrollAnim = MuiAnim.spring(
                        icyllis.modernui.animation.ValueAnimator.ofFloat(from, -rightScroll));
                scrollAnim.setDuration(220L);
                scrollAnim.addUpdateListener(a -> {
                    rightContent.setTranslationY((float) a.getAnimatedValue());
                    if (rightViewport != null) rightViewport.invalidate();
                });
                scrollAnim.start();
            } else {
                rightContent.setTranslationY(-rightScroll);
                if (rightViewport != null) rightViewport.invalidate();
            }
        }
        updateRightBar();
    }

    private void updateRightBar() {
        if (rightBar == null) return;
        float viewH = d(RIGHT_VIEW_H);
        float contentH = d(rightRowCount * ROW_STEP);
        if (contentH <= viewH + 1F) {
            rightBar.setVisibility(View.GONE);
            return;
        }
        rightBar.setVisibility(View.VISIBLE);
        float barH = Math.max(d(28F), viewH * viewH / contentH);
        float travel = viewH - barH;
        float max = Math.max(1F, contentH - viewH);
        float fraction = Math.min(1F, Math.max(0F, rightScroll / max));
        rightBar.setLayoutParams(new AbsoluteLayout.LayoutParams(
                d(3F), Math.round(barH), d(RIGHT_X + COL_W + 6F),
                d(ROWS_Y) + Math.round(fraction * travel)));
    }

    private void rebuildScreen() {
        if (onRebuild != null) onRebuild.run();
    }

    /* --------------------------------------------------------------- rows */

    /** Enabling a category also clears the global mute, so playback starts immediately. */
    private void soundCategory(ClientPrefs.Sound kind, boolean on) {
        ClientPrefs.setSound(kind, on);
        if (on && !ClientPrefs.soundMaster()) {
            ClientPrefs.setSoundMaster(true);
            rebuildScreen();
        }
    }

    private void toggleRow(AbsoluteLayout parent, float x, float top, String key, boolean initial,
                           Consumer<Boolean> listener) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);
        addText(card, L10n.tr(key), 17F, MuiUi.alumniBold(), WHITE,
                d(16), d(0), d(COL_W - 96F), d(ROW_H), Gravity.START);

        Switch toggle = new Switch(initial, listener);
        card.addView(toggle, at(52F, 26F, COL_W - 68F, 7F));
        card.setOnClickListener(v -> toggle.flip());
    }

    private void valueRow(AbsoluteLayout parent, float x, float top, String key, String value,
                          Runnable onClick) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);
        addText(card, L10n.tr(key), 17F, MuiUi.alumniBold(), WHITE,
                d(16), d(0), d(COL_W - 170F), d(ROW_H), Gravity.START);

        AbsoluteLayout pill = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0D1E38, d(9));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        pill.setBackground(bg);
        addText(pill, value, 15F, MuiUi.alumniBold(), CYAN,
                d(0), d(0), d(132), d(28), Gravity.CENTER);
        pill.setOnClickListener(v -> onClick.run());
        card.addView(pill, at(132F, 28F, COL_W - 148F, 6F));
        card.setOnClickListener(v -> onClick.run());
    }

    /** Font picker: a compact dropdown that opens upwards over the rows above it. */
    private void fontRow(AbsoluteLayout parent, float x, float top) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);
        addText(card, L10n.tr("coint_ui.settings.menu.font"), 17F, MuiUi.alumniBold(), WHITE,
                d(16), d(0), d(COL_W - 260F), d(ROW_H), Gravity.START);

        AbsoluteLayout pill = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0D1E38, d(9));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        pill.setBackground(bg);
        TextView value = MuiUi.text(getContext(), MuiFonts.currentLabel(), 15F * s, CYAN, MuiUi.alumniBold());
        value.setGravity(Gravity.CENTER);
        pill.addView(value, at(FONT_W, 28F, 0F, 0F));
        card.addView(pill, at(FONT_W, 28F, COL_W - FONT_W - 16F, 6F));

        card.setOnClickListener(v -> {
            UiSounds.click();
            // Anchor to the row's real on-screen position: the right column is scrolled, so the
            // fixed design offset would put the menu somewhere else.
            toggleFontMenu(RIGHT_X + x, card);
        });
    }

    private void toggleFontMenu(float x, View anchorView) {
        closeSkinMenu();
        if (fontMenu != null) {
            closeFontMenu();
            return;
        }
        java.util.List<MuiFonts.Option> options = MuiFonts.options();
        float itemH = 30F;
        float anchorY = anchorDesignY(anchorView);
        float menuTop = Math.max(0F, anchorY - options.size() * itemH - 2F);

        // Full-tab scrim: any click outside the list closes it.
        fontScrim = new View(getContext());
        fontScrim.setOnClickListener(v -> closeFontMenu());
        addView(fontScrim, at(1086F, 490F, 0F, 0F));

        AbsoluteLayout menu = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xF20A1526, d(9));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        menu.setBackground(bg);

        String current = MuiFonts.current();
        for (int i = 0; i < options.size(); i++) {
            MuiFonts.Option option = options.get(i);
            boolean selected = option.id().equals(current);
            TextView item = MuiUi.text(getContext(), option.label(), 16F * s,
                    selected ? GOLD : WHITE, MuiFonts.preview(option.id()));
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            item.setPadding(d(14), 0, d(10), 0);
            item.setOnClickListener(v -> {
                UiSounds.click();
                MuiFonts.select(option.id());
                closeFontMenu();
                rebuildScreen();
            });
            menu.addView(item, at(FONT_W, itemH, 0F, i * itemH));
        }
        addView(menu, at(FONT_W, options.size() * itemH, x + COL_W - FONT_W - 16F, menuTop));
        fontMenu = menu;
    }

    private void closeFontMenu() {
        if (fontMenu != null) {
            removeView(fontMenu);
            fontMenu = null;
        }
        if (fontScrim != null) {
            removeView(fontScrim);
            fontScrim = null;
        }
    }

    /** UI skin picker: COINT widgets or untouched vanilla ones. */
    private void skinRow(AbsoluteLayout parent, float x, float top) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);
        addText(card, L10n.tr("coint_ui.settings.menu.skin"), 17F, MuiUi.alumniBold(), WHITE,
                d(16), d(0), d(COL_W - 260F), d(ROW_H), Gravity.START);

        AbsoluteLayout pill = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0D1E38, d(9));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        pill.setBackground(bg);
        TextView value = MuiUi.text(getContext(), skinLabel(), 15F * s, CYAN, MuiUi.alumniBold());
        value.setGravity(Gravity.CENTER);
        pill.addView(value, at(FONT_W, 28F, 0F, 0F));
        card.addView(pill, at(FONT_W, 28F, COL_W - FONT_W - 16F, 6F));

        card.setOnClickListener(v -> {
            UiSounds.click();
            toggleSkinMenu(RIGHT_X + x, card);
        });
    }

    /** Real on-screen Y of a row inside the scrolled viewport, converted back to design units. */
    private float anchorDesignY(View row) {
        int[] tab = new int[2];
        int[] at = new int[2];
        getLocationInWindow(tab);
        row.getLocationInWindow(at);
        float px = (at[1] + row.getHeight()) - tab[1];
        return px / Math.max(0.0001F, s);
    }

    private String skinLabel() {
        return ClientPrefs.vanillaWidgets()
                ? L10n.tr("coint_ui.settings.skin.vanilla")
                : L10n.tr("coint_ui.settings.skin.coint");
    }

    private void toggleSkinMenu(float x, View anchorView) {
        closeFontMenu();
        if (skinMenu != null) {
            closeSkinMenu();
            return;
        }
        String[] labels = {
                L10n.tr("coint_ui.settings.skin.coint"),
                L10n.tr("coint_ui.settings.skin.vanilla")
        };
        float itemH = 30F;
        float anchorY = anchorDesignY(anchorView);
        float menuTop = Math.max(0F, anchorY - labels.length * itemH - 2F);

        skinScrim = new View(getContext());
        skinScrim.setOnClickListener(v -> closeSkinMenu());
        addView(skinScrim, at(1086F, 490F, 0F, 0F));

        AbsoluteLayout menu = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xF20A1526, d(9));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        menu.setBackground(bg);

        boolean vanilla = ClientPrefs.vanillaWidgets();
        for (int i = 0; i < labels.length; i++) {
            boolean selected = (i == 1) == vanilla;
            TextView item = MuiUi.text(getContext(), labels[i], 16F * s,
                    selected ? GOLD : WHITE, MuiUi.alumniBold());
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            item.setPadding(d(14), 0, d(10), 0);
            final boolean pickVanilla = i == 1;
            item.setOnClickListener(v -> {
                UiSounds.click();
                ClientPrefs.setVanillaWidgets(pickVanilla);
                closeSkinMenu();
                rebuildScreen();
            });
            menu.addView(item, at(FONT_W, itemH, 0F, i * itemH));
        }
        addView(menu, at(FONT_W, labels.length * itemH, x + COL_W - FONT_W - 16F, menuTop));
        skinMenu = menu;
    }

    private void closeSkinMenu() {
        if (skinMenu != null) {
            removeView(skinMenu);
            skinMenu = null;
        }
        if (skinScrim != null) {
            removeView(skinScrim);
            skinScrim = null;
        }
    }

    /** Text size preset: three pills (small / medium / large). */
    private void sizeRow(AbsoluteLayout parent, float x, float top) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);
        addText(card, L10n.tr("coint_ui.settings.menu.textsize"), 17F, MuiUi.alumniBold(), WHITE,
                d(16), d(0), d(COL_W - 210F), d(ROW_H), Gravity.START);

        String[] keys = {
                "coint_ui.settings.text.small",
                "coint_ui.settings.text.medium",
                "coint_ui.settings.text.large"
        };
        float pillW = 52F;
        float gap = 4F;
        float startX = COL_W - 16F - (3F * pillW + 2F * gap);
        int selected = ClientPrefs.textSize();
        for (int i = 0; i < 3; i++) {
            final int chosen = i;
            boolean on = selected == i;
            AbsoluteLayout pill = new AbsoluteLayout(getContext());
            GradientDrawable bg = MuiUi.solid(on ? 0xFF175CFF : 0xFF0D1E38, d(9));
            bg.setStroke(Math.max(1, d(1)), on ? 0xFF8FC5FF : 0xFF2F6BD8);
            pill.setBackground(bg);
            TextView label = MuiUi.text(getContext(), L10n.tr(keys[i]), 12F + i * 2F,
                    on ? 0xFFFFFFFF : CYAN, MuiUi.alumniBold());
            label.setGravity(Gravity.CENTER);
            pill.addView(label, at(pillW, 28F, 0F, 0F));
            pill.setOnClickListener(v -> {
                if (ClientPrefs.textSize() == chosen) return;
                UiSounds.click();
                ClientPrefs.setTextSize(chosen);
                rebuildScreen();
            });
            card.addView(pill, at(pillW, 28F, startX + i * (pillW + gap), 6F));
        }
    }

    private void keyRow(AbsoluteLayout parent, float x, float top) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);

        TextView label = MuiUi.text(getContext(), L10n.tr("coint_ui.settings.key.menu"),
                17F * s, WHITE, MuiUi.alumniBold());
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(label, at(380F, ROW_H, 16F, 0F));

        AbsoluteLayout field = new AbsoluteLayout(getContext());
        GradientDrawable fieldBg = MuiUi.solid(0xFF071629, d(8));
        fieldBg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        field.setBackground(fieldBg);
        field.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            fieldBg.setStroke(Math.max(1, d(1)), in ? 0xFF62D7FF : 0xFF2F6BD8);
            field.invalidate();
            return false;
        });

        TextView value = MuiUi.text(getContext(),
                com.coint.ui.client.KeyCapture.isPending()
                        ? "..."
                        : com.coint.ui.client.KeyCapture.keyName(),
                14F * s, CYAN, MuiUi.alumniBold());
        value.setGravity(Gravity.CENTER);
        field.addView(value, at(72F, 28F, 0F, 0F));
        card.addView(field, at(72F, 28F, COL_W - 88F, 6F));

        Runnable begin = () -> {
            UiSounds.click();
            com.coint.ui.client.KeyCapture.begin();
            value.setText("...");
        };

        Runnable update = () -> post(() -> value.setText(
                com.coint.ui.client.KeyCapture.isPending()
                        ? "..."
                        : com.coint.ui.client.KeyCapture.keyName()));
        com.coint.ui.client.KeyCapture.addListener(update);
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) { }

            @Override
            public void onViewDetachedFromWindow(View v) {
                com.coint.ui.client.KeyCapture.removeListener(update);
            }
        });

        // every part of the row starts capturing, not just the outer card
        card.setOnClickListener(v -> begin.run());
        field.setOnClickListener(v -> begin.run());
        value.setOnClickListener(v -> begin.run());
        label.setOnClickListener(v -> begin.run());
    }

    /** Same row as {@link #keyRow} but captures a key + Ctrl/Alt/Shift combo. */
    private void comboRow(AbsoluteLayout parent, float x, float top, String key,
                          java.util.function.Supplier<String> valueText,
                          java.util.function.BiConsumer<Integer, Integer> onCaptured) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);

        TextView label = MuiUi.text(getContext(), L10n.tr(key), 17F * s, WHITE, MuiUi.alumniBold());
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(label, at(220F, ROW_H, 16F, 0F));

        AbsoluteLayout field = new AbsoluteLayout(getContext());
        GradientDrawable fieldBg = MuiUi.solid(0xFF071629, d(8));
        fieldBg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        field.setBackground(fieldBg);
        field.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            fieldBg.setStroke(Math.max(1, d(1)), in ? 0xFF62D7FF : 0xFF2F6BD8);
            field.invalidate();
            return false;
        });

        TextView value = MuiUi.text(getContext(),
                com.coint.ui.client.KeyCapture.isComboPending() ? "..." : valueText.get(),
                14F * s, CYAN, MuiUi.alumniBold());
        value.setGravity(Gravity.CENTER);
        field.addView(value, at(COL_W - 264F, 28F, 0F, 0F));
        card.addView(field, at(COL_W - 264F, 28F, 232F, 6F));

        Runnable begin = () -> {
            UiSounds.click();
            value.setText("...");
            com.coint.ui.client.KeyCapture.beginCombo((capturedKey, mods) -> {
                onCaptured.accept(capturedKey, mods);
                post(SettingsTabView.this::rebuildScreen);
            });
        };

        Runnable update = () -> post(() -> value.setText(
                com.coint.ui.client.KeyCapture.isComboPending() ? "..." : valueText.get()));
        com.coint.ui.client.KeyCapture.addListener(update);
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) { }

            @Override
            public void onViewDetachedFromWindow(View v) {
                com.coint.ui.client.KeyCapture.removeListener(update);
            }
        });

        card.setOnClickListener(v -> begin.run());
        field.setOnClickListener(v -> begin.run());
        value.setOnClickListener(v -> begin.run());
        label.setOnClickListener(v -> begin.run());
    }

    /** Label on the left, SeekBar plus a live "123%" readout on the right. */
    private void sliderRow(AbsoluteLayout parent, float x, float top, String key, int min, int max,
                           int value, String suffix, IntConsumer onApply) {
        sliderRow(parent, x, top, key, min, max, value, suffix, onApply, null);
    }

    /** Live preview callback (optional) fires while dragging, before the value is committed. */
    private void sliderRow(AbsoluteLayout parent, float x, float top, String key, int min, int max,
                           int value, String suffix, IntConsumer onApply, IntConsumer onLive) {
        AbsoluteLayout card = rowCard(parent, x, top, COL_W);
        addText(card, L10n.tr(key), 17F, MuiUi.alumniBold(), WHITE,
                d(16), d(0), d(COL_W - 260F), d(ROW_H), Gravity.START);

        TextView readout = MuiUi.text(getContext(), value + suffix, 15F * s, CYAN,
                MuiUi.alumniBold());
        readout.setGravity(Gravity.CENTER);
        card.addView(readout, at(64F, 24F, COL_W - 84F, 8F));

        icyllis.modernui.widget.SeekBar bar = new icyllis.modernui.widget.SeekBar(getContext());
        // brand palette: cyan fill, navy track, white knob
        bar.setProgressTintList(icyllis.modernui.util.ColorStateList.valueOf(CYAN));
        bar.setProgressBackgroundTintList(icyllis.modernui.util.ColorStateList.valueOf(0xFF14254A));
        bar.setThumbTintList(icyllis.modernui.util.ColorStateList.valueOf(0xFFFFFFFF));
        bar.setMax(Math.max(1, max - min));
        bar.setProgress(Math.max(0, Math.min(max - min, value - min)));
        final int[] applied = {value};
        java.util.function.IntConsumer commit = pct -> {
            if (pct == applied[0]) return;
            applied[0] = pct;
            onApply.accept(pct);
        };
        bar.setOnSeekBarChangeListener(new icyllis.modernui.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(icyllis.modernui.widget.SeekBar seekBar, int progress,
                                          boolean fromUser) {
                readout.setText((min + progress) + suffix);
                if (fromUser && onLive != null) onLive.accept(min + progress);
            }

            @Override
            public void onStopTrackingTouch(icyllis.modernui.widget.SeekBar seekBar) {
                commit.accept(min + seekBar.getProgress());
            }
        });
        // backup: some widget builds swallow the stop callback, so commit on touch-up too
        bar.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_UP
                    || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                v.post(() -> commit.accept(min + bar.getProgress()));
            }
            return false;
        });
        card.addView(bar, at(160F, 22F, COL_W - 256F, 9F));
    }

    private AbsoluteLayout rowCard(AbsoluteLayout parent, float x, float top, float width) {
        return rowCard(parent, x, top, width, ROW_H);
    }

    private AbsoluteLayout rowCard(AbsoluteLayout parent, float x, float top, float width, float height) {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0A1A33, 0xFF061020});
        bg.setCornerRadius(d(12));
        bg.setStroke(Math.max(1, d(1)), CARD_EDGE);
        card.setBackground(bg);
        parent.addView(card, at(width, height, x, top));
        return card;
    }

    private AbsoluteLayout pill(String label, int color, float w) {
        AbsoluteLayout box = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(12));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        box.setBackground(bg);
        addText(box, label, 17F, MuiUi.alumniBold(), color,
                d(0), d(0), d(w), d(40), Gravity.CENTER);
        return box;
    }

    private String languageLabel() {
        return switch (ClientPrefs.language()) {
            case "ru_ru" -> L10n.tr("coint_ui.settings.lang.ru");
            case "en_us" -> L10n.tr("coint_ui.settings.lang.en");
            default -> L10n.tr("coint_ui.settings.lang.auto");
        };
    }

    /* --------------------------------------------------------------- toggle */

    private final class Switch extends AbsoluteLayout {
        private final View track = new View(getContext());
        private final View knob = new View(getContext());
        private boolean checked;
        private final Consumer<Boolean> listener;

        Switch(boolean checked, Consumer<Boolean> listener) {
            super(SettingsTabView.this.getContext());
            this.checked = checked;
            this.listener = listener;
            addView(track, at(52F, 26F, 0F, 0F));
            addView(knob, at(20F, 20F, 3F, 3F));
            setOnClickListener(v -> flip());
            apply();
        }

        void flip() {
            checked = !checked;
            apply();
            UiSounds.click();
            listener.accept(checked);
        }

        private void apply() {
            int alpha = Math.round(255F * Math.min(1F,
                    ClientPrefs.menuOpacity() + 0.25F));
            GradientDrawable trackBg = MuiUi.solid(checked ? GREEN : 0xFF22304A, d(13));
            trackBg.setAlpha(alpha);
            track.setBackground(trackBg);
            GradientDrawable knobBg = MuiUi.solid(checked ? 0xFF0B2B1D : 0xFF8FA4C8, d(10));
            knobBg.setAlpha(alpha);
            knob.setBackground(knobBg);
            AbsoluteLayout.LayoutParams lp = (AbsoluteLayout.LayoutParams) knob.getLayoutParams();
            lp.x = d(checked ? 29F : 3F);
            knob.setLayoutParams(lp);
            invalidate();
        }
    }

    /* -------------------------------------------------------------- helpers */

    private void addText(AbsoluteLayout parent, String value, float fontPx,
                         icyllis.modernui.text.Typeface face, int color,
                         int x, int y, int w, int h, int gravity) {
        TextView tv = MuiUi.text(getContext(), value, Math.max(1F, fontPx * s), color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, w);
        parent.addView(tv, new AbsoluteLayout.LayoutParams(w, h, x, y));
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }
}
