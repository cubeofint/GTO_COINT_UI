package com.coint.economy.trade.client;

import com.coint.economy.trade.TradeBoardGizmo;
import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.UiSounds;
import com.coint.ui.client.mui.MuiUi;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.mc.MuiModApi;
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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

/**
 * ModernUI live placement debugger for the trading machine's board.
 * Opened by {@code /coint econ exchange debugboard}; styled after the in-game gizmo panels.
 */
public final class TradeBoardDebugFragment extends Fragment {
    private static final float PANEL_W = 420F;
    private static final float PANEL_H = 590F;
    private static final float[] STEPS = {0.01F, 0.05F, 0.1F};
    private static final String[] ROW_LABELS = {"X", "Y", "Z", "Ширина", "Высота"};

    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int LABEL = 0xFF8FC5F0;
    private static final int CYAN = 0xFF62D7FF;
    private static final int DARK = 0xFF06121F;

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private int stepIndex = 0;
    private float step = STEPS[0];
    private final Deque<float[]> undo = new ArrayDeque<>();
    private float[] initial = new float[5];
    private boolean finished;

    private final MuiModApi.OnWindowResizeListener resizeListener =
            (width, height, oldWidth, oldHeight) -> {
                var view = getView();
                if (view != null) view.post(this::rebuild);
                else MuiModApi.postToUiThread(this::rebuild);
            };

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.initial = snapshot();
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        MuiModApi.addOnWindowResizeListener(resizeListener);
    }

    @Override
    public void onStop() {
        if (!finished) apply(initial);
        MuiModApi.removeOnWindowResizeListener(resizeListener);
        grabMouse();
        super.onStop();
    }

    private void grabMouse() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen == null) mc.mouseHandler.grabMouse();
        });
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
        float base = Math.min(vw * 0.38F / PANEL_W, vh * 0.64F / PANEL_H);
        this.s = Math.max(0.45F, base * ClientPrefs.uiScale());
        if (this.s <= 0F) this.s = 1F;

        root.setBackground(MuiUi.solid(0x8C03070C, 0F));
        root.setOnClickListener(v -> cancel());

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        panel.setClickable(true);
        panel.setOnClickListener(v -> { });
        GradientDrawable panelBg = MuiUi.gradient(0xFF0B1729, 0xFF070D18, d(14));
        panelBg.setStroke(Math.max(1, d(1)), 0xFF1C3768);
        panel.setBackground(panelBg);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        params.gravity = Gravity.CENTER;
        root.addView(panel, params);

        // Title
        label(panel, "X Y Z · смещение в блоках", 19F, 0xFFB7C9E6, MuiUi.tektur(),
                20F, 12F, 350F, 30F, Gravity.START | Gravity.CENTER_VERTICAL);
        TextView close = label(panel, "X", 19F, MUTED, MuiUi.tekturBold(),
                376F, 12F, 28F, 30F, Gravity.CENTER);
        close.setClickable(true);
        close.setOnClickListener(v -> cancel());

        // Top row: Accent bar + board name + LIVE chip
        View accent = new View(ctx);
        accent.setBackground(MuiUi.solid(CYAN, d(2)));
        panel.addView(accent, at(4F, 26F, 20F, 55F));
        label(panel, "Табло", 20F, TEXT, MuiUi.tekturBold(),
                32F, 50F, 70F, 36F, Gravity.START | Gravity.CENTER_VERTICAL);
        label(panel, "1 / 1", 14F, MUTED, MuiUi.tektur(),
                104F, 50F, 54F, 36F, Gravity.START | Gravity.CENTER_VERTICAL);
        label(panel, "Торговый автомат", 14F, MUTED, MuiUi.tektur(),
                178F, 50F, 174F, 36F, Gravity.START | Gravity.CENTER_VERTICAL);
        TextView live = MuiUi.text(ctx, "LIVE", fs(11F), CYAN, MuiUi.tekturBold());
        live.setGravity(Gravity.CENTER);
        live.setSingleLine(true);
        GradientDrawable liveBg = MuiUi.solid(0x2262D7FF, d(11));
        liveBg.setStroke(Math.max(1, d(1)), 0x5562D7FF);
        live.setBackground(liveBg);
        panel.addView(live, at(42F, 22F, 356F, 56F));

        // Step selector bar: <  Шаг 0.01  >
        AbsoluteLayout bar = new AbsoluteLayout(ctx);
        GradientDrawable barBg = MuiUi.solid(0xFF0A1628, d(8));
        barBg.setStroke(Math.max(1, d(1)), 0xFF1E3E66);
        bar.setBackground(barBg);
        panel.addView(bar, at(380F, 36F, 20F, 94F));
        bar.addView(smallButton("<", 42F, 36F, true, () -> cycleStep(-1)), at(42F, 36F, 0F, 0F));
        bar.addView(smallButton(">", 42F, 36F, true, () -> cycleStep(1)), at(42F, 36F, 338F, 0F));
        label(bar, "Шаг  " + stepText(step), 16F, 0xFFCFE8FF, MuiUi.tekturBold(),
                42F, 0F, 296F, 36F, Gravity.CENTER);

        // Step presets row
        label(panel, "Шаг", 16F, MUTED, MuiUi.tektur(),
                20F, 138F, 86F, 36F, Gravity.START | Gravity.CENTER_VERTICAL);
        for (int i = 0; i < STEPS.length; i++) {
            final int idx = i;
            boolean active = i == stepIndex;
            AbsoluteLayout seg = new AbsoluteLayout(ctx);
            GradientDrawable segBg;
            if (active) {
                segBg = MuiUi.solid(CYAN, d(8));
            } else {
                segBg = MuiUi.solid(0xFF0F2340, d(8));
                segBg.setStroke(Math.max(1, d(1)), 0xFF1E426B);
            }
            seg.setBackground(segBg);
            TextView text = MuiUi.text(ctx, String.format(Locale.ROOT, "%.2f", STEPS[i]),
                    fs(16F), active ? DARK : 0xFFC8D8F0, MuiUi.tekturBold());
            text.setGravity(Gravity.CENTER);
            seg.addView(text, new AbsoluteLayout.LayoutParams(d(90F), d(36F), 0, 0));
            seg.setClickable(true);
            seg.setOnClickListener(v -> setStep(idx));
            panel.addView(seg, at(90F, 36F, 112F + i * 99F, 138F));
        }

        // X/Y/Z/width/height rows
        float[] values = snapshot();
        for (int i = 0; i < 5; i++) {
            float y = 188F + i * 49F;
            final int row = i;
            label(panel, ROW_LABELS[i], i >= 3 ? 15F : 17F, LABEL, MuiUi.tektur(),
                    20F, y, 86F, 42F, Gravity.START | Gravity.CENTER_VERTICAL);
            panel.addView(numberButton("-", true, () -> adjust(row, -step)),
                    at(46F, 42F, 112F, y));
            AbsoluteLayout box = new AbsoluteLayout(ctx);
            GradientDrawable boxBg = MuiUi.solid(0xFF0A1628, d(8));
            boxBg.setStroke(Math.max(1, d(1)), 0xFF173355);
            box.setBackground(boxBg);
            TextView value = MuiUi.text(ctx, String.format(Locale.ROOT, "%.3f", values[i]),
                    fs(21F), TEXT, MuiUi.tekturBold());
            value.setGravity(Gravity.CENTER);
            box.addView(value, new AbsoluteLayout.LayoutParams(d(188F), d(42F), 0, 0));
            panel.addView(box, at(188F, 42F, 162F, y));
            panel.addView(numberButton("+", true, () -> adjust(row, step)),
                    at(46F, 42F, 354F, y));
        }

        label(panel, "Смещение в блоках · Z «+» — наружу к игроку, «−» — внутрь к автомату",
                12.5F, MUTED, MuiUi.tektur(), 20F, 438F, 380F, 28F,
                Gravity.START | Gravity.CENTER_VERTICAL);

        // Bottom actions 2x2
        panel.addView(actionButton("Сбросить", 186F, 44F, true, false, this::reset),
                at(186F, 44F, 20F, 478F));
        panel.addView(actionButton("Вернуть", 186F, 44F, !undo.isEmpty(), false, this::undo),
                at(186F, 44F, 214F, 478F));
        panel.addView(actionButton("Отменить", 186F, 44F, true, false, this::cancel),
                at(186F, 44F, 20F, 530F));
        panel.addView(actionButton("Сохранить", 186F, 44F, true, true, this::save),
                at(186F, 44F, 214F, 530F));
    }

    /* ------------------------------------------------------------- actions */

    private void cycleStep(int dir) {
        setStep((stepIndex + dir + STEPS.length) % STEPS.length);
    }

    private void setStep(int index) {
        stepIndex = Math.max(0, Math.min(STEPS.length - 1, index));
        step = STEPS[stepIndex];
        UiSounds.click();
        rebuild();
    }

    private void adjust(int row, float delta) {
        float[] before = snapshot();
        TradeBoardGizmo.Data d = TradeBoardGizmo.get();
        switch (row) {
            case 0 -> d.right = clamp(round3(d.right + delta), -4F, 4F);
            case 1 -> d.up = clamp(round3(d.up + delta), -4F, 4F);
            case 2 -> d.front = clamp(round3(d.front + delta), -4F, 4F);
            case 3 -> d.width = clamp(round3(d.width + delta), 0.1F, 4F);
            case 4 -> d.height = clamp(round3(d.height + delta), 0.1F, 8F);
            default -> { return; }
        }
        undo.push(before);
        if (undo.size() > 128) undo.removeLast();
        logState();
        UiSounds.click();
        rebuild();
    }

    private void undo() {
        if (undo.isEmpty()) return;
        apply(undo.pop());
        logState();
        UiSounds.click();
        rebuild();
    }

    private void reset() {
        undo.push(snapshot());
        if (undo.size() > 128) undo.removeLast();
        TradeBoardGizmo.Data d = TradeBoardGizmo.get();
        d.right = 0.845F;
        d.front = 0.458F;
        d.up = 0.010F;
        d.width = 1.050F;
        d.height = 2.330F;
        logState();
        UiSounds.click();
        rebuild();
    }

    private void save() {
        TradeBoardGizmo.save();
        logState();
        finished = true;
        UiSounds.reward();
        closeScreen();
    }

    private void cancel() {
        apply(initial);
        logState();
        finished = true;
        UiSounds.click();
        closeScreen();
    }

    private float[] snapshot() {
        TradeBoardGizmo.Data d = TradeBoardGizmo.get();
        // Row order: X=right, Y=up, Z=front, width, height.
        return new float[]{d.right, d.up, d.front, d.width, d.height};
    }

    private void apply(float[] values) {
        if (values == null || values.length < 5) return;
        TradeBoardGizmo.Data d = TradeBoardGizmo.get();
        d.right = values[0];
        d.up = values[1];
        d.front = values[2];
        d.width = values[3];
        d.height = values[4];
    }

    private void logState() {
        CointUiMod.LOGGER.info(TradeBoardGizmo.describe());
    }

    private static float round3(float value) {
        return Math.round(value * 1000F) / 1000F;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String stepText(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    /* -------------------------------------------------------------- widgets */

    private View numberButton(String text, boolean enabled, Runnable click) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(0xFF10253F, d(8));
        bg.setStroke(Math.max(1, d(1)), 0xFF1E426B);
        GradientDrawable hover = MuiUi.solid(0xFF17365A, d(8));
        hover.setStroke(Math.max(1, d(1)), 0xFF4A8BC2);
        button.setBackground(bg);
        TextView label = MuiUi.text(ctx, text, fs(24F), enabled ? 0xFFDCEBFF : 0xFF55657D,
                MuiUi.tekturBold());
        label.setGravity(Gravity.CENTER);
        button.addView(label, new AbsoluteLayout.LayoutParams(d(46F), d(42F), 0, 0));
        button.setClickable(enabled);
        if (enabled) {
            button.setOnClickListener(v -> click.run());
            button.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                button.setBackground(in ? hover : bg);
                return false;
            });
        }
        return button;
    }

    private View smallButton(String text, float w, float h, boolean enabled, Runnable click) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(0xFF10253F, d(7));
        bg.setStroke(Math.max(1, d(1)), 0xFF1E426B);
        GradientDrawable hover = MuiUi.solid(0xFF17365A, d(7));
        hover.setStroke(Math.max(1, d(1)), 0xFF4A8BC2);
        button.setBackground(bg);
        TextView label = MuiUi.text(ctx, text, fs(20F), enabled ? 0xFFDCEBFF : 0xFF55657D,
                MuiUi.tekturBold());
        label.setGravity(Gravity.CENTER);
        button.addView(label, new AbsoluteLayout.LayoutParams(d(w), d(h), 0, 0));
        button.setClickable(enabled);
        if (enabled) {
            button.setOnClickListener(v -> click.run());
            button.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                button.setBackground(in ? hover : bg);
                return false;
            });
        }
        return button;
    }

    private View actionButton(String text, float w, float h, boolean enabled,
                              boolean primary, Runnable click) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = primary
                ? MuiUi.gradient(0xFF164A78, 0xFF0E2E4C, d(9))
                : MuiUi.gradient(0xFF152B47, 0xFF0D1B2E, d(9));
        bg.setStroke(Math.max(1, d(1)), primary ? 0xAA62D7FF : 0xFF2A4A72);
        GradientDrawable hover = primary
                ? MuiUi.gradient(0xFF1C5C92, 0xFF123A5E, d(9))
                : MuiUi.gradient(0xFF1B3759, 0xFF112238, d(9));
        hover.setStroke(Math.max(1, d(1)), primary ? 0xFF9CE3FF : 0xFF4A8BC2);
        button.setBackground(enabled ? bg : MuiUi.solid(0xFF0C1828, d(9)));
        if (!enabled) {
            GradientDrawable disabled = (GradientDrawable) button.getBackground();
            if (disabled != null) disabled.setStroke(Math.max(1, d(1)), 0xFF1A2B44);
        }
        TextView label = MuiUi.text(ctx, text, fs(17F),
                enabled ? (primary ? 0xFFFFFFFF : 0xFFDCEBFF) : 0xFF55657D,
                MuiUi.tekturBold());
        label.setGravity(Gravity.CENTER);
        button.addView(label, new AbsoluteLayout.LayoutParams(d(w), d(h), 0, 0));
        button.setClickable(enabled);
        if (enabled) {
            button.setOnClickListener(v -> click.run());
            button.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                button.setBackground(in ? hover : bg);
                return false;
            });
        }
        return button;
    }

    private TextView label(AbsoluteLayout parent, String text, float fontPx, int color,
                           Typeface face, float x, float y, float w, float h, int gravity) {
        TextView view = MuiUi.text(ctx, text, fs(fontPx), color, face);
        view.setGravity(gravity);
        view.setSingleLine(true);
        parent.addView(view, at(w, h, x, y));
        return view;
    }

    private void closeScreen() {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.screen instanceof icyllis.modernui.mc.MuiScreen mui) {
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) {
            // fall through
        }
        mc.setScreen(null);
        grabMouse();
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private float fs(float px) {
        return Math.max(1F, px * s);
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }
}
