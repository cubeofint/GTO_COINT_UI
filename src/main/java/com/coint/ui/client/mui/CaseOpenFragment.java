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
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
    private AbsoluteLayout rootPanel;    private CaseReelView reelView;
    private AbsoluteLayout resultCard;
    private TextView status;
    private boolean started;
    private boolean resultShown;
    private boolean claimed;
    private boolean spinClicked;
    private boolean closed;
    private int lastTickCell = -1;
    private AbsoluteLayout resultButton;
    private AbsoluteLayout showcaseView;
    private AbsoluteLayout spinButton;
    private TextView reelArrow;
    private TesseractView tesseractView;
    private CaseFxView fxView;

    private final Runnable refresh = () -> {
        if (root != null) root.post(this::onCasesChanged);
    };
    private final Runnable autoClose = this::closeToMenu;

    public CaseOpenFragment(String caseId) {
        this.caseId = caseId == null ? "" : caseId;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet state) {
        ctx = requireContext();
        root = new FrameLayout(ctx);
        root.setOnTouchListener((v, event) -> {
            if (resultShown && !closed) armAutoClose();
            return false;
        });
        root.setOnHoverListener((v, event) -> {
            if (resultShown && !closed) armAutoClose();
            return false;
        });
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        ClientCases.addListener(refresh);
        if (root != null) root.postDelayed(this::onCasesChanged, 250L);
    }

    @Override
    public void onStop() {
        ClientCases.removeListener(refresh);
        ClientCases.Result result = ClientCases.result();
        if (!claimed && result != null && caseId.equals(result.caseId())) {
            CaseNetwork.claim(caseId);   // do not leave a reserved reward behind
        }
        if (reelView != null) reelView.stop();
        if (fxView != null) fxView.setRunning(false);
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

        CaseDefinition def = CaseCatalog.byId(caseId);
        String name = def == null ? "КЕЙС" : def.name;

        tesseractView = new TesseractView(ctx);
        tesseractView.setGrade(def == null ? "common" : def.grade);
        panel.addView(tesseractView, at(900F, 520F, 100F, 50F));

        addText(panel, "Открытие кейса", 26F, MuiUi.alumniBold(), WHITE,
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

        // Full-panel spark layer: added before the reel so the cards always cover it.
        fxView = new CaseFxView(ctx);
        fxView.setGrade(def == null ? "common" : def.grade);
        fxView.setVisibility(View.GONE);
        panel.addView(fxView, at(940F, 470F, 80F, 82F));

        status = MuiUi.text(ctx, "Изучи награды и запусти прокрут", 14F * s, MUTED, MuiUi.alumni());
        status.setGravity(Gravity.CENTER);
        panel.addView(status, at(400F, 24F, 350F, 226F));

        reelView = new CaseReelView(ctx);
        reelView.setBackground(MuiUi.solid(0x66071122, d(14)));
        reelView.setVisibility(View.GONE);
        panel.addView(reelView, at(REEL_W, REEL_H, REEL_X, REEL_Y));

        List<ItemStack> reel = ClientCases.result() == null ? List.of()
                : ClientCases.result().reel();
        fillReel(reel, def);

        reelArrow = addText(panel, "▼", 18F, MuiUi.alumniBold(), CYAN,
                REEL_X + REEL_W / 2F - 20F, REEL_Y - 26F, 40F, 20F, Gravity.CENTER);
        reelArrow.setVisibility(View.GONE);

        showcaseView = buildShowcase(def);
        panel.addView(showcaseView, at(1020F, 420F, 40F, 96F));

        spinButton = button("Прокрутить", 280F, 54F, 0xFF175CFF);
        spinButton.setOnClickListener(v -> beginSpin());
        panel.addView(spinButton, at(280F, 54F, 410F, 526F));

        AbsoluteLayout close = button("✕", 44F, 34F, 0xFF14233D);
        close.setOnClickListener(v -> closeToMenu());
        panel.addView(close, at(44F, 34F, PANEL_W - 70F, 20F));

        resultCard = new AbsoluteLayout(ctx);
        resultCard.setBackground(MuiUi.card(d(16), d(2)));
        resultCard.setVisibility(View.GONE);
        panel.addView(resultCard, at(440F, 280F, (PANEL_W - 440F) / 2F, 165F));

        AbsoluteLayout again = button("Забрать", 200F, 40F, 0xFF175CFF);
        again.setOnClickListener(v -> closeToMenu());
        resultCard.addView(again, at(200F, 40F, 120F, 156F));

        applySpinState();
        onCasesChanged();
    }

    /** Showcase (pre-spin) vs reel (spinning). */
    private void applySpinState() {
        boolean active = spinClicked || started || resultShown;
        if (showcaseView != null) showcaseView.setVisibility(active ? View.GONE : View.VISIBLE);
        if (spinButton != null) spinButton.setVisibility(active ? View.GONE : View.VISIBLE);
        if (reelView != null) reelView.setVisibility(active ? View.VISIBLE : View.GONE);
        if (reelArrow != null) reelArrow.setVisibility(active ? View.VISIBLE : View.GONE);
        // While the reward list is open the cube stays in the background, dimmed.
        if (tesseractView != null) tesseractView.setAlpha(active ? 1F : 0.35F);
        boolean fx = active && !resultShown;
        if (fxView != null) {
            fxView.setVisibility(fx ? View.VISIBLE : View.GONE);
            fxView.setRunning(fx);
        }
    }

    private void beginSpin() {
        if (spinClicked || started || resultShown || root == null) return;
        spinClicked = true;
        UiSounds.click();
        applySpinState();
        status.setText("Открываем...");
        status.setTextColor(MUTED);
        CaseNetwork.open(caseId);
    }

    private void onCasesChanged() {
        if (root == null) return;
        String error = ClientCases.error();
        if (error != null && !error.isBlank()) {
            status.setText(error);
            status.setTextColor(0xFFFF6B6B);
            if (!started && !resultShown) {
                spinClicked = false;
                applySpinState();
            }
            return;
        }
        String claimedCase = ClientCases.claimedCase();
        if (claimedCase != null && claimedCase.equals(caseId) && !claimed) {
            claimed = true;
            status.setText("Награда получена");
            status.setTextColor(0xFF2FE18A);
            if (resultButton != null && resultButton.getChildCount() > 0
                    && resultButton.getChildAt(0) instanceof TextView label) {
                label.setText("Закрыть");
            }
            return;
        }
        if (!spinClicked || started || resultShown) return;
        ClientCases.Result result = ClientCases.result();
        if (result == null || !caseId.equals(result.caseId())) return;
        if (result.reel().isEmpty()) return;
        if (reelView != null && reelView.isEmpty()) {
            fillReel(result.reel(), CaseCatalog.byId(caseId));
        }
        started = true;
        status.setText("Крутим...");
        if (root != null) root.postDelayed(this::startReel, 200L);
    }

    private AbsoluteLayout buildShowcase(CaseDefinition def) {
        AbsoluteLayout wrap = new AbsoluteLayout(ctx);
        if (def == null) return wrap;
        // Opaque backdrop: the rotating tesseract behind must not show through the reward cards.
        wrap.setBackground(MuiUi.solid(0xFF030D1D, d(16)));
        addText(wrap, "Содержимое кейса", 20F, MuiUi.alumniBold(), WHITE,
                0F, 6F, 1020F, 28F, Gravity.START);
        addText(wrap, "Шансы за один прокрут. Сначала смотри, потом крути.", 11F,
                MuiUi.alumni(), MUTED, 0F, 34F, 1020F, 18F, Gravity.START);

        int total = def.totalWeight();
        Map<String, List<CaseDefinition.Reward>> groups = new LinkedHashMap<>();
        groups.put("common", new ArrayList<>());
        groups.put("rare", new ArrayList<>());
        groups.put("legendary", new ArrayList<>());
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null || reward.weight <= 0) continue;
            groups.get(CaseCatalog.rewardRarity(reward, total)).add(reward);
            ItemIcons.warm(CaseCatalog.stack(reward.item, 1));
        }

        String[] tiers = {"common", "rare", "legendary"};
        float colW = 330F;
        float gap = 15F;
        float colH = 330F;
        float listW = colW - 16F;
        float rowH = 40F;

        for (int i = 0; i < tiers.length; i++) {
            String tier = tiers[i];
            int color = CaseCatalog.rewardColor(tier);
            List<CaseDefinition.Reward> rows = groups.get(tier);

            AbsoluteLayout col = new AbsoluteLayout(ctx);
            GradientDrawable bg = MuiUi.solid(0xCC071226, d(12));
            bg.setStroke(Math.max(1, d(1)), (0x55 << 24) | (color & 0xFFFFFF));
            col.setBackground(bg);
            wrap.addView(col, at(colW, colH, i * (colW + gap), 76F));

            double sum = 0D;
            for (CaseDefinition.Reward reward : rows) {
                sum += 100D * reward.weight / Math.max(1, total);
            }
            addText(col, CaseCatalog.rewardLabel(tier), 13F, MuiUi.alumniBold(), color,
                    12F, 10F, 200F, 20F, Gravity.START);
            addText(col, chanceText(sum), 13F, MuiUi.alumniBold(), color,
                    colW - 92F, 10F, 80F, 20F, Gravity.END);

            // Fixed row height + scroll: long pools never squash the text or overflow the card.
            ScrollView scroll = new ScrollView(ctx);
            scroll.setVerticalScrollBarEnabled(false);
            AbsoluteLayout list = new AbsoluteLayout(ctx);
            float listH = Math.max(rowH, rows.size() * rowH + 4F);
            scroll.addView(list, new FrameLayout.LayoutParams(d(listW), d(listH)));
            col.addView(scroll, at(listW, colH - 42F, 8F, 36F));

            for (int row = 0; row < rows.size(); row++) {
                CaseDefinition.Reward reward = rows.get(row);
                float lineH = rowH - 4F;

                AbsoluteLayout line = new AbsoluteLayout(ctx);
                line.setBackground(MuiUi.solid(row % 2 == 0 ? 0x5510203C : 0x330A172B, d(8)));
                list.addView(line, at(listW, lineH, 0F, row * rowH));

                ItemStack stack = CaseCatalog.stack(reward.item, 1);
                ImageView icon = new ImageView(ctx);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                ItemIcons.apply(icon, stack);
                line.addView(icon, at(26F, 26F, 6F, (lineH - 26F) / 2F));

                addText(line, stack.isEmpty() ? reward.item : stack.getHoverName().getString(),
                        10.5F, MuiUi.alumniBold(), WHITE,
                        38F, 3F, listW - 38F - 70F, 17F, Gravity.START);
                String amount = reward.min == reward.max ? "\u00d7" + reward.min
                        : "\u00d7" + Math.min(reward.min, reward.max) + "\u2013"
                        + Math.max(reward.min, reward.max);
                addText(line, amount, 9F, MuiUi.alumni(), MUTED,
                        38F, 19F, listW - 38F - 70F, 14F, Gravity.START);
                addText(line, chanceText(100D * reward.weight / Math.max(1, total)),
                        12F, MuiUi.alumniBold(), color,
                        listW - 62F, 0F, 54F, lineH, Gravity.END);
            }
        }
        return wrap;
    }

    private static String chanceText(double pct) {
        if (pct >= 10D) return Math.round(pct) + "%";
        return String.format(Locale.ROOT, "%.1f%%", pct).replace('.', ',');
    }

    /** Fills the reel after the packet arrives, even if the screen was built before it. */
    private void fillReel(List<ItemStack> reel, CaseDefinition def) {
        if (reelView == null) return;
        int index = ClientCases.result() == null ? 40 : ClientCases.result().index();
        reelView.setReel(reel, index, rarityMap(def));
    }

    private static Map<String, String> rarityMap(CaseDefinition def) {
        Map<String, String> map = new HashMap<>();
        if (def == null) return map;
        int total = def.totalWeight();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null) continue;
            map.put(reward.item, CaseCatalog.rewardRarity(reward, total));
        }
        return map;
    }

    private static String rarityOf(CaseDefinition def, ItemStack stack) {
        if (def == null || stack == null || stack.isEmpty()) return "common";
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return "common";
        return rarityMap(def).getOrDefault(id.toString(), "common");
    }

    private void startReel() {
        ClientCases.Result result = ClientCases.result();
        if (result == null || reelView == null || root == null) return;
        com.coint.ui.CointUiMod.LOGGER.info("[Cases] reel start index={} cells={}",
                result.index(), result.reel().size());
        CaseDefinition def = CaseCatalog.byId(result.caseId());
        reelView.setSuspense("legendary".equals(rarityOf(def, result.reward())));
        status.setText("Крутим...");
        reelView.start(7600L, () -> {
            com.coint.ui.CointUiMod.LOGGER.info("[Cases] reel end, showing result");
            showResult(result);
        }, cell -> UiSounds.caseTick(0.8F + 1.1F * cell
                / Math.max(1F, result.reel().size() - 1F)));
        root.postDelayed(() -> showResult(result), 8300L);
    }

    /** Waits until all reel icons are baked, so the reel never freezes on the first frame. */
    private static boolean iconsReady(List<ItemStack> reel) {
        for (ItemStack stack : reel) {
            if (!ItemIcons.ready(stack)) return false;
        }
        return true;
    }

    private void showResult(ClientCases.Result result) {
        if (resultShown || root == null || closed) return;
        resultShown = true;
        claimed = false;
        if (fxView != null) {
            fxView.setRunning(false);
            fxView.setVisibility(View.GONE);
        }
        status.setText("Забираем награду...");
        status.setTextColor(MUTED);
        UiSounds.reward();

        resultCard.removeAllViews();
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        resultCard.addView(card, at(440F, 280F, 0F, 0F));

        ItemSurface icon = new ItemSurface(ctx, result.reward());
        icon.setShowCount(false);
        card.addView(icon, at(84F, 84F, 178F, 12F));

        CaseDefinition def = CaseCatalog.byId(result.caseId());
        int color = def == null ? GOLD : CaseCatalog.gradeColor(def.grade);
        GradientDrawable resultBg = MuiUi.card(d(16), d(2));
        resultBg.setStroke(Math.max(1, d(2)), (0xCC << 24) | (color & 0xFFFFFF));
        resultCard.setBackground(resultBg);

        addText(card, "Твоя награда", 11F, MuiUi.alumniBold(), MUTED,
                20F, 100F, 400F, 18F, Gravity.CENTER);
        addText(card, result.reward().getHoverName().getString(), 17F, MuiUi.alumniBold(), WHITE,
                20F, 118F, 400F, 26F, Gravity.CENTER);
        addText(card, "\u00d7" + result.reward().getCount(), 26F, MuiUi.alumniBold(), color,
                20F, 146F, 400F, 28F, Gravity.CENTER);
        addText(card, "Осталось кейсов: " + result.remaining(), 12F, MuiUi.alumni(), MUTED,
                20F, 178F, 400F, 18F, Gravity.CENTER);

        AbsoluteLayout again = button("Закрыть", 220F, 40F, 0xFF175CFF);
        again.setOnClickListener(v -> closeToMenu());
        card.addView(again, at(220F, 40F, 110F, 208F));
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
        armAutoClose();
    }

    /** Result screen: return to the cases tab after 15 s without any input. */
    private void armAutoClose() {
        if (root == null) return;
        root.removeCallbacks(autoClose);
        root.postDelayed(autoClose, 15000L);
    }

    private void disarmAutoClose() {
        if (root != null) root.removeCallbacks(autoClose);
    }

    private void closeToMenu() {
        if (closed) return;
        closed = true;
        disarmAutoClose();
        ClientCases.removeListener(refresh);
        // ModernUI clicks run on its UI thread; creating/replacing a Minecraft screen there
        // touches RenderSystem and crashes. Bounce back to the render thread first.
        Minecraft.getInstance().execute(MuiDashboard::openCases);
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

    private TextView addText(AbsoluteLayout parent, String value, float fontPx,
                             icyllis.modernui.text.Typeface face, int color,
                             float x, float y, float w, float h, int gravity) {
        TextView tv = MuiUi.text(ctx, value, fontPx * s, color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, d(w));
        parent.addView(tv, at(w, h, x, y));
        return tv;
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }
}
