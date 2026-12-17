package com.coint.ui.client.mui;

import com.coint.ui.client.leaderboard.BoardStyle;
import com.coint.ui.leaderboard.LeaderboardPayload;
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
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.util.Locale;

/** Interactive in-world leaderboard: tabs, hoverable rows, rewards and your own rank. */
public final class LeaderboardFragment extends Fragment {
    private static final float PANEL_W = 1120F;
    private static final float PANEL_H = 720F;

    private final LeaderboardPayload payload;
    private String activeType;
    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private AbsoluteLayout panel;

    public LeaderboardFragment(String json, String type) {
        LeaderboardPayload parsed = null;
        try {
            parsed = LeaderboardPayload.GSON.fromJson(json, LeaderboardPayload.class);
        } catch (Throwable ignored) { }
        this.payload = parsed == null ? new LeaderboardPayload() : parsed;
        this.activeType = type == null ? LeaderboardPayload.COMBINED : type;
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

        int accent = BoardStyle.accent(activeType);
        int accentLight = BoardStyle.accentLight(activeType);
        boolean rewards = BoardStyle.hasRewards(activeType);

        root.setBackground(MuiUi.solid(BoardStyle.alpha(BoardStyle.BG_BOTTOM, 0xB8), 0F));
        root.setOnClickListener(v -> close());

        panel = new AbsoluteLayout(ctx);
        panel.setClickable(true);
        panel.setOnClickListener(v -> { });
        GradientDrawable bg = MuiUi.gradient(
                BoardStyle.mix(BoardStyle.CARD_TOP, accent, 0.10F),
                BoardStyle.BG_BOTTOM, 0F);
        bg.setStroke(Math.max(1, d(2)), BoardStyle.alpha(accent, 0xCC));
        panel.setBackground(bg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        lp.gravity = Gravity.CENTER;
        root.addView(panel, lp);

        LeaderboardPayload.Snapshot snapshot = payload.boards.get(activeType);
        if (snapshot == null) snapshot = payload.boards.get(LeaderboardPayload.COMBINED);
        if (snapshot == null) snapshot = new LeaderboardPayload.Snapshot();

        String title = snapshot.title == null || snapshot.title.isBlank()
                ? BoardStyle.titleFor(activeType) : snapshot.title;
        title = title.toUpperCase(Locale.ROOT);
        addText(panel, title, 34F, MuiUi.alumniBold(), accentLight,
                d(32), d(18), d(780), d(46), Gravity.START);
        addText(panel, BoardStyle.subtitleFor(activeType), 14F,
                MuiUi.alumni(), BoardStyle.MUTED, d(32), d(62), d(820), d(20), Gravity.START);
        addText(panel, "COINT // LIVE", 11F, MuiUi.alumniBold(),
                BoardStyle.alpha(accentLight, 0xCC),
                d(PANEL_W - 226F), d(26), d(150), d(16), Gravity.END);

        View topBar = new View(ctx);
        topBar.setBackground(MuiUi.solid(BoardStyle.alpha(accent, 0xCC), 0F));
        panel.addView(topBar, at(PANEL_W - 64F, 3F, 32F, 12F));

        View headerRule = new View(ctx);
        headerRule.setBackground(MuiUi.solid(BoardStyle.alpha(accent, 0x55), 0F));
        panel.addView(headerRule, at(PANEL_W - 64F, 1F, 32F, 84F));

        AbsoluteLayout close = button("X", 38F, 32F);
        close.setOnClickListener(v -> close());
        panel.addView(close, at(38F, 32F, PANEL_W - 70F, 20F));

        tab(LeaderboardPayload.COMBINED, "ОБЩИЙ", 32F);
        tab(LeaderboardPayload.WEALTH, "БОГАТСТВО", 212F);
        tab(LeaderboardPayload.ONLINE, "ОНЛАЙН", 392F);

        float top = 128F;
        addText(panel, "МЕСТО", 12F, MuiUi.alumniBold(), BoardStyle.MUTED,
                d(44), d(top), d(120), d(18), Gravity.START);
        addText(panel, "ИГРОК", 12F, MuiUi.alumniBold(), BoardStyle.MUTED,
                d(190), d(top), d(420), d(18), Gravity.START);
        addText(panel, BoardStyle.valueHeader(activeType), 12F, MuiUi.alumniBold(), BoardStyle.MUTED,
                d(650), d(top), d(rewards ? 220F : 390F), d(18), Gravity.START);
        if (rewards) {
            addText(panel, "НАГРАДА", 12F, MuiUi.alumniBold(), BoardStyle.MUTED,
                    d(880), d(top), d(180), d(18), Gravity.START);
        }
        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(BoardStyle.alpha(accent, 0x44), 0F));
        panel.addView(divider, at(PANEL_W - 64F, 1F, 32F, 152F));

        String self = Minecraft.getInstance().player == null
                ? "" : Minecraft.getInstance().player.getScoreboardName();
        float y = 162F;
        for (int i = 0; i < snapshot.rows.size() && i < 10; i++) {
            final int rowIndex = i;
            LeaderboardPayload.Row row = snapshot.rows.get(i);
            boolean mine = self.equalsIgnoreCase(row.name);
            AbsoluteLayout line = new AbsoluteLayout(ctx);
            GradientDrawable lb = MuiUi.solid(rowBackground(mine, rowIndex, accent), 0F);
            if (rowIndex < 3) lb.setStroke(Math.max(1, d(1)), BoardStyle.alpha(BoardStyle.GOLD, 0x66));
            if (mine) lb.setStroke(Math.max(1, d(1)), BoardStyle.alpha(accent, 0xAA));
            line.setBackground(lb);
            line.setClickable(true);
            line.setOnHoverListener((v, event) -> {
                boolean inside = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                GradientDrawable hover = MuiUi.solid(
                        hoverBackground(inside, mine, rowIndex, accent), 0F);
                if (rowIndex < 3) hover.setStroke(Math.max(1, d(1)),
                        BoardStyle.alpha(BoardStyle.GOLD, 0x66));
                if (mine) hover.setStroke(Math.max(1, d(1)), BoardStyle.alpha(accent, 0xAA));
                v.setBackground(hover);
                return false;
            });

            View stripe = new View(ctx);
            int stripeColor = rowIndex == 0 ? BoardStyle.GOLD
                    : rowIndex == 1 ? BoardStyle.SILVER
                    : rowIndex == 2 ? BoardStyle.BRONZE
                    : BoardStyle.alpha(accent, 0xAA);
            stripe.setBackground(MuiUi.solid(stripeColor, 0F));
            line.addView(stripe, at(3F, 24F, 0F, 8F));

            addText(line, String.valueOf(row.rank), 24F, MuiUi.alumniBold(),
                    rowIndex == 0 ? BoardStyle.GOLD
                            : rowIndex == 1 ? BoardStyle.SILVER
                            : rowIndex == 2 ? BoardStyle.BRONZE
                            : BoardStyle.mix(BoardStyle.MUTED, accent, 0.40F),
                    d(16), d(0), d(70), d(40), Gravity.CENTER);
            addText(line, row.name, 21F, MuiUi.alumniBold(),
                    mine ? accentLight : BoardStyle.TEXT, d(120), d(-5), d(380), d(26), Gravity.START);
            addText(line, row.tier, 11F, MuiUi.alumni(), BoardStyle.MUTED,
                    d(120), d(19), d(380), d(16), Gravity.START);
            addText(line, row.value, 20F, MuiUi.alumni(), accentLight,
                    d(610), d(0), d(220), d(40), Gravity.START);
            if (rewards && !row.reward.isEmpty()) {
                addText(line, row.reward, 17F, MuiUi.alumniBold(), BoardStyle.ORANGE,
                        d(850), d(0), d(190), d(40), Gravity.START);
            }
            panel.addView(line, at(PANEL_W - 64F, 42F, 32F, y));
            y += 48F;
        }

        if (snapshot.rows.isEmpty()) {
            addText(panel, "НЕТ ДАННЫХ", 20F, MuiUi.alumni(), BoardStyle.MUTED,
                    d(32), d(280), d(PANEL_W - 64F), d(30), Gravity.CENTER);
        }

        String myPlace = "Вне рейтинга";
        for (LeaderboardPayload.Row row : snapshot.rows) {
            if (self.equalsIgnoreCase(row.name)) {
                myPlace = "#" + row.rank + " · " + row.value;
                break;
            }
        }
        if ("Вне рейтинга".equals(myPlace)) {
            int rank = com.coint.ui.leaderboard.LeaderboardClient.rank(activeType);
            long score = com.coint.ui.leaderboard.LeaderboardClient.score(activeType);
            if (rank > 0) {
                myPlace = "#" + rank + " · " + BoardStyle.scoreText(activeType, score);
            }
        }
        addText(panel, "ТВОЯ ПОЗИЦИЯ", 12F, MuiUi.alumniBold(), BoardStyle.MUTED,
                d(32), d(PANEL_H - 86F), d(220), d(18), Gravity.START);
        addText(panel, myPlace, 22F, MuiUi.alumniBold(), accentLight,
                d(32), d(PANEL_H - 66F), d(560), d(28), Gravity.START);
        addText(panel, BoardStyle.footerNote(activeType),
                13F, MuiUi.alumni(), BoardStyle.MUTED,
                d(32), d(PANEL_H - 34F), d(900), d(18), Gravity.START);
    }

