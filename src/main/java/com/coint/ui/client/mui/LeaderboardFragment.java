package com.coint.ui.client.mui;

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

/** Interactive in-world leaderboard: tabs, hoverable rows, rewards and your own rank. */
public final class LeaderboardFragment extends Fragment {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int GOLD = 0xFFFFD166;
    private static final int ORANGE = 0xFFFFA53D;
    private static final int LINE = 0xFF1C3768;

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

        root.setBackground(MuiUi.solid(0xB803070C, 0F));
        root.setOnClickListener(v -> close());

        panel = new AbsoluteLayout(ctx);
        panel.setClickable(true);
        panel.setOnClickListener(v -> { });
        GradientDrawable bg = MuiUi.gradient(0xFF0C1830, 0xFF060B16, d(22));
        bg.setStroke(Math.max(1, d(2)), 0xFF2F6BD8);
        panel.setBackground(bg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        lp.gravity = Gravity.CENTER;
        root.addView(panel, lp);

        addText(panel, "РЕЙТИНГ КОНКУРСА", 34F, MuiUi.alumniBold(), GREEN,
                d(32), d(18), d(700), d(46), Gravity.START);
        addText(panel, "Баланс глюонов + 1 000 очков за каждый час игры", 14F,
                MuiUi.alumni(), MUTED, d(32), d(62), d(700), d(20), Gravity.START);

        AbsoluteLayout close = button("X", 38F, 32F);
        close.setOnClickListener(v -> close());
        panel.addView(close, at(38F, 32F, PANEL_W - 70F, 20F));

        tab(LeaderboardPayload.COMBINED, "ОБЩИЙ", 32F);
        tab(LeaderboardPayload.WEALTH, "БОГАТСТВО", 212F);
        tab(LeaderboardPayload.ONLINE, "ОНЛАЙН", 392F);

        LeaderboardPayload.Snapshot snapshot = payload.boards.get(activeType);
        if (snapshot == null) snapshot = payload.boards.get(LeaderboardPayload.COMBINED);
        if (snapshot == null) snapshot = new LeaderboardPayload.Snapshot();

        float top = 128F;
        addText(panel, "МЕСТО", 12F, MuiUi.alumniBold(), MUTED,
                d(44), d(top), d(120), d(18), Gravity.START);
        addText(panel, "ИГРОК", 12F, MuiUi.alumniBold(), MUTED,
                d(190), d(top), d(420), d(18), Gravity.START);
        addText(panel, "ОЧКИ РЕЙТИНГА", 12F, MuiUi.alumniBold(), MUTED,
                d(650), d(top), d(220), d(18), Gravity.START);
        addText(panel, "НАГРАДА", 12F, MuiUi.alumniBold(), MUTED,
                d(880), d(top), d(180), d(18), Gravity.START);
        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(0x331C3768, 0F));
        panel.addView(divider, at(PANEL_W - 64F, 1F, 32F, 152F));

        String self = Minecraft.getInstance().player == null
                ? "" : Minecraft.getInstance().player.getScoreboardName();
        float y = 162F;
        for (int i = 0; i < snapshot.rows.size() && i < 10; i++) {
            final int rowIndex = i;
            LeaderboardPayload.Row row = snapshot.rows.get(i);
            boolean mine = self.equalsIgnoreCase(row.name);
            AbsoluteLayout line = new AbsoluteLayout(ctx);
            GradientDrawable lb = MuiUi.solid(mine ? 0x332FE18A
                    : (rowIndex < 3 ? 0x26FFD166 : (rowIndex % 2 == 0 ? 0x220A172B : 0x110A172B)), d(10));
            if (rowIndex < 3) lb.setStroke(Math.max(1, d(1)), 0x55FFD166);
            line.setBackground(lb);
            line.setClickable(true);
            line.setOnHoverListener((v, event) -> {
                boolean inside = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                GradientDrawable hover = MuiUi.solid(inside ? 0x442168FF
                        : (mine ? 0x332FE18A : (rowIndex < 3 ? 0x26FFD166
                        : (rowIndex % 2 == 0 ? 0x220A172B : 0x110A172B))), d(10));
                if (rowIndex < 3) hover.setStroke(Math.max(1, d(1)), 0x55FFD166);
                v.setBackground(hover);
                return false;
            });

            addText(line, String.valueOf(row.rank), 24F, MuiUi.alumniBold(),
                    rowIndex == 0 ? GOLD : rowIndex < 3 ? 0xFFFFC04D : MUTED,
                    d(16), d(0), d(70), d(40), Gravity.CENTER);
            addText(line, row.name, 21F, MuiUi.alumniBold(),
                    mine ? GREEN : WHITE, d(120), d(-5), d(380), d(26), Gravity.START);
            addText(line, row.tier, 11F, MuiUi.alumni(), MUTED,
                    d(120), d(19), d(380), d(16), Gravity.START);
            addText(line, row.value, 20F, MuiUi.alumni(), CYAN,
                    d(610), d(0), d(220), d(40), Gravity.START);
            if (!row.reward.isEmpty()) {
                addText(line, row.reward, 17F, MuiUi.alumniBold(), ORANGE,
                        d(850), d(0), d(190), d(40), Gravity.START);
            }
            panel.addView(line, at(PANEL_W - 64F, 42F, 32F, y));
            y += 48F;
        }

        if (snapshot.rows.isEmpty()) {
            addText(panel, "НЕТ ДАННЫХ", 20F, MuiUi.alumni(), MUTED,
                    d(32), d(280), d(PANEL_W - 64F), d(30), Gravity.CENTER);
        }

        String myPlace = "Вне топ-10";
        for (LeaderboardPayload.Row row : snapshot.rows) {
            if (self.equalsIgnoreCase(row.name)) {
                myPlace = "#" + row.rank + " · " + row.value;
                break;
            }
        }
        addText(panel, "ТВОЯ ПОЗИЦИЯ", 12F, MuiUi.alumniBold(), MUTED,
                d(32), d(PANEL_H - 86F), d(220), d(18), Gravity.START);
        addText(panel, myPlace, 22F, MuiUi.alumniBold(), GREEN,
                d(32), d(PANEL_H - 66F), d(420), d(28), Gravity.START);
        addText(panel, "Награды в кварках начисляются на сайте. 1 час = 1 000 очков.",
                13F, MuiUi.alumni(), MUTED,
                d(32), d(PANEL_H - 34F), d(700), d(18), Gravity.START);
    }

    private void tab(String type, String label, float x) {
        boolean active = type.equals(activeType);
        AbsoluteLayout tab = new AbsoluteLayout(ctx);
        GradientDrawable bg = active
                ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(10))
                : MuiUi.solid(0x3304101F, d(10));
        if (!active) bg.setStroke(Math.max(1, d(1)), 0xFF2F4A78);
        tab.setBackground(bg);
        addText(tab, label, 12F, MuiUi.alumniBold(), active ? WHITE : MUTED,
                d(0), d(0), d(160), d(32), Gravity.CENTER);
        tab.setClickable(true);
        tab.setOnHoverListener((v, event) -> {
            boolean inside = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (!active) {
                v.setBackground(MuiUi.solid(inside ? 0x332F6BD8 : 0x3304101F, d(10)));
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
