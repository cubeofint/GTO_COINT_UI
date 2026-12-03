package com.coint.ui.client.mui;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.client.ClientCases;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.CaseNetwork;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cases tab: digital cases owned by the player, with counts and an open button. */
public final class CasesTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int CYAN = 0xFF62D7FF;

    private static final float CARD_W = 340F;
    private static final float CARD_H = 190F;
    private static final float GAP_X = 20F;
    private static final float GAP_Y = 20F;

    private static final Map<String, ImageDrawable> ART = new HashMap<>();

    private final float s;
    private final Runnable refresh = () -> post(this::rebuild);

    public CasesTabView(Context ctx, float scale) {
        super(ctx);
        this.s = scale;
        build();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ClientCases.addListener(refresh);
        rebuild();
    }

    @Override
    protected void onDetachedFromWindow() {
        ClientCases.removeListener(refresh);
        super.onDetachedFromWindow();
    }

    private void build() {
        addText(this, L10n.tr("coint_ui.cases.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(600), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.cases.subtitle"), 17F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(700), d(22), Gravity.START);
        rebuild();
    }

    private void rebuild() {
        // Keep the header, drop only the cards.
        while (getChildCount() > 2) removeViewAt(getChildCount() - 1);
        List<CaseDefinition> cases = CaseCatalog.all();
        if (cases.isEmpty()) {
            addText(this, "Кейсы не загружены.", 18F, MuiUi.alumni(), MUTED,
                    d(0), d(90), d(600), d(30), Gravity.START);
            return;
        }
        for (int i = 0; i < cases.size() && i < 6; i++) {
            float x = (i % 3) * (CARD_W + GAP_X);
            float y = 82F + (i / 3) * (CARD_H + GAP_Y);
            View card = card(cases.get(i), i);
            addView(card, at(CARD_W, CARD_H, x, y));
            MuiAnim.staggerIn(card, i, d(10F));
        }
    }

    private View card(CaseDefinition def, int index) {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.card(d(14), d(1));
        bg.setStroke(Math.max(1, d(1)), (0x88 << 24) | (CaseCatalog.gradeColor(def.grade) & 0xFFFFFF));
        card.setBackground(bg);

        ImageView icon = new ImageView(getContext());
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ImageDrawable art = caseArt(CaseCatalog.artFile(def));
        if (art != null) {
            icon.setImageDrawable(art);
        } else {
            ItemIcons.apply(icon, CaseCatalog.icon(def));
        }
        card.addView(icon, at(76F, 80F, 10F, 8F));

        addText(card, def.name, 17F, MuiUi.alumniBold(), WHITE,
                92F, 14F, 232F, 24F, Gravity.START);
        addText(card, CaseCatalog.gradeLabel(def.grade), 10F, MuiUi.alumniBold(),
                CaseCatalog.gradeColor(def.grade), 92F, 42F, 232F, 16F, Gravity.START);

        int count = ClientCases.count(def.id);
        addText(card, count > 0 ? "×" + count : "0", 24F, MuiUi.alumniBold(),
                count > 0 ? GOLD : MUTED, 16F, 98F, 120F, 30F, Gravity.START);
        addText(card, "шт.", 11F, MuiUi.alumni(), MUTED,
                16F, 126F, 80F, 14F, Gravity.START);

        boolean canOpen = count > 0;
        AbsoluteLayout open = button(canOpen ? "ОТКРЫТЬ" : "НЕТ КЕЙСОВ",
                canOpen ? 0xFF175CFF : 0xFF14233D, canOpen);
        open.setOnClickListener(v -> {
            if (!canOpen) return;
            UiSounds.click();
            ClientCases.clearResult();
            MuiDashboard.openCase(def.id);
        });
        card.addView(open, at(180F, 36F, 16F, 140F));

        TextView buy = MuiUi.text(getContext(), "КУПИТЬ", 10F * s, CYAN, MuiUi.alumniBold());
        buy.setGravity(Gravity.CENTER);
        buy.setBackground(MuiUi.solid(0xFF0A1A33, d(10)));
        buy.setOnClickListener(v -> {
            UiSounds.click();
            String url = ClientPrefs.link("site");
            if (url == null || url.isBlank()) url = "https://cubeofinterest.ru";
            try {
                net.minecraft.Util.getPlatform().openUri(url);
            } catch (Throwable ignored) {
            }
        });
        card.addView(buy, at(118F, 26F, 206F, 145F));

        card.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            GradientDrawable hover = MuiUi.card(d(14), d(1));
            hover.setStroke(Math.max(1, d(in ? 2 : 1)),
                    (in ? 0xCC : 0x88) << 24 | (CaseCatalog.gradeColor(def.grade) & 0xFFFFFF));
            v.setBackground(hover);
            return false;
        });
        return card;
    }

    public static ImageDrawable caseArt(String name) {
        ImageDrawable cached = ART.get(name);
        if (cached != null) return cached;
        String path = "/assets/coint_ui/textures/gui/cases/" + name + ".png";
        try (InputStream in = CasesTabView.class.getResourceAsStream(path)) {
            if (in == null) return null;
            ImageDrawable drawable = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
            ART.put(name, drawable);
            return drawable;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private AbsoluteLayout button(String label, int color, boolean enabled) {
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(color, d(10));
        if (!enabled) bg.setStroke(Math.max(1, d(1)), 0xFF243654);
        button.setBackground(bg);
        TextView text = MuiUi.text(getContext(), label, 13F * s, enabled ? WHITE : MUTED,
                MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        button.addView(text, at(180F, 36F, 0F, 0F));
        if (enabled) {
            button.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(MuiUi.solid(in ? 0xFF1F6BFF : color, d(10)));
                return false;
            });
        }
        return button;
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx,
                         icyllis.modernui.text.Typeface face, int color,
                         float x, float y, float w, float h, int gravity) {
        TextView tv = MuiUi.text(getContext(), value, fontPx * s, color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, d(w));
        parent.addView(tv, at(w, h, x, y));
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }
}