    private static int rowBackground(boolean mine, int index, int accent) {
        if (mine) return BoardStyle.alpha(BoardStyle.mix(BoardStyle.CARD_BOTTOM, accent, 0.30F), 0xCC);
        if (index == 0) return BoardStyle.alpha(BoardStyle.mix(BoardStyle.CARD_BOTTOM, BoardStyle.GOLD, 0.20F), 0xB8);
        if (index < 3) return BoardStyle.alpha(BoardStyle.mix(BoardStyle.CARD_BOTTOM, accent, 0.16F), 0xAA);
        return index % 2 == 0
                ? BoardStyle.alpha(BoardStyle.mix(BoardStyle.SLOT, accent, 0.08F), 0x99)
                : BoardStyle.alpha(BoardStyle.PANEL, 0x88);
    }

    private static int hoverBackground(boolean inside, boolean mine, int index, int accent) {
        if (!inside) return rowBackground(mine, index, accent);
        int base = mine ? BoardStyle.mix(BoardStyle.CARD_BOTTOM, accent, 0.34F)
                : (index < 3 ? BoardStyle.mix(BoardStyle.CARD_BOTTOM, BoardStyle.GOLD, 0.22F)
                : BoardStyle.mix(BoardStyle.CARD_BOTTOM, accent, 0.18F));
        return BoardStyle.alpha(base, 0xDD);
    }

