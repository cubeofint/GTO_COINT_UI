package com.coint.ui.client.mui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Admin metrics screen ({@code /coint metrics}): battle-pass premium purchases, bought/received/
 * opened cases (per player and per case type) and each player's battle-pass level.
 * Same artboard tokens as the rest of the ModernUI menu; fonts go through {@link MuiUi#text}.
 */
public final class MetricsFragment extends Fragment {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int GOLD = 0xFFFFD166;
    private static final int VIOLET = 0xFFB07CFF;

    private static final float PANEL_W = 1120F;
    private static final float PANEL_H = 720F;

    // Left table: players. Offsets are relative to the table's left edge (design px).
    private static final float P_NAME = 16F;
    private static final float P_STAR = 226F;
    private static final float P_LEVEL = 254F;
    private static final float P_BOUGHT = 330F;
    private static final float P_RECEIVED = 434F;
    private static final float P_OPENED = 538F;

    // Right table: per-case breakdown.
    private static final float C_NAME = 12F;
    private static final float C_PURCHASED = 174F;
    private static final float C_RECEIVED = 244F;
    private static final float C_OPENED = 316F;

    private record PlayerRow(String name, int premium, boolean premiumActive, int level, int xp,
                             int maxLevel, int purchased, int received, int opened) {
    }

    private record CaseRow(String id, String name, String grade,
                           int purchased, int received, int opened) {
    }

    private final int premium;
    private final int received;
    private final int purchased;
    private final int opened;
    private final int maxLevel;
    private final double avgLevel;
    private final List<PlayerRow> players = new ArrayList<>();
    private final List<CaseRow> cases = new ArrayList<>();

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;

    public MetricsFragment(String json) {
        int tPremium = 0;
        int tReceived = 0;
        int tPurchased = 0;
        int tOpened = 0;
        int tMaxLevel = 0;
        double tAvgLevel = 0.0D;
        try {
            JsonObject rootObj = JsonParser.parseString(json).getAsJsonObject();
            tPremium = intOf(rootObj, "premium", 0);
            tReceived = intOf(rootObj, "bought", 0);
            tPurchased = intOf(rootObj, "purchased", 0);
            tOpened = intOf(rootObj, "opened", 0);
            tMaxLevel = intOf(rootObj, "maxLevel", 0);
            if (rootObj.has("avgLevel")) {
                try {
                    tAvgLevel = rootObj.get("avgLevel").getAsDouble();
                } catch (Throwable ignored) {
                }
            }
            if (rootObj.has("caseStats")) {
                JsonArray array = rootObj.getAsJsonArray("caseStats");
                for (JsonElement element : array) {
                    if (!element.isJsonObject()) continue;
                    JsonObject c = element.getAsJsonObject();
                    cases.add(new CaseRow(
                            c.has("id") ? c.get("id").getAsString() : "",
                            c.has("name") ? c.get("name").getAsString() : "?",
                            c.has("grade") ? c.get("grade").getAsString() : "",
                            intOf(c, "purchased", 0),
                            intOf(c, "received", 0),
                            intOf(c, "opened", 0)));
                }
            }
            if (rootObj.has("players")) {
                JsonArray array = rootObj.getAsJsonArray("players");
                for (JsonElement element : array) {
                    if (!element.isJsonObject()) continue;
                    JsonObject p = element.getAsJsonObject();
                    int pPremium = intOf(p, "premium", 0);
                    boolean pActive = pPremium > 0
                            || (p.has("premiumActive") && p.get("premiumActive").getAsBoolean());
                    players.add(new PlayerRow(
                            p.has("name") ? p.get("name").getAsString() : "?",
                            pPremium,
                            pActive,
                            intOf(p, "bpLevel", 0),
                            intOf(p, "bpXp", 0),
                            intOf(p, "bpMax", tMaxLevel),
                            intOf(p, "purchased", 0),
                            intOf(p, "bought", 0),
                            intOf(p, "opened", 0)));
                }
            }
        } catch (Throwable ignored) {
            // malformed payload: show the empty state
        }
        this.premium = tPremium;
        this.received = tReceived;
        this.purchased = tPurchased;
        this.opened = tOpened;
        this.maxLevel = Math.max(tMaxLevel, 1);
        this.avgLevel = tAvgLevel;
    }

    private static int intOf(JsonObject obj, String key, int fallback) {
        try {
            return obj.has(key) ? obj.get(key).getAsInt() : fallback;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    private void rebuild() {
        if (root == null || ctx == null) return;
        root.removeAllViews();
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels;
        int vh = dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        this.s = Math.min(vw * 0.94F / PANEL_W, vh * 0.90F / PANEL_H);
        if (s <= 0F) s = 1F;

        root.setBackground(MuiUi.solid(0xB803070C, 0F));
        root.setOnClickListener(v -> close());

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        panel.setClickable(true);
        panel.setOnClickListener(v -> { });
        GradientDrawable bg = MuiUi.gradient(0xFF0C1830, 0xFF060B16, d(22));
        bg.setStroke(Math.max(1, d(2)), 0xFF2F6BD8);
        panel.setBackground(bg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        lp.gravity = Gravity.CENTER;
        root.addView(panel, lp);

        addText(panel, "МЕТРИКИ", 34F, MuiUi.alumniBold(), CYAN,
                d(32), d(18), d(600), d(46), Gravity.START);
        addText(panel, "Батл-пасс, покупки кейсов и уровни игроков", 13F, MuiUi.alumni(), MUTED,
                d(32), d(62), d(760), d(20), Gravity.START);

        AbsoluteLayout close = button("X", 38F, 32F);
        close.setOnClickListener(v -> close());
        panel.addView(close, at(38F, 32F, PANEL_W - 70F, 20F));

        // Summary cards.
        float cardGap = 12F;
        float cardW = (PANEL_W - 64F - cardGap * 4F) / 5F;
        float cardY = 92F;
        float cardH = 82F;
        summary(panel, "ПРЕМИУМ BP", String.valueOf(premium), GOLD,
                32F, cardY, cardW, cardH);
        summary(panel, "КУПЛЕНО КЕЙСОВ", String.valueOf(purchased), VIOLET,
                32F + (cardW + cardGap), cardY, cardW, cardH);
        summary(panel, "ПОЛУЧЕНО КЕЙСОВ", String.valueOf(received), CYAN,
                32F + (cardW + cardGap) * 2F, cardY, cardW, cardH);
        summary(panel, "ОТКРЫТО КЕЙСОВ", String.valueOf(opened), GREEN,
                32F + (cardW + cardGap) * 3F, cardY, cardW, cardH);
        String avgValue = avgLevel > 0D ? String.format(Locale.ROOT, "%.1f", avgLevel) : "—";
        summary(panel, "СРЕДНИЙ УР. БП", avgValue, 0xFFD6F4FF,
                32F + (cardW + cardGap) * 4F, cardY, cardW, cardH);

        float headY = 198F;
        float leftX = 32F;
        float leftW = 646F;
        float rightX = 696F;
        float rightW = PANEL_W - 32F - rightX;
        float listTop = 224F;
        float listH = PANEL_H - listTop - 22F;
        float rowH = 42F;

        // Left table: players (name, premium star, BP level, purchased, received, opened).
        addText(panel, "ИГРОК", 11F, MuiUi.alumniBold(), MUTED,
                d(leftX + P_NAME), d(headY), d(204F), d(18), Gravity.START);
        addText(panel, "УР. БП", 11F, MuiUi.alumniBold(), MUTED,
                d(leftX + P_LEVEL), d(headY), d(72F), d(18), Gravity.START);
        addText(panel, "КУПИЛ", 11F, MuiUi.alumniBold(), VIOLET,
                d(leftX + P_BOUGHT), d(headY), d(98F), d(18), Gravity.START);
        addText(panel, "ПОЛУЧИЛ", 11F, MuiUi.alumniBold(), CYAN,
                d(leftX + P_RECEIVED), d(headY), d(98F), d(18), Gravity.START);
        addText(panel, "ОТКРЫЛ", 11F, MuiUi.alumniBold(), GREEN,
                d(leftX + P_OPENED), d(headY), d(98F), d(18), Gravity.START);

        // Right table: case types (purchased / received / opened).
        addText(panel, "КЕЙС", 11F, MuiUi.alumniBold(), MUTED,
                d(rightX + C_NAME), d(headY), d(160F), d(18), Gravity.START);
        addText(panel, "КУПЛ.", 10.5F, MuiUi.alumniBold(), VIOLET,
                d(rightX + C_PURCHASED), d(headY), d(66F), d(18), Gravity.START);
        addText(panel, "ПОЛУЧ.", 10.5F, MuiUi.alumniBold(), CYAN,
                d(rightX + C_RECEIVED), d(headY), d(68F), d(18), Gravity.START);
        addText(panel, "ОТКР.", 10.5F, MuiUi.alumniBold(), GREEN,
                d(rightX + C_OPENED), d(headY), d(68F), d(18), Gravity.START);

        View dividerLeft = new View(ctx);
        dividerLeft.setBackground(MuiUi.solid(0x331C3768, 0F));
        panel.addView(dividerLeft, at(leftW, 1F, leftX, headY + 22F));
        View dividerRight = new View(ctx);
        dividerRight.setBackground(MuiUi.solid(0x331C3768, 0F));
        panel.addView(dividerRight, at(rightW, 1F, rightX, headY + 22F));

        // Players list.
        if (players.isEmpty()) {
            addText(panel, "НЕТ ДАННЫХ", 18F, MuiUi.alumni(), MUTED,
                    d(leftX), d(listTop + 60F), d(leftW), d(30), Gravity.CENTER);
        } else {
            ScrollView scroll = new ScrollView(ctx);
            scroll.setVerticalScrollBarEnabled(false);
            AbsoluteLayout list = new AbsoluteLayout(ctx);
            float contentH = Math.max(listH, players.size() * rowH + 4F);
            scroll.addView(list, new FrameLayout.LayoutParams(d(leftW), d(contentH)));
            for (int i = 0; i < players.size(); i++) {
                PlayerRow row = players.get(i);
                final int index = i;
                final int baseBg = index % 2 == 0 ? 0x220A172B : 0x110A172B;
                AbsoluteLayout line = new AbsoluteLayout(ctx);
                line.setBackground(MuiUi.solid(baseBg, d(10)));
                line.setClickable(true);
                line.setOnHoverListener((v, event) -> {
                    boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                    v.setBackground(MuiUi.solid(in ? 0x442168FF : baseBg, d(10)));
                    return false;
                });
                addText(line, row.name(), 16F, MuiUi.alumniBold(), WHITE,
                        d(P_NAME), d(0), d(204F), d(rowH - 8F), Gravity.START);
                if (row.premiumActive()) {
                    addText(line, "★", 14F, MuiUi.alumniBold(), GOLD,
                            d(P_STAR), d(0), d(24F), d(rowH - 8F), Gravity.CENTER);
                }
                addText(line, row.level() > 0 ? String.valueOf(row.level()) : "—", 16F,
                        MuiUi.alumniBold(), row.premiumActive() ? GOLD : WHITE,
                        d(P_LEVEL), d(0), d(72F), d(rowH - 8F), Gravity.START);
                addText(line, String.valueOf(row.purchased()), 16F, MuiUi.alumniBold(), VIOLET,
                        d(P_BOUGHT), d(0), d(98F), d(rowH - 8F), Gravity.START);
                addText(line, String.valueOf(row.received()), 16F, MuiUi.alumniBold(), CYAN,
                        d(P_RECEIVED), d(0), d(98F), d(rowH - 8F), Gravity.START);
                addText(line, String.valueOf(row.opened()), 16F, MuiUi.alumniBold(), GREEN,
                        d(P_OPENED), d(0), d(98F), d(rowH - 8F), Gravity.START);
                list.addView(line, at(leftW, rowH - 4F, 0F, i * rowH));
            }
            panel.addView(scroll, at(leftW, listH, leftX, listTop));
        }

        // Per-case list.
        if (cases.isEmpty()) {
            addText(panel, "НЕТ ДАННЫХ", 16F, MuiUi.alumni(), MUTED,
                    d(rightX), d(listTop + 60F), d(rightW), d(30), Gravity.CENTER);
        } else {
            float caseRowH = 40F;
            ScrollView scroll = new ScrollView(ctx);
            scroll.setVerticalScrollBarEnabled(false);
            AbsoluteLayout list = new AbsoluteLayout(ctx);
            float contentH = Math.max(listH, cases.size() * caseRowH + 4F);
            scroll.addView(list, new FrameLayout.LayoutParams(d(rightW), d(contentH)));
            for (int i = 0; i < cases.size(); i++) {
                CaseRow row = cases.get(i);
                final int index = i;
                final int baseBg = index % 2 == 0 ? 0x220A172B : 0x110A172B;
                AbsoluteLayout line = new AbsoluteLayout(ctx);
                line.setBackground(MuiUi.solid(baseBg, d(10)));
                line.setClickable(true);
                line.setOnHoverListener((v, event) -> {
                    boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                    v.setBackground(MuiUi.solid(in ? 0x442168FF : baseBg, d(10)));
                    return false;
                });
                addText(line, row.name(), 13F, MuiUi.alumniBold(), gradeColor(row.grade()),
                        d(C_NAME), d(0), d(158F), d(caseRowH - 8F), Gravity.START);
                addText(line, String.valueOf(row.purchased()), 15F, MuiUi.alumniBold(), VIOLET,
                        d(C_PURCHASED), d(0), d(66F), d(caseRowH - 8F), Gravity.START);
                addText(line, String.valueOf(row.received()), 15F, MuiUi.alumniBold(), CYAN,
                        d(C_RECEIVED), d(0), d(68F), d(caseRowH - 8F), Gravity.START);
                addText(line, String.valueOf(row.opened()), 15F, MuiUi.alumniBold(), GREEN,
                        d(C_OPENED), d(0), d(68F), d(caseRowH - 8F), Gravity.START);
                list.addView(line, at(rightW, caseRowH - 4F, 0F, i * caseRowH));
            }
            panel.addView(scroll, at(rightW, listH, rightX, listTop));
        }
    }

    private static int gradeColor(String grade) {
        if (grade == null) return WHITE;
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "legendary" -> GOLD;
            case "epic" -> VIOLET;
            case "rare" -> CYAN;
            case "uncommon" -> GREEN;
            default -> 0xFFA8BFDF;
        };
    }

    private void summary(AbsoluteLayout panel, String label, String value, int accent,
                         float x, float y, float w, float h) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(0xFF0E1C36, 0xFF081324, d(14));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        card.setBackground(bg);
        View bar = new View(ctx);
        bar.setBackground(MuiUi.solid(accent, d(3)));
        card.addView(bar, at(4F, h - 26F, 0F, 13F));
        addText(card, label, 10.5F, MuiUi.alumniBold(), MUTED,
                d(16), d(10), d(w - 28F), d(16), Gravity.START);
        addText(card, value, 28F, MuiUi.alumniBold(), accent,
                d(16), d(28), d(w - 28F), d(40), Gravity.START);
        panel.addView(card, at(w, h, x, y));
    }

    private AbsoluteLayout button(String label, float w, float h) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(0x3304101F, d(9));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F4A78);
        button.setBackground(bg);
        addText(button, label, 12F, MuiUi.alumniBold(), MUTED, d(0), d(0), d(w), d(h), Gravity.CENTER);
        return button;
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx, Typeface face,
                         int color, int x, int y, int w, int h, int gravity) {
        TextView tv = MuiUi.text(ctx, value, Math.max(1F, fontPx * s), color, face);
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

    private void close() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen != null) mc.setScreen(null);
            mc.mouseHandler.grabMouse();
        });
    }
}
