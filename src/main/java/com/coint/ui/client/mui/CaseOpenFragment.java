package com.coint.ui.client.mui;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.client.ClientCases;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.CaseNetwork;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** CS:GO-style case opening over a tesseract backdrop. */
public final class CaseOpenFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;
    private static final float PANEL_W = 1100F;
    private static final float PANEL_H = 620F;
    private static final float PANEL_X = (DW - PANEL_W) / 2F;
    private static final float PANEL_Y = (DH - PANEL_H) / 2F;

    private static final float REEL_W = 800F;
    private static final float REEL_H = 150F;
    private static final float REEL_X = 150F;
    private static final float REEL_Y = 300F;
    private static final float CELL_W = 110F;
    private static final float CELL_H = 140F;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GOLD = 0xFFFFD166;

    private final String caseId;
    private Context ctx;
    private float s = 1F;
    private FrameLayout root;
    private AbsoluteLayout strip;
    private AbsoluteLayout resultCard;
    private TextView status;
    private boolean started;
    private boolean resultShown;
    private boolean claimed;
    private boolean requested;
    private int lastTickCell = -1;
    private Runnable reelFrame;
    private AbsoluteLayout resultButton;
    private long reelWaitAt;

    private final Runnable refresh = () -> {
        if (root != null) root.post(this::onCasesChanged);
    };

    public CaseOpenFragment(String caseId) {
        this.caseId = caseId == null ? "" : caseId;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet state) {
        ctx = requireContext();
        root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        ClientCases.addListener(refresh);
        if (!requested && ClientCases.result() == null && ClientCases.error() == null) {
            requested = true;
            CaseNetwork.open(caseId);
        }
        if (root != null) root.postDelayed(this::onCasesChanged, 250L);
    }

    @Override
    public void onStop() {
        ClientCases.removeListener(refresh);
        ClientCases.Result result = ClientCases.result();
        if (!claimed && result != null && caseId.equals(result.caseId())) {
            CaseNetwork.claim(caseId);   // do not leave a reserved reward behind
        }
        if (reelFrame != null && root != null) {
            root.removeCallbacks(reelFrame);
            reelFrame = null;
        }
        super.onStop();
    }

    private void rebuild() {
        root.removeAllViews();
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels > 0 ? dm.widthPixels : Minecraft.getInstance().getWindow().getWidth();
        int vh = dm.heightPixels > 0 ? dm.heightPixels : Minecraft.getInstance().getWindow().getHeight();
        s = Math.min(vw / DW, vh / DH) * com.coint.ui.client.ClientPrefs.uiScale();
        if (s <= 0F) s = 1F;

        root.setBackground(MuiUi.solid(0xB803070C, 0F));

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF21428F, 0xFF13264E});
        edge.setCornerRadius(d(24));
        panel.setBackground(edge);
        View fill = new View(ctx);
        fill.setBackground(MuiUi.solid(0xFF030D1D, d(23)));
        panel.addView(fill, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));
        canvas.addView(panel, at(PANEL_W, PANEL_H, PANEL_X, PANEL_Y));

        TesseractView tesseract = new TesseractView(ctx);
        panel.addView(tesseract, at(900F, 520F, 100F, 50F));

        CaseDefinition def = CaseCatalog.byId(caseId);
        String name = def == null ? "КЕЙС" : def.name;
        addText(panel, "ОТКРЫТИЕ КЕЙСА", 26F, MuiUi.alumniBold(), WHITE,
                60F, 24F, 600F, 34F, Gravity.START);
        addText(panel, name, 16F, MuiUi.alumni(), CYAN,
                60F, 58F, 600F, 22F, Gravity.START);

        if (def != null) {
            ImageDrawable art = CasesTabView.caseArt(CaseCatalog.artFile(def));
            if (art != null) {
                ImageView artView = new ImageView(ctx);
                artView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                artView.setImageDrawable(art);
                panel.addView(artView, at(64F, 70F, 952F, 14F));
            }
        }

        status = MuiUi.text(ctx, "Открываем...", 14F * s, MUTED, MuiUi.alumni());
        status.setGravity(Gravity.CENTER);
        panel.addView(status, at(400F, 24F, 350F, 226F));

        ClipLayout clip = new ClipLayout(ctx);
        clip.setBackground(MuiUi.solid(0x66071122, d(14)));
        panel.addView(clip, at(REEL_W, REEL_H, REEL_X, REEL_Y));

        strip = new AbsoluteLayout(ctx);
        clip.addView(strip, new AbsoluteLayout.LayoutParams(
                Math.round(CELL_W * 45 * s), d(REEL_H), 0, 0));

        List<ItemStack> reel = ClientCases.result() == null ? List.of()
                : ClientCases.result().reel();
        fillReel(reel, def);

        // centre marker
        View marker = new View(ctx);
        marker.setBackground(MuiUi.solid(0xFF62D7FF, d(1)));
        panel.addView(marker, at(2F, REEL_H + 8F, REEL_X + REEL_W / 2F - 1F, REEL_Y - 4F));
        addText(panel, "▼", 18F, MuiUi.alumniBold(), CYAN,
                REEL_X + REEL_W / 2F - 20F, REEL_Y - 26F, 40F, 20F, Gravity.CENTER);

        AbsoluteLayout close = button("✕", 44F, 34F, 0xFF14233D);
        close.setOnClickListener(v -> closeToMenu());
        panel.addView(close, at(44F, 34F, PANEL_W - 70F, 20F));

        resultCard = new AbsoluteLayout(ctx);
        resultCard.setBackground(MuiUi.card(d(16), d(2)));
        resultCard.setVisibility(View.GONE);
        panel.addView(resultCard, at(460F, 220F, (PANEL_W - 460F) / 2F, 180F));

        AbsoluteLayout again = button("ЗАБРАТЬ", 200F, 40F, 0xFF175CFF);
        again.setOnClickListener(v -> closeToMenu());
        resultCard.addView(again, at(200F, 40F, 130F, 156F));

        onCasesChanged();
    }

    private void onCasesChanged() {
        if (root == null) return;
        String error = ClientCases.error();
        if (error != null && !error.isBlank()) {
            status.setText(error);
            status.setTextColor(0xFFFF6B6B);
        }
        String claimedCase = ClientCases.claimedCase();
        if (claimedCase != null && claimedCase.equals(caseId)) {
            claimed = true;
            status.setText("Награда получена");
            status.setTextColor(0xFF2FE18A);
            if (resultButton != null) {
                ((TextView) resultButton.getChildAt(0)).setText("ЗАКРЫТЬ");
            }
        }
        if (started || resultShown) return;
        ClientCases.Result result = ClientCases.result();
        if (result == null || !caseId.equals(result.caseId())) return;
        if (result.reel().isEmpty()) return;
        if (strip != null && strip.getChildCount() == 0) {
            fillReel(result.reel(), CaseCatalog.byId(caseId));
        }
        started = true;
        status.setText("Крутим...");
        if (root != null) root.postDelayed(this::startReel, 200L);
    }

    /** Fills the reel after the packet arrives, even if the screen was built before it. */
    private void fillReel(List<ItemStack> reel, CaseDefinition def) {
        if (strip == null) return;
        strip.removeAllViews();
        int color = def == null ? CYAN : CaseCatalog.gradeColor(def.grade);
        for (int i = 0; i < reel.size(); i++) {
            AbsoluteLayout cell = new AbsoluteLayout(ctx);
            GradientDrawable bg = MuiUi.card(d(12), d(1));
            bg.setStroke(Math.max(1, d(1)), (0x88 << 24) | (color & 0xFFFFFF));
            cell.setBackground(bg);
            ImageView icon = new ImageView(ctx);
            ItemIcons.apply(icon, reel.get(i));
            cell.addView(icon, at(72F, 72F, 19F, 10F));
            ItemStack stack = reel.get(i);
            addText(cell, stack.isEmpty() ? "?" : "×" + stack.getCount(),
                    12F, MuiUi.alumniBold(), GOLD, 12F, 92F, 86F, 18F, Gravity.CENTER);
            strip.addView(cell, at(CELL_W - 10F, CELL_H, i * CELL_W, 4F));
        }
        AbsoluteLayout.LayoutParams lp = (AbsoluteLayout.LayoutParams) strip.getLayoutParams();
        lp.width = d(Math.max(CELL_W, reel.size() * CELL_W));
        strip.setLayoutParams(lp);
    }

    private void startReel() {
        ClientCases.Result result = ClientCases.result();
        if (result == null || strip == null || root == null) return;
        if (!iconsReady(result.reel()) && (reelWaitAt == 0L
                || System.currentTimeMillis() - reelWaitAt < 5000L)) {
            if (reelWaitAt == 0L) reelWaitAt = System.currentTimeMillis();
            status.setText("Загружаем...");
            reelFrame = this::startReel;
            root.postDelayed(reelFrame, 180L);
            return;
        }
        reelWaitAt = 0L;
        int index = Math.max(0, Math.min(result.index(), result.reel().size() - 1));
        float target = (REEL_W / 2F) - (index * CELL_W + CELL_W / 2F);
        AbsoluteLayout.LayoutParams lp = (AbsoluteLayout.LayoutParams) strip.getLayoutParams();
        lp.x = 0;
        strip.setLayoutParams(lp);
        strip.invalidate();
        final long duration = 3800L;
        final float[] progress = {0F};
        final long[] last = {System.currentTimeMillis()};
        com.coint.ui.CointUiMod.LOGGER.info("[Cases] reel start index={} target={} cells={}",
                index, target, strip.getChildCount());
        Runnable[] frame = new Runnable[1];
        frame[0] = () -> {
            if (root == null || strip == null) return;
            long now = System.currentTimeMillis();
            // Never jump more than 50 ms in one frame: a UI stall must not skip the reel.
            long dt = Math.max(0L, Math.min(50L, now - last[0]));
            last[0] = now;
            progress[0] = Math.min(1F, progress[0] + dt / (float) duration);
            float t = progress[0];
            float p = 1F - (float) Math.pow(1F - t, 3D);
            AbsoluteLayout.LayoutParams current =
                    (AbsoluteLayout.LayoutParams) strip.getLayoutParams();
            current.x = d(target * p);
            strip.setLayoutParams(current);
            strip.invalidate();
            root.invalidate();
            int cell = (int) (index * t);
            if (cell != lastTickCell) {
                lastTickCell = cell;
                UiSounds.hover();
            }
            if (t < 1F) {
                root.postOnAnimationDelayed(frame[0], 16L);
            } else {
                com.coint.ui.CointUiMod.LOGGER.info("[Cases] reel end, showing result");
                showResult(result);
            }
        };
        reelFrame = frame[0];
        root.postOnAnimationDelayed(frame[0], 16L);
        // Safety net: even if the UI thread stops pumping frames, the result still appears.
        root.postDelayed(() -> showResult(result), 8000L);
    }

    /** Waits until all reel icons are baked, so the reel never freezes on the first frame. */
    private static boolean iconsReady(List<ItemStack> reel) {
        for (ItemStack stack : reel) {
            if (!ItemIcons.ready(stack)) return false;
        }
        return true;
    }

    private void showResult(ClientCases.Result result) {
        if (resultShown || root == null) return;
        resultShown = true;
        claimed = false;
        status.setText("Забираем награду...");
        status.setTextColor(MUTED);
        UiSounds.reward();

        resultCard.removeAllViews();
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        resultCard.addView(card, at(460F, 220F, 0F, 0F));

        ImageView icon = new ImageView(ctx);
        ItemIcons.apply(icon, result.reward());
        card.addView(icon, at(80F, 80F, 24F, 20F));

        CaseDefinition def = CaseCatalog.byId(result.caseId());
        int color = def == null ? GOLD : CaseCatalog.gradeColor(def.grade);
        addText(card, "ТВОЯ НАГРАДА", 11F, MuiUi.alumniBold(), MUTED,
                120F, 18F, 300F, 18F, Gravity.START);
        addText(card, result.reward().getHoverName().getString(), 18F, MuiUi.alumniBold(), WHITE,
                120F, 40F, 310F, 26F, Gravity.START);
        addText(card, "×" + result.reward().getCount(), 24F, MuiUi.alumniBold(), color,
                120F, 70F, 200F, 30F, Gravity.START);
        addText(card, "Осталось кейсов: " + result.remaining(), 12F, MuiUi.alumni(), MUTED,
                24F, 112F, 400F, 20F, Gravity.START);

        AbsoluteLayout again = button("ЗАБРАТЬ", 200F, 40F, 0xFF175CFF);
        again.setOnClickListener(v -> {
            if (claimed) {
                closeToMenu();
            } else {
                CaseNetwork.claim(caseId);
            }
        });
        card.addView(again, at(200F, 40F, 130F, 156F));
        resultButton = again;

        // Grant only after the reel has finished, not on the initial click.
        CaseNetwork.claim(caseId);

        resultCard.setVisibility(View.VISIBLE);
        resultCard.setAlpha(0F);
        resultCard.setScaleX(0.86F);
        resultCard.setScaleY(0.86F);
        ValueAnimator in = MuiAnim.spring(ValueAnimator.ofFloat(0F, 1F));
        in.setDuration(360L);
        in.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            resultCard.setAlpha(Math.min(1F, p * 1.5F));
            resultCard.setScaleX(0.86F + 0.14F * p);
            resultCard.setScaleY(0.86F + 0.14F * p);
        });
        in.start();
    }

    private void closeToMenu() {
        ClientCases.removeListener(refresh);
        // ModernUI clicks run on its UI thread; creating/replacing a Minecraft screen there
        // touches RenderSystem and crashes. Bounce back to the render thread first.
        Minecraft.getInstance().execute(MuiDashboard::open);
    }

    private AbsoluteLayout button(String label, float w, float h, int color) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(color, d(10));
        button.setBackground(bg);
        TextView text = MuiUi.text(ctx, label, 14F * s, WHITE, MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        button.addView(text, at(w, h, 0F, 0F));
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
            v.setBackground(MuiUi.solid(in ? 0xFF1F6BFF : color, d(10)));
            return false;
        });
        return button;
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx,
                         icyllis.modernui.text.Typeface face, int color,
                         float x, float y, float w, float h, int gravity) {
        TextView tv = MuiUi.text(ctx, value, fontPx * s, color, face);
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