    private void tab(String type, String label, float x) {
        boolean active = type.equals(activeType);
        int accent = BoardStyle.accent(type);
        int accentLight = BoardStyle.accentLight(type);
        AbsoluteLayout tab = new AbsoluteLayout(ctx);
        GradientDrawable bg = active
                ? MuiUi.gradient(BoardStyle.mix(accent, 0xFFFFFFFF, 0.10F),
                        BoardStyle.mix(accent, BoardStyle.BG_BOTTOM, 0.58F), 0F)
                : MuiUi.solid(BoardStyle.alpha(BoardStyle.BG_BOTTOM, 0x99), 0F);
        bg.setStroke(Math.max(1, d(1)),
                active ? BoardStyle.alpha(accentLight, 0xCC) : BoardStyle.LINE);
        tab.setBackground(bg);
        addText(tab, label, 12F, MuiUi.alumniBold(), active ? BoardStyle.TEXT : BoardStyle.MUTED,
                d(0), d(0), d(160), d(32), Gravity.CENTER);
        tab.setClickable(true);
        tab.setOnHoverListener((v, event) -> {
            boolean inside = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (!active) {
                v.setBackground(MuiUi.solid(inside
                        ? BoardStyle.alpha(accent, 0x33)
                        : BoardStyle.alpha(BoardStyle.BG_BOTTOM, 0x99), 0F));
            }
            return false;
        });
        tab.setOnClickListener(v -> {
            activeType = type;
            rebuild();
        });
        panel.addView(tab, at(160F, 32F, x, 82F));
    }

    private AbsoluteLayout button(String label, float w, float h) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(BoardStyle.alpha(BoardStyle.BG_BOTTOM, 0x99), 0F);
        bg.setStroke(Math.max(1, d(1)), BoardStyle.LINE);
        button.setBackground(bg);
        addText(button, label, 12F, MuiUi.alumniBold(), BoardStyle.MUTED, d(0), d(0), d(w), d(h), Gravity.CENTER);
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
