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
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin metrics screen ({@code /coint metrics}): battle-pass premium purchases and
 * bought/opened cases. Same artboard tokens as the rest of the ModernUI menu;
 * fonts go through {@link MuiUi#text} so the user font settings apply.
 */
public final class MetricsFragment extends Fragment {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int GOLD = 0xFFFFD166;

    private static final float PANEL_W = 1120F;
    private static final float PANEL_H = 720F;
    private static final float ROW_H = 48F;

    private record Row(String name, int premium, int bought, int opened) {
    }

    private final int premium;
    private final int bought;
    private final int opened;
    private final List<Row> rows = new ArrayList<>();

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;

    public MetricsFragment(String json) {
        int tPremium = 0;
        int tBought = 0;
        int tOpened = 0;
        try {
            JsonObject rootObj = JsonParser.parseString(json).getAsJsonObject();
            tPremium = rootObj.has("premium") ? rootObj.get("premium").getAsInt() : 0;
            tBought = rootObj.has("bought") ? rootObj.get("bought").getAsInt() : 0;
            tOpened = rootObj.has("opened") ? rootObj.get("opened").getAsInt() : 0;
            if (rootObj.has("players")) {
                JsonArray array = rootObj.getAsJsonArray("players");
                for (JsonElement element : array) {
                    if (!element.isJsonObject()) continue;
                    JsonObject p = element.getAsJsonObject();
                    rows.add(new Row(
                            p.has("name") ? p.get("name").getAsString() : "?",
                            p.has("premium") ? p.get("premium").getAsInt() : 0,
                            p.has("bought") ? p.get("bought").getAsInt() : 0,
                            p.has("opened") ? p.get("opened").getAsInt() : 0));
                }
            }
        } catch (Throwable ignored) {
            // malformed payload: show the empty state
        }
        this.premium = tPremium;
        this.bought = tBought;
        this.opened = tOpened;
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
        addText(panel, "Покупки батл-пасса и движение кейсов", 14F, MuiUi.alumni(), MUTED,
                d(32), d(62), d(700), d(20), Gravity.START);

        AbsoluteLayout close = button("X", 38F, 32F);
        close.setOnClickListener(v -> close());
        panel.addView(close, at(38F, 32F, PANEL_W - 70F, 20F));

        // Summary cards.
        float cardGap = 16F;
        float cardW = (PANEL_W - 64F - cardGap * 2F) / 3F;
        float cardY = 98F;
        float cardH = 96F;
        summary(panel, "ПРЕМИУМ BP", String.valueOf(premium), GOLD, 32F, cardY, cardW, cardH);
        summary(panel, "КЕЙСОВ ПОЛУЧЕНО", String.valueOf(bought), CYAN,
                32F + cardW + cardGap, cardY, cardW, cardH);
        summary(panel, "КЕЙСОВ ОТКРЫТО", String.valueOf(opened), GREEN,
                32F + (cardW + cardGap) * 2F, cardY, cardW, cardH);

        // Table header.
        float headY = 212F;
        float listW = PANEL_W - 64F;
        addText(panel, "ИГРОК", 12F, MuiUi.alumniBold(), MUTED,
                d(52), d(headY), d(360), d(18), Gravity.START);
        addText(panel, "ПОЛУЧИЛ КЕЙСОВ", 12F, MuiUi.alumniBold(), MUTED,
                d(560), d(headY), d(220), d(18), Gravity.START);
        addText(panel, "ОТКРЫЛ КЕЙСОВ", 12F, MuiUi.alumniBold(), MUTED,
                d(820), d(headY), d(220), d(18), Gravity.START);
        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(0x331C3768, 0F));
        panel.addView(divider, at(listW, 1F, 32F, headY + 22F));

        float listTop = 246F;
        float listH = PANEL_H - listTop - 26F;
        if (rows.isEmpty()) {
            addText(panel, "НЕТ ДАННЫХ", 20F, MuiUi.alumni(), MUTED,
                    d(32), d(listTop + 60F), d(listW), d(30), Gravity.CENTER);
            return;
        }

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        AbsoluteLayout list = new AbsoluteLayout(ctx);
        float contentH = Math.max(listH, rows.size() * ROW_H + 4F);
        scroll.addView(list, new FrameLayout.LayoutParams(d(listW), d(contentH)));

        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            final int index = i;
            AbsoluteLayout line = new AbsoluteLayout(ctx);
            GradientDrawable lb = MuiUi.solid(index % 2 == 0 ? 0x220A172B : 0x110A172B, d(10));
            line.setBackground(lb);
            line.setClickable(true);
            line.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(MuiUi.solid(in ? 0x442168FF
                        : (index % 2 == 0 ? 0x220A172B : 0x110A172B), d(10)));
                return false;
            });
            addText(line, row.name(), 20F, MuiUi.alumniBold(), WHITE,
                    d(20), d(0), d(360), d(40), Gravity.START);
            if (row.premium() > 0) {
                addText(line, "★", 16F, MuiUi.alumniBold(), GOLD,
                        d(470), d(0), d(30), d(40), Gravity.CENTER);
            }
            addText(line, String.valueOf(row.bought()), 20F, MuiUi.alumniBold(), CYAN,
                    d(560), d(0), d(220), d(40), Gravity.START);
            addText(line, String.valueOf(row.opened()), 20F, MuiUi.alumniBold(), GREEN,
                    d(820), d(0), d(220), d(40), Gravity.START);
            list.addView(line, at(listW, ROW_H - 6F, 0F, i * ROW_H));
        }
        panel.addView(scroll, at(listW, listH, 32F, listTop));
    }

    private void summary(AbsoluteLayout panel, String label, String value, int accent,
                         float x, float y, float w, float h) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(0xFF0E1C36, 0xFF081324, d(14));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        card.setBackground(bg);
        View bar = new View(ctx);
        bar.setBackground(MuiUi.solid(accent, d(3)));
        card.addView(bar, at(4F, h - 28F, 0F, 14F));
        addText(card, label, 12F, MuiUi.alumniBold(), MUTED,
                d(22), d(14), d(w - 36F), d(18), Gravity.START);
        addText(card, value, 36F, MuiUi.alumniBold(), accent,
                d(22), d(38), d(w - 36F), d(44), Gravity.START);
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
