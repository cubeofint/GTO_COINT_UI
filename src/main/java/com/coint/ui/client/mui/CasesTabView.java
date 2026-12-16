package com.coint.ui.client.mui;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.client.ClientCases;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.CaseNetwork;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Cases tab: digital cases owned by the player, with counts and an open button. */
public final class CasesTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int CYAN = 0xFF62D7FF;

    private static final float CARD_W = 200F;
    private static final float CARD_H = 400F;
    private static final float GAP_X = 16F;
    private static final float GAP_Y = 16F;

    /** Per-card animation state driven by one shared ValueAnimator. */
    private static final class CardFx {
        final View card;
        final ImageView art;
        final View glow;
        final View aura;
        final View gradePill;
        final List<View> sparkles;
        final View halo;
        final List<View> haloSparkles;
        final boolean armed;
        final float phase;
        final float glowBase;
        final float glowAmp;
        final float bobAmp;
        final TesseractView tesseract;
        float hover;
        float hoverNow;
        boolean lifted;

        CardFx(View card, ImageView art, View glow, View aura, View gradePill,
               List<View> sparkles, View halo, List<View> haloSparkles, boolean armed,
               float phase, float glowBase, float glowAmp, float bobAmp, TesseractView tesseract) {
            this.card = card;
            this.art = art;
            this.glow = glow;
            this.aura = aura;
            this.gradePill = gradePill;
            this.sparkles = sparkles;
            this.halo = halo;
            this.haloSparkles = haloSparkles;
            this.armed = armed;
            this.phase = phase;
            this.glowBase = glowBase;
            this.glowAmp = glowAmp;
            this.bobAmp = bobAmp;
            this.tesseract = tesseract;
        }
    }

    private final List<CardFx> cardsFx = new ArrayList<>();
    private ValueAnimator fxAnim;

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
        startFx();
    }

    @Override
    protected void onDetachedFromWindow() {
        ClientCases.removeListener(refresh);
        stopFx();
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
        cardsFx.clear();
        List<CaseDefinition> cases = CaseCatalog.visible();
        if (cases.isEmpty()) {
            addText(this, "Кейсы не загружены.", 18F, MuiUi.alumni(), MUTED,
                    d(0), d(90), d(600), d(30), Gravity.START);
            return;
        }

        // Five cards per row; extra cases go to new rows inside a vertical scroll.
        final int cols = 5;
        final float areaW = 1086F;
        final float areaH = 408F;
        // The first row lifts on hover (translationY -6); keep a small inset so the
        // ScrollView viewport does not clip the top of the hovered card.
        final float topPad = 14F;
        int rows = (cases.size() + cols - 1) / cols;
        float gridH = topPad + rows * CARD_H + Math.max(0, rows - 1) * GAP_Y;

        ScrollView scroll = new ScrollView(getContext());
        scroll.setVerticalScrollBarEnabled(false);
        AbsoluteLayout grid = new AbsoluteLayout(getContext());
        scroll.addView(grid, new ViewGroup.LayoutParams(d(areaW), d(gridH)));

        for (int i = 0; i < cases.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            float x = col * (CARD_W + GAP_X);
            float y = topPad + row * (CARD_H + GAP_Y);
            View card = card(cases.get(i), i);
            grid.addView(card, at(CARD_W, CARD_H, x, y));
            MuiAnim.staggerIn(card, i, d(10F));
        }
        addView(scroll, at(areaW, areaH, 0F, 82F));
    }

    private View card(CaseDefinition def, int index) {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        int grade = CaseCatalog.gradeColor(def.grade);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{blend(grade, 0xFF0A1626, 0.88F), blend(grade, 0xFF04070D, 0.94F)});
        bg.setCornerRadius(d(16));
        bg.setStroke(Math.max(1, d(1)), (0x99 << 24) | (grade & 0xFFFFFF));
        card.setBackground(bg);

        // Thin grade-coloured accent on top, fading out towards the corners.
        GradientDrawable accentBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{withAlpha(grade, 0x00), withAlpha(grade, 0xFF), withAlpha(grade, 0x00)});
        accentBg.setCornerRadius(d(2));
        View accent = new View(getContext());
        accent.setBackground(accentBg);
        accent.setAlpha(0.8F);
        card.addView(accent, at(130F, 3F, 35F, 2F));

        int rank = switch (def.grade == null ? "" : def.grade.toLowerCase(Locale.ROOT)) {
            case "mystical" -> 5;
            case "legendary" -> 4;
            case "epic" -> 3;
            case "rare" -> 2;
            case "uncommon" -> 1;
            default -> 0;
        };

        // Rarity aura: layered inner strokes instead of a flat border.
        AbsoluteLayout aura = new AbsoluteLayout(getContext());
        int[][] rings = rank >= 5 ? new int[][]{{12, 0x2A}, {8, 0x55}, {4, 0x9C}, {2, 0xE0}}
                : rank == 4 ? new int[][]{{10, 0x24}, {6, 0x4A}, {2, 0x92}}
                : rank == 3 ? new int[][]{{8, 0x1E}, {4, 0x44}}
                : rank == 2 ? new int[][]{{6, 0x1A}, {3, 0x3A}}
                : new int[][]{{6, 0x14}};
        for (int[] ring : rings) {
            aura.addView(ring(grade, ring[0], ring[1]), at(CARD_W - 2F, CARD_H - 2F, 1F, 1F));
        }
        card.addView(aura, at(CARD_W, CARD_H, 0F, 0F));

        // Soft light pool behind the case art; fades upwards so there is no hard edge.
        GradientDrawable glowBg = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{withAlpha(grade, 0x3C), withAlpha(grade, 0x12), 0x00000000});
        glowBg.setCornerRadius(d(48));
        View glow = new View(getContext());
        glow.setBackground(glowBg);
        card.addView(glow, at(176F, 150F, 12F, 4F));

        // Hover-only tesseract behind the case cube: palette, speed and extras follow card rarity.
        TesseractView tesseract = new TesseractView(getContext());
        tesseract.setGrade(def.grade);
        tesseract.setAlpha(0F);
        card.addView(tesseract, at(176F, 156F, 12F, 0F));

        ImageView icon = new ImageView(getContext());
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ImageDrawable art = caseArt(CaseCatalog.artFile(def));
        if (art != null) {
            icon.setImageDrawable(art);
        } else {
            ItemIcons.apply(icon, CaseCatalog.icon(def));
        }
        card.addView(icon, at(124F, 134F, 38F, 10F));

        // Twinkling diamond sparks around the art on the higher grades.
        List<View> sparkles = new ArrayList<>();
        if (rank >= 3) {
            float[][] spots = {{20F, 44F}, {166F, 66F}, {24F, 118F}, {158F, 124F}};
            for (float[] spot : spots) {
                View spark = new View(getContext());
                spark.setBackground(MuiUi.solid(withAlpha(grade, 0xFF), d(1)));
                spark.setRotation(45F);
                card.addView(spark, at(7F, 7F, spot[0], spot[1]));
                sparkles.add(spark);
            }
        }

        addText(card, def.name, 17F, MuiUi.alumniBold(), WHITE,
                8F, 146F, 184F, 24F, Gravity.CENTER);
        GradientDrawable pillBg = MuiUi.solid(withAlpha(grade, 0x1E), d(9));
        pillBg.setStroke(Math.max(1, d(1)), withAlpha(grade, 0x70));
        View gradePill = new View(getContext());
        gradePill.setBackground(pillBg);
        card.addView(gradePill, at(96F, 20F, 52F, 171F));
        addText(card, CaseCatalog.gradeLabel(def.grade), 11.5F, MuiUi.alumniBold(),
                CaseCatalog.gradeColor(def.grade), 8F, 174F, 184F, 16F, Gravity.CENTER);

        int count = ClientCases.count(def.id);
        addText(card, count > 0 ? "×" + count : "0", 27F, MuiUi.alumniBold(),
                count > 0 ? GOLD : MUTED, 8F, 196F, 184F, 32F, Gravity.CENTER);
        addText(card, "шт.", 11F, MuiUi.alumni(), MUTED,
                8F, 230F, 184F, 14F, Gravity.CENTER);

        // Guarantee progress: N / 10 opens without a legendary. Bigger, readable row.
        int pity = ClientCases.pity(def.id);
        int limit = com.coint.ui.cases.CaseService.GUARANTEE_OPENS;
        boolean guarantee = CaseCatalog.hasLegendary(def);
        boolean armed = guarantee && pity >= limit - 1;
        addText(card, "Гарант", 12F, MuiUi.alumniBold(), 0xFFB7C8E6,
                16F, 270F, 100F, 16F, Gravity.START);
        String guaranteeText = guarantee
                ? (armed ? limit : Math.min(pity, limit)) + "/" + limit : "—";
        addText(card, guaranteeText, 13F, MuiUi.alumniBold(),
                guarantee ? (armed ? GOLD : CYAN) : MUTED, 100F, 270F, 84F, 16F, Gravity.END);

        AbsoluteLayout bar = new AbsoluteLayout(getContext());
        View track = new View(getContext());
        GradientDrawable trackBg = MuiUi.solid(0xFF14233D, d(4));
        track.setBackground(trackBg);
        bar.addView(track, at(168F, 8F, 0F, 0F));
        float seg = 15F;
        float gap = 2F;
        for (int i = 0; i < limit; i++) {
            View dot = new View(getContext());
            dot.setBackground(MuiUi.solid(guarantee && i < (armed ? limit : pity)
                    ? 0xFFFFD166 : 0xFF1B3050, d(3)));
            bar.addView(dot, at(seg, 8F, i * (seg + gap), 0F));
        }
        card.addView(bar, at(168F, 8F, 16F, 290F));

        boolean canOpen = count > 0;
        AbsoluteLayout open = button(canOpen ? "Открыть" : "Нет кейсов",
                canOpen ? (armed ? 0xFFB98A2E : 0xFF175CFF) : 0xFF14233D, canOpen);
        open.setOnClickListener(v -> {
            if (!canOpen) return;
            UiSounds.click();
            ClientCases.clearResult();
            MuiDashboard.openCase(def.id);
        });
        card.addView(open, at(168F, 40F, 16F, 310F));

        TextView buy = MuiUi.text(getContext(), "Купить на сайте", 11F * s, CYAN, MuiUi.alumniBold());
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
        card.addView(buy, at(168F, 26F, 16F, 358F));

        // Guarantee armed: golden halo rings + orbiting sparks over the card.
        View goldHalo = null;
        List<View> goldSparks = new ArrayList<>();
        if (armed) {
            AbsoluteLayout halo = new AbsoluteLayout(getContext());
            int[][] goldRings = {{18, 0x1A}, {11, 0x38}, {6, 0x70}, {2, 0xC0}};
            for (int[] spec : goldRings) {
                halo.addView(ring(0xFFFFD166, spec[0], spec[1]),
                        at(CARD_W - 8F, CARD_H - 8F, 4F, 4F));
            }
            float[][] spots = {
                    {6F, 26F}, {CARD_W - 14F, 54F}, {4F, CARD_H - 78F},
                    {CARD_W - 16F, CARD_H - 52F}, {CARD_W / 2F - 3F, 8F},
                    {CARD_W / 2F - 3F, CARD_H - 14F}
            };
            for (float[] spot : spots) {
                View spark = new View(getContext());
                spark.setBackground(MuiUi.solid(0xFFFFD166, d(2)));
                spark.setRotation(45F);
                halo.addView(spark, at(7F, 7F, spot[0], spot[1]));
                goldSparks.add(spark);
            }
            card.addView(halo, at(CARD_W, CARD_H, 0F, 0F));
            goldHalo = halo;
        }

        float glowBase = rank >= 4 ? 0.55F : rank == 3 ? 0.62F : rank == 2 ? 0.72F : 0.85F;
        float glowAmp = rank >= 4 ? 0.45F : rank == 3 ? 0.38F : rank == 2 ? 0.28F : 0.15F;
        CardFx fx = new CardFx(card, icon, glow, aura, gradePill, sparkles, goldHalo, goldSparks,
                armed, index * 0.9F, glowBase, glowAmp, rank >= 3 ? 3F : 2F, tesseract);
        cardsFx.add(fx);

        // Clicking the card (not the buttons) opens the loot preview; with 0 cases the
        // spin button stays disabled, so the contents are still inspectable.
        card.setOnClickListener(v -> {
            UiSounds.click();
            ClientCases.clearResult();
            MuiDashboard.openCase(def.id);
        });
        card.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            GradientDrawable hover = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{blend(grade, 0xFF0E1C30, in ? 0.80F : 0.88F),
                            blend(grade, 0xFF04070D, 0.92F)});
            hover.setCornerRadius(d(16));
            hover.setStroke(Math.max(1, d(in ? 2 : 1)),
                    ((in ? 0xFF : 0x99) << 24) | (grade & 0xFFFFFF));
            v.setBackground(hover);
            accent.setAlpha(in ? 1F : 0.8F);
            fx.hover = in ? 1F : 0F;   // the shared animator eases the lift
            return false;
        });
        return card;
    }

    private View ring(int color, float width, int alpha) {
        GradientDrawable bg = MuiUi.solid(0x00000000, d(16));
        bg.setStroke(Math.max(1, d(width)), withAlpha(color, alpha));
        View view = new View(getContext());
        view.setBackground(bg);
        return view;
    }

    /** Single animator for the whole row: glow breathing, art bob, sparks, smooth hover lift. */
    private void startFx() {
        stopFx();
        if (cardsFx.isEmpty()) return;
        fxAnim = ValueAnimator.ofFloat(0F, (float) (Math.PI * 2D));
        fxAnim.setDuration(2800L);
        fxAnim.setRepeatCount(ValueAnimator.INFINITE);
        fxAnim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            for (CardFx f : cardsFx) {
                float wave = 0.5F + 0.5F * (float) Math.sin(p + f.phase);

                // Frame-rate independent easing (~220 ms to the target).
                f.hoverNow += (f.hover - f.hoverNow) * 0.16F;
                if (f.hoverNow > 0.003F || f.lifted) {
                    f.card.setTranslationY(-d(6F) * f.hoverNow);
                    f.lifted = f.hoverNow > 0.003F;
                }

                float glowBoost = f.hoverNow * 0.28F;
                if (f.armed) {
                    // Guarantee armed: heartbeat frame, golden halo and orbiting sparks.
                    float pulse = 0.5F + 0.5F * (float) Math.sin(p * 2.2F + f.phase);
                    f.glow.setAlpha(Math.min(1F, f.glowBase + 0.5F * pulse + glowBoost));
                    f.aura.setAlpha(0.35F + 0.65F * pulse + f.hoverNow * 0.22F);
                    float beat = 1F + 0.025F * pulse;
                    f.card.setScaleX(beat);
                    f.card.setScaleY(beat);
                    if (f.halo != null) f.halo.setAlpha(0.35F + 0.65F * pulse);
                    for (int i = 0; i < f.haloSparkles.size(); i++) {
                        View spark = f.haloSparkles.get(i);
                        float tw = 0.5F + 0.5F * (float) Math.sin(p * 2.6F + i * 1.7F);
                        spark.setAlpha(0.15F + 0.85F * tw);
                        spark.setRotation(45F + 90F * (float) Math.sin(p * 0.7F + i));
                        float ss = 0.8F + 0.6F * tw;
                        spark.setScaleX(ss);
                        spark.setScaleY(ss);
                    }
                } else {
                    f.card.setScaleX(1F);
                    f.card.setScaleY(1F);
                    f.glow.setAlpha(Math.min(1F, f.glowBase + f.glowAmp * wave + glowBoost));
                    f.aura.setAlpha(Math.min(1F, 0.5F + 0.5F * wave + f.hoverNow * 0.22F));
                }
                f.gradePill.setAlpha(0.9F + 0.1F * f.hoverNow);

                float bob = (float) Math.sin(p + f.phase * 1.3F);
                f.art.setTranslationY(bob * d(f.bobAmp));
                float scale = 1F + 0.012F * wave + 0.05F * f.hoverNow;
                f.art.setScaleX(scale);
                f.art.setScaleY(scale);

                // Hover reveal: neon tesseract rotates behind the cube, tinted by case rarity.
                if (f.tesseract != null) {
                    float tesseractAlpha = Math.min(1F, f.hoverNow * 1.15F);
                    f.tesseract.setAlpha(tesseractAlpha);
                    float ts = 0.92F + 0.08F * f.hoverNow;
                    f.tesseract.setScaleX(ts);
                    f.tesseract.setScaleY(ts);
                }

                for (int i = 0; i < f.sparkles.size(); i++) {
                    View spark = f.sparkles.get(i);
                    float tw = 0.5F + 0.5F * (float) Math.sin(p * 1.6F + i * 1.9F + f.phase);
                    spark.setAlpha(0.15F + 0.85F * tw);
                    float ss = 0.7F + 0.5F * tw;
                    spark.setScaleX(ss);
                    spark.setScaleY(ss);
                }
            }
        });
        fxAnim.start();
    }

    private void stopFx() {
        if (fxAnim != null) {
            fxAnim.cancel();
            fxAnim = null;
        }
    }

    private static int withAlpha(int color, int alpha) {
        return ((alpha & 255) << 24) | (color & 0xFFFFFF);
    }

    private static int blend(int color, int target, float t) {
        t = Math.max(0F, Math.min(1F, t));
        int a = Math.round(((color >>> 24) & 255) + (((target >>> 24) & 255) - ((color >>> 24) & 255)) * t);
        int r = Math.round(((color >> 16) & 255) + (((target >> 16) & 255) - ((color >> 16) & 255)) * t);
        int g = Math.round(((color >> 8) & 255) + (((target >> 8) & 255) - ((color >> 8) & 255)) * t);
        int b = Math.round((color & 255) + ((target & 255) - (color & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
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
        button.addView(text, at(168F, 40F, 0F, 0F));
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
