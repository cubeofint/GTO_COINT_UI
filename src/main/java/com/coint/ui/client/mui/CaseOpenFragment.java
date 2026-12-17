package com.coint.ui.client.mui;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.client.ClientCases;
import com.coint.ui.client.L10n;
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
    private static final float PANEL_H = 690F;
    private static final float PANEL_X = (DW - PANEL_W) / 2F;
    private static final float PANEL_Y = (DH - PANEL_H) / 2F;

    private static final float REEL_W = 800F;
    private static final float REEL_H = 150F;
    private static final float REEL_X = 150F;
    private static final float REEL_Y = 330F;
    private static final float CELL_W = 110F;
    private static final float CELL_H = 140F;

    private static final int GRID_COLS = 7;
    private static final float TILE = 132F;
    private static final float TILE_GAP = 10F;

    /** One breathing aura on a contents tile; strength depends on the drop rarity. */
    private static final class TileGlow {
        final View view;
        final float base;
        final float amp;
        final float phase;

        TileGlow(View view, float base, float amp, float phase) {
            this.view = view;
            this.base = base;
            this.amp = amp;
            this.phase = phase;
        }
    }

    private final List<TileGlow> tileGlows = new ArrayList<>();
    private ValueAnimator tileGlowAnim;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GOLD = 0xFFFFD166;

    private final String caseId;
    private Context ctx;
    private float s = 1F;
    private FrameLayout root;
    private AbsoluteLayout rootPanel;
    private AbsoluteLayout inventoryToast;
    private CaseReelView reelView;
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
    private AbsoluteLayout guaranteeView;
    private AbsoluteLayout spinButton;
    private TextView reelArrow;
    private TesseractView tesseractView;
    private ImageView caseArtView;
    private CaseFxView fxView;
    private CaseRevealFxView revealFx;
    private TooltipSurface tooltipSurface;
    private TextView buyLink;
    private TextView skipHint;
    private boolean skipRequested;
    private int lastRemaining = -1;
    private Runnable pendingStart;
    private Runnable pendingResult;
    private TextView guaranteeText;
    private final java.util.List<View> guaranteeSegments = new java.util.ArrayList<>();
    private int theme = 0xFF2F6BD8;
    private float panelH = 590F;

    private final Runnable refresh = () -> {
        if (root != null) root.post(this::onCasesChanged);
    };
    private final Runnable autoClose = this::finishResult;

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
        cancelPending();
        ClientCases.Result result = ClientCases.result();
        if (!claimed && result != null && caseId.equals(result.caseId())) {
            CaseNetwork.claim(caseId);   // do not leave a reserved reward behind
        }
        if (reelView != null) reelView.stop();
        if (fxView != null) fxView.setRunning(false);
        if (revealFx != null) {
            revealFx.stop();
            revealFx = null;
        }
        stopTileGlow();
        super.onStop();
    }

    private void rebuild() {
        root.removeAllViews();
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels > 0 ? dm.widthPixels : Minecraft.getInstance().getWindow().getWidth();
        int vh = dm.heightPixels > 0 ? dm.heightPixels : Minecraft.getInstance().getWindow().getHeight();
        s = Math.min(vw / DW, vh / DH) * com.coint.ui.client.ClientPrefs.uiScale();
        if (s <= 0F) s = 1F;

        CaseDefinition def = CaseCatalog.byId(caseId);
        String name = def == null ? "КЕЙС" : def.name;
        theme = def == null ? 0xFF2F6BD8 : CaseCatalog.gradeColor(def.grade);

        float gridH = contentGridHeight(def);
        panelH = Math.max(590F, 246F + gridH + 24F);
        float panelX = (DW - PANEL_W) / 2F;
        float panelY = (DH - panelH) / 2F;

        root.setBackground(MuiUi.solid(withAlpha(mix(theme, 0xFF03070E, 0.88F), 0xD0), 0F));

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        rootPanel = panel;
        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{withAlpha(theme, 0xDD), mix(theme, 0xFF0A1524, 0.7F)});
        edge.setCornerRadius(d(24));
        panel.setBackground(edge);
        View fill = new View(ctx);
        fill.setBackground(MuiUi.gradient(mix(theme, 0xFF07101E, 0.86F), 0xFF03070E, d(23)));
        panel.addView(fill, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(panelH) - 2, 1, 1));
        canvas.addView(panel, at(PANEL_W, panelH, panelX, panelY));

        tesseractView = new TesseractView(ctx);
        tesseractView.setGrade(def == null ? "common" : def.grade);
        panel.addView(tesseractView, at(900F, 520F, 100F, 50F));

        addText(panel, "Открытие кейса", 26F, MuiUi.alumniBold(), WHITE,
                52F, 20F, 600F, 34F, Gravity.START);
        addText(panel, name, 16F, MuiUi.alumni(), CYAN,
                52F, 54F, 600F, 22F, Gravity.START);

        if (def != null) {
            ImageDrawable art = CasesTabView.caseArt(CaseCatalog.artFile(def));
            if (art != null) {
                ImageView artView = new ImageView(ctx);
                artView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                artView.setImageDrawable(art);
                panel.addView(artView, at(170F, 150F, 858F, 24F));
                caseArtView = artView;
            }
        }

        // Full-panel spark layer: added before the reel so the cards always cover it.
        fxView = new CaseFxView(ctx);
        fxView.setGrade(def == null ? "common" : def.grade);
        fxView.setVisibility(View.GONE);
        panel.addView(fxView, at(940F, 470F, 80F, 82F));

        status = MuiUi.text(ctx, "", 13F * s, MUTED, MuiUi.alumni());
        status.setGravity(Gravity.CENTER);
        panel.addView(status, at(PANEL_W, 20F, 0F, 198F));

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

        guaranteeView = buildGuarantee(def);
        panel.addView(guaranteeView, at(500F, 100F, 52F, 94F));

        showcaseView = buildContentGrid(def);
        panel.addView(showcaseView, at(996F, contentGridHeight(def), 52F, 246F));

        spinButton = button("ОТКРЫТЬ", 260F, 54F, 0xFF175CFF);
        spinButton.setOnClickListener(v -> beginSpin());
        panel.addView(spinButton, at(260F, 54F, 586F, 98F));

        updateSpinButton();

        AbsoluteLayout close = button("✕", 44F, 34F, 0xFF14233D);
        close.setOnClickListener(v -> closeToMenu());
        panel.addView(close, at(44F, 34F, PANEL_W - 70F, 20F));

        resultCard = new AbsoluteLayout(ctx);
        resultCard.setVisibility(View.GONE);
        panel.addView(resultCard, at(640F, 470F, (PANEL_W - 640F) / 2F, (panelH - 470F) / 2F));

        skipHint = addText(panel, "ПРОБЕЛ — пропустить анимацию", 10.5F, MuiUi.alumniBold(), MUTED,
                0F, panelH - 34F, PANEL_W, 20F, Gravity.CENTER);
        skipHint.setVisibility(View.GONE);

        if (tooltipSurface == null) {
            tooltipSurface = new TooltipSurface(ctx);
        } else if (tooltipSurface.getParent() instanceof ViewGroup oldParent) {
            oldParent.removeView(tooltipSurface);
        }
        tooltipSurface.setStack(ItemStack.EMPTY);
        tooltipSurface.setUiScale(s);
        root.addView(tooltipSurface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        applySpinState();
        onCasesChanged();
    }

    /** Showcase (pre-spin) vs reel (spinning). */
    private void applySpinState() {
        boolean active = spinClicked || started || resultShown;
        boolean showReel = active && !resultShown;
        if (showcaseView != null) showcaseView.setVisibility(active ? View.GONE : View.VISIBLE);
        if (spinButton != null) spinButton.setVisibility(active ? View.GONE : View.VISIBLE);
        if (guaranteeView != null) guaranteeView.setVisibility(active ? View.GONE : View.VISIBLE);
        if (buyLink != null) buyLink.setVisibility(active ? View.GONE : View.VISIBLE);
        if (caseArtView != null) caseArtView.setVisibility(active ? View.GONE : View.VISIBLE);
        if (reelView != null) reelView.setVisibility(showReel ? View.VISIBLE : View.GONE);
        if (reelArrow != null) reelArrow.setVisibility(showReel ? View.VISIBLE : View.GONE);
        if (skipHint != null) skipHint.setVisibility(showReel ? View.VISIBLE : View.GONE);
        if (status != null) status.setVisibility(active && !resultShown ? View.VISIBLE : View.GONE);
        // While the reward list is open the cube stays in the background, dimmed.
        if (tesseractView != null) {
            tesseractView.setAlpha(resultShown ? 0.25F : active ? 0.9F : 0.22F);
        }
        boolean fx = active && !resultShown;
        if (fxView != null) {
            fxView.setVisibility(fx ? View.VISIBLE : View.GONE);
            fxView.setRunning(fx);
        }
    }

    private void updateSpinButton() {
        if (spinButton == null || spinButton.getChildCount() == 0) return;
        int count = ClientCases.count(caseId);
        if (spinButton.getChildAt(0) instanceof TextView label) {
            label.setText("ОТКРЫТЬ (" + count + ")");
            label.setTextColor(count > 0 ? WHITE : MUTED);
        }
        spinButton.setAlpha(count > 0 ? 1F : 0.55F);
        if (count <= 0 && status != null && !spinClicked
                && (status.getText() == null || status.getText().isEmpty())) {
            status.setText("Предпросмотр лута — кейсов нет, открой карточку для просмотра");
            status.setTextColor(MUTED);
            status.setVisibility(View.VISIBLE);
        }
    }

    private void beginSpin() {
        if (spinClicked || started || resultShown || root == null) return;
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) {
            if (status != null) {
                status.setText("Кейсы открываются только на домашнем сервере");
                status.setTextColor(0xFFFFA53A);
                status.setVisibility(View.VISIBLE);
            }
            return;
        }
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (!hasInventorySpace(def)) {
            showInventoryFullToast();
            status.setText("Инвентарь полон — освободите место");
            status.setTextColor(0xFFFF6B6B);
            status.setVisibility(View.VISIBLE);
            return;
        }
        spinClicked = true;
        UiSounds.click();
        applySpinState();
        status.setText("Открываем...");
        status.setTextColor(MUTED);
        status.setVisibility(View.VISIBLE);
        CaseNetwork.open(caseId);
    }

    /**
     * True when every possible item reward of the case can still fit into the player's
     * inventory. Non-item rewards (cosmetic/privilege) do not need a slot and are ignored.
     */
    private boolean hasInventorySpace(CaseDefinition def) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || def == null || def.pool == null) return true;
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null || reward.weight <= 0) continue;
            if (!CaseCatalog.KIND_ITEM.equals(CaseCatalog.rewardKind(reward))) continue;
            int count = Math.max(1, Math.min(64, Math.max(reward.min, reward.max)));
            ItemStack stack = CaseCatalog.stack(reward, count);
            if (stack.isEmpty()) continue;
            if (!canFit(mc.player.getInventory(), stack)) return false;
        }
        return true;
    }

    private static boolean canFit(net.minecraft.world.entity.player.Inventory inventory, ItemStack stack) {
        if (stack.isEmpty()) return true;
        int remaining = stack.getCount();
        int max = Math.max(1, stack.getMaxStackSize());
        // Main inventory only (0..35): Inventory#add does not grant into the offhand.
        for (int i = 0; i < 36 && remaining > 0; i++) {
            ItemStack slot = inventory.getItem(i);
            if (slot.isEmpty()) {
                remaining -= max;
            } else if (ItemStack.isSameItemSameTags(slot, stack)) {
                remaining -= Math.min(remaining, Math.max(0, max - slot.getCount()));
            }
        }
        return remaining <= 0;
    }

    /** In-panel warning card, same look as the battle-pass "inventory full" popup. */
    private void showInventoryFullToast() {
        if (rootPanel == null) return;
        if (inventoryToast != null && inventoryToast.getParent() instanceof ViewGroup old) {
            old.removeView(inventoryToast);
            inventoryToast = null;
        }
        AbsoluteLayout popup = new AbsoluteLayout(ctx);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF17243F, 0xFF0A1222});
        bg.setCornerRadius(d(16));
        bg.setStroke(Math.max(1, d(2)), 0xFFFFD166);
        popup.setBackground(bg);

        View disc = new View(ctx);
        disc.setBackground(MuiUi.solid(0xFFFFD166, d(28)));
        popup.addView(disc, at(56F, 56F, 20F, 20F));
        popup.addView(new VectorIcon(ctx, VectorIcon.LOCK, 0xFF1A1200, d(30F)),
                at(30F, 30F, 33F, 33F));

        addText(popup, L10n.tr("coint_ui.cases.full.title"), 17F, MuiUi.alumni(), 0xFFA9BEE2,
                92F, 12F, 340F, 22F, Gravity.START);
        addText(popup, L10n.tr("coint_ui.cases.full.text"), 20F, MuiUi.alumniBold(), WHITE,
                92F, 42F, 344F, 32F, Gravity.START);

        popup.setAlpha(0F);
        popup.setTranslationY(d(16));
        float popupW = 460F;
        float popupH = 96F;
        rootPanel.addView(popup, at(popupW, popupH,
                (PANEL_W - popupW) / 2F, Math.max(0F, panelH - popupH - 28F)));
        inventoryToast = popup;
        UiSounds.questComplete();

        ValueAnimator in = ValueAnimator.ofFloat(0F, 1F);
        in.setDuration(220L);
        in.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            popup.setAlpha(p);
            popup.setTranslationY(d(16) * (1F - p));
        });
        in.start();

        if (root != null) {
            root.postDelayed(() -> {
                ValueAnimator out = ValueAnimator.ofFloat(1F, 0F);
                out.setDuration(300L);
                out.addUpdateListener(a -> popup.setAlpha((float) a.getAnimatedValue()));
                out.start();
                root.postDelayed(() -> {
                    if (popup.getParent() instanceof ViewGroup vg) vg.removeView(popup);
                    if (inventoryToast == popup) inventoryToast = null;
                }, 340L);
            }, 2400L);
        }
    }

    private void onCasesChanged() {
        if (root == null) return;
        updateSpinButton();
        updateGuarantee();
        String error = ClientCases.error();
        if (error != null && !error.isBlank()) {
            if (!started && !resultShown) {
                spinClicked = false;
                applySpinState();
            }
            if (error.toLowerCase(Locale.ROOT).contains("нвентар")) {
                showInventoryFullToast();
            }
            status.setText(error);
            status.setTextColor(0xFFFF6B6B);
            status.setVisibility(View.VISIBLE);
            return;
        }
        String claimedCase = ClientCases.claimedCase();
        if (claimedCase != null && claimedCase.equals(caseId) && !claimed) {
            claimed = true;
            status.setText("Награда получена");
            status.setTextColor(0xFF2FE18A);
            if (resultButton != null && resultButton.getChildCount() > 0
                    && resultButton.getChildAt(0) instanceof TextView label) {
                label.setText(lastRemaining > 0 ? "ПРОДОЛЖИТЬ" : "ЗАКРЫТЬ");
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
        if (skipRequested) {
            skipRequested = false;
            started = true;
            if (reelView != null) reelView.finish();
            showResult(result);
            return;
        }
        started = true;
        status.setText("Крутим...");
        pendingStart = this::startReel;
        if (root != null) root.postDelayed(pendingStart, 200L);
    }

    private AbsoluteLayout buildGuarantee(CaseDefinition def) {
        AbsoluteLayout box = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(mix(theme, 0xFF07101E, 0.9F), 0xFF05090F, d(14));
        bg.setStroke(Math.max(1, d(1)), 0x66FFD166);
        box.setBackground(bg);

        boolean caseGuaranteeOff = !CaseCatalog.GUARANTEE_ENABLED
                || (def != null && !def.guarantee);
        if (caseGuaranteeOff) {
            addText(box, "ШАНСЫ", 9.5F, MuiUi.alumniBold(), GOLD,
                    16F, 6F, 200F, 14F, Gravity.START);
            addText(box, "Мифик " + rarityPercent(def, "mystical")
                            + "% · Легендарный " + rarityPercent(def, "legendary") + "%",
                    12F, MuiUi.alumniBold(), WHITE, 16F, 22F, 460F, 20F, Gravity.START);
            addText(box, def != null && !def.guarantee
                            ? "гарант отключён для этого кейса"
                            : "остальные награды — равномерно по количеству",
                    9F, MuiUi.alumni(), MUTED, 16F, 42F, 460F, 14F, Gravity.START);
            guaranteeText = addText(box, "шансы по весам наград",
                    11F, MuiUi.alumniBold(), CYAN, 16F, 58F, 240F, 16F, Gravity.START);
            guaranteeSegments.clear();
            return box;
        }

        int limit = com.coint.ui.cases.CaseService.GUARANTEE_OPENS;
        int pity = def == null ? 0 : ClientCases.pity(def.id);
        boolean has = def != null && hasLegendary(def);
        boolean armed = has && pity >= limit - 1;
        int shownPity = armed ? limit : Math.min(pity, limit);

        addText(box, "ГАРАНТ", 9.5F, MuiUi.alumniBold(), GOLD,
                16F, 6F, 200F, 14F, Gravity.START);
        addText(box, has ? "Из каждого " + limit + "-го кейса" : "Легендарных наград нет",
                12F, MuiUi.alumniBold(), WHITE, 16F, 22F, 460F, 20F, Gravity.START);
        addText(box, has ? "гарантированно выпадет мифический предмет" : "гарант не применяется",
                9F, MuiUi.alumni(), MUTED, 16F, 42F, 460F, 14F, Gravity.START);
        guaranteeText = addText(box, has ? "Прогресс гаранта: " + shownPity + "/" + limit : "—",
                11F, MuiUi.alumniBold(),
                has ? (armed ? GOLD : CYAN) : MUTED,
                16F, 58F, 240F, 16F, Gravity.START);

        guaranteeSegments.clear();
        float segGap = 3F;
        float segW = (468F - segGap * (limit - 1)) / limit;
        for (int i = 0; i < limit; i++) {
            View dot = new View(ctx);
            dot.setBackground(MuiUi.solid(i < shownPity ? 0xFFFFD166 : 0xFF14233D, d(3)));
            box.addView(dot, at(segW, 7F, 16F + i * (segW + segGap), 78F));
            guaranteeSegments.add(dot);
        }
        return box;
    }

    private static int rarityPercent(CaseDefinition def, String rarity) {
        if (def == null) return 0;
        int total = def.totalWeight();
        if (total <= 0) return 0;
        int amount = 0;
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null || reward.weight <= 0) continue;
            if (rarity.equals(CaseCatalog.rewardRarity(reward, total))) amount += reward.weight;
        }
        return Math.round(100F * amount / total);
    }

    /** Refresh the guarantee counter/segments from the last synced case list. */
    private void updateGuarantee() {
        if (guaranteeText == null) return;
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (!CaseCatalog.GUARANTEE_ENABLED || (def != null && !def.guarantee)) return;
        int limit = com.coint.ui.cases.CaseService.GUARANTEE_OPENS;
        int pity = ClientCases.pity(caseId);
        boolean has = def != null && CaseCatalog.hasLegendary(def);
        boolean armed = has && pity >= limit - 1;
        int shownPity = armed ? limit : Math.min(pity, limit);
        guaranteeText.setText(has
                ? "Прогресс гаранта: " + shownPity + "/" + limit
                : "-");
        guaranteeText.setTextColor(has ? (armed ? GOLD : CYAN) : MUTED);
        for (int i = 0; i < guaranteeSegments.size(); i++) {
            guaranteeSegments.get(i).setBackground(
                    MuiUi.solid(has && i < shownPity ? 0xFFFFD166 : 0xFF14233D, d(3)));
        }
    }

    private static boolean hasLegendary(CaseDefinition def) {
        return CaseCatalog.hasLegendary(def);
    }

    private static int rarityRank(String rarity) {
        return switch (rarity == null ? "common" : rarity) {
            case "mystical" -> 5;
            case "legendary" -> 4;
            case "epic" -> 3;
            case "rare" -> 2;
            case "uncommon" -> 1;
            default -> 0;
        };
    }

    private float contentGridHeight(CaseDefinition def) {
        if (def == null) return 52F;
        int count = 0;
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward != null && reward.weight > 0
                    && !CaseCatalog.stack(reward, 1).isEmpty()) {
                count++;
            }
        }
        int rows = Math.max(1, (count + GRID_COLS - 1) / GRID_COLS);
        float body = Math.min(340F, rows * (TILE + TILE_GAP));
        return 46F + body + 6F;
    }

    /** Grid of every possible reward; frame colour = drop rarity. */
    private AbsoluteLayout buildContentGrid(CaseDefinition def) {
        AbsoluteLayout wrap = new AbsoluteLayout(ctx);
        if (def == null) return wrap;
        wrap.setBackground(MuiUi.gradient(mix(theme, 0xFF07101E, 0.78F), 0xFF05090F, d(16)));
        addText(wrap, "СОДЕРЖИМОЕ КЕЙСА", 20F, MuiUi.alumniBold(), WHITE,
                18F, 4F, 960F, 26F, Gravity.START);
        addText(wrap, "Наведи на предмет: редкость, шанс и количество", 10F,
                MuiUi.alumni(), MUTED, 18F, 26F, 960F, 16F, Gravity.START);

        int total = def.totalWeight();
        List<CaseDefinition.Reward> rewards = new ArrayList<>();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null || reward.weight <= 0) continue;
            if (CaseCatalog.stack(reward, 1).isEmpty()) continue;
            rewards.add(reward);
        }
        rewards.sort((a, b) -> {
            int byRarity = Integer.compare(
                    rarityRank(CaseCatalog.rewardRarity(b, total)),
                    rarityRank(CaseCatalog.rewardRarity(a, total)));
            return byRarity != 0 ? byRarity : Integer.compare(b.weight, a.weight);
        });

        float gridW = GRID_COLS * TILE + (GRID_COLS - 1) * TILE_GAP;
        float gridX = (996F - gridW) / 2F;
        int rows = Math.max(1, (rewards.size() + GRID_COLS - 1) / GRID_COLS);
        float contentH = rows * (TILE + TILE_GAP);
        float bodyH = Math.min(340F, contentH);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        AbsoluteLayout grid = new AbsoluteLayout(ctx);
        scroll.addView(grid, new FrameLayout.LayoutParams(d(996F), d(contentH)));
        wrap.addView(scroll, at(996F, bodyH, 0F, 46F));

        for (int i = 0; i < rewards.size(); i++) {
            CaseDefinition.Reward reward = rewards.get(i);
            String rarity = CaseCatalog.rewardRarity(reward, total);
            int color = CaseCatalog.rewardColor(rarity);
            ItemStack stack = CaseCatalog.stack(reward, 1);
            ItemIcons.warm(stack);

            AbsoluteLayout tileView = new AbsoluteLayout(ctx);
            setTileBorder(tileView, color, false);
            float x = gridX + (i % GRID_COLS) * (TILE + TILE_GAP);
            float y = (i / GRID_COLS) * (TILE + TILE_GAP);
            grid.addView(tileView, at(TILE, TILE, x, y));

            // Thin grade accent on the top edge.
            GradientDrawable accentBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{withAlpha(color, 0x00), withAlpha(color, 0xFF),
                            withAlpha(color, 0x00)});
            accentBg.setCornerRadius(d(1));
            View accent = new View(ctx);
            accent.setBackground(accentBg);
            tileView.addView(accent, at(TILE - 44F, 2F, 22F, 3F));

            // Rarity aura: layered inner strokes along the frame, not a soft blob.
            AbsoluteLayout aura = new AbsoluteLayout(ctx);
            int[][] rings = switch (rarity) {
                case "legendary" -> new int[][]{{9, 0x22}, {5, 0x46}, {2, 0x92}};
                case "rare" -> new int[][]{{7, 0x1C}, {3, 0x44}};
                default -> new int[][]{{5, 0x16}};
            };
            for (int[] ring : rings) {
                aura.addView(glowRing(color, ring[0], ring[1]),
                        at(TILE - 2F, TILE - 2F, 1F, 1F));
            }
            tileView.addView(aura, at(TILE, TILE, 0F, 0F));
            if ("legendary".equals(rarity)) {
                tileGlows.add(new TileGlow(aura, 0.55F, 0.45F, i * 0.85F));
            } else if ("rare".equals(rarity)) {
                tileGlows.add(new TileGlow(aura, 0.72F, 0.28F, i * 0.85F));
            }

            // Legendary halo keeps breathing harder than the rest; no screen-sweeping band.

            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemIcons.apply(icon, stack);
            boolean privilegeCard = CaseCatalog.KIND_PRIVILEGE.equals(CaseCatalog.rewardKind(reward));
            float iconSize = privilegeCard ? 100F : 88F;
            float iconY = privilegeCard ? 0F : 8F;
            tileView.addView(icon, at(iconSize, iconSize, (TILE - iconSize) / 2F, iconY));

            // Grade gem in the corner: a rhombus reads at a glance while scrolling the pool.
            View gem = new View(ctx);
            gem.setBackground(MuiUi.solid(withAlpha(color, 0xFF), d(2)));
            gem.setRotation(45F);
            tileView.addView(gem, at(8F, 8F, TILE - 18F, 11F));

            String amount = reward.min == reward.max ? "\u00d7" + reward.min
                    : "\u00d7" + Math.min(reward.min, reward.max) + "\u2013"
                    + Math.max(reward.min, reward.max);
            addText(tileView, amount, 19F, MuiUi.alumniBold(), mix(color, 0xFFFFFFFF, 0.55F),
                    0F, TILE - 34F, TILE, 28F, Gravity.CENTER);

            final String label = stack.getHoverName().getString();
            final String rarityLabel = CaseCatalog.rewardLabel(rarity);

            tileView.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked()
                        != icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
                setTileBorder(tileView, color, in);
                if (tooltipSurface != null) {
                    if (in) {
                        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
                        lines.add(net.minecraft.network.chat.Component.literal(label));
                        for (String extra : tooltipLines(stack, 8)) {
                            lines.add(net.minecraft.network.chat.Component.literal(extra));
                        }
                        lines.add(net.minecraft.network.chat.Component.literal(rarityLabel));
                        lines.add(net.minecraft.network.chat.Component.literal(amount));
                        tooltipSurface.setText(lines);
                    } else {
                        tooltipSurface.setText(null);
                    }
                }
                return false;
            });
        }
        startTileGlow();
        return wrap;
    }

    /** One shared breathing animator drives every rare/legendary frame (cheap: alpha only). */
    private void startTileGlow() {
        stopTileGlow();
        if (tileGlows.isEmpty()) return;
        tileGlowAnim = ValueAnimator.ofFloat(0F, (float) (Math.PI * 2D));
        tileGlowAnim.setDuration(2600L);
        tileGlowAnim.setRepeatCount(ValueAnimator.INFINITE);
        tileGlowAnim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            for (TileGlow tg : tileGlows) {
                float wave = 0.5F + 0.5F * (float) Math.sin(p - tg.phase);
                tg.view.setAlpha(tg.base + tg.amp * wave);
            }
        });
        tileGlowAnim.start();
    }

    private View glowRing(int color, float width, int alpha) {
        GradientDrawable bg = MuiUi.solid(0x00000000, d(14));
        bg.setStroke(Math.max(1, d(width)), withAlpha(color, alpha));
        View ring = new View(ctx);
        ring.setBackground(bg);
        return ring;
    }

    private void stopTileGlow() {
        if (tileGlowAnim != null) {
            tileGlowAnim.cancel();
            tileGlowAnim = null;
        }
    }

    private void setTileBorder(AbsoluteLayout tile, int color, boolean hover) {
        int top = mix(color, 0xFF0E1C30, hover ? 0.30F : 0.54F);
        int bottom = mix(color, 0xFF05090F, 0.90F);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        bg.setCornerRadius(d(14));
        bg.setStroke(Math.max(1, d(hover ? 3 : 2)), withAlpha(color, hover ? 0xFF : 0xCC));
        tile.setBackground(bg);
    }

    private static int mix(int color, int target, float t) {
        t = Math.max(0F, Math.min(1F, t));
        int a = Math.round(((color >>> 24) & 255) + (((target >>> 24) & 255) - ((color >>> 24) & 255)) * t);
        int r = Math.round(((color >> 16) & 255) + (((target >> 16) & 255) - ((color >> 16) & 255)) * t);
        int g = Math.round(((color >> 8) & 255) + (((target >> 8) & 255) - ((color >> 8) & 255)) * t);
        int b = Math.round((color & 255) + ((target & 255) - (color & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int withAlpha(int color, int alpha) {
        return ((alpha & 255) << 24) | (color & 0xFFFFFF);
    }

    private static String chanceText(double pct) {
        if (pct >= 10D) return Math.round(pct) + "%";
        return String.format(Locale.ROOT, "%.1f%%", pct).replace('.', ',');
    }

    private static List<String> tooltipLines(ItemStack stack, int max) {
        List<String> out = new ArrayList<>();
        try {
            var lines = stack.getTooltipLines(Minecraft.getInstance().player,
                    net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            for (int i = 1; i < lines.size() && out.size() < max; i++) {
                String line = lines.get(i).getString().trim();
                if (!line.isEmpty()) out.add(line);
            }
        } catch (Throwable ignored) {
            // fall through to the placeholder
        }
        if (out.isEmpty()) out.add("Награда из кейса");
        return out;
    }

    /** Fills the reel after the packet arrives, even if the screen was built before it. */
    private void fillReel(List<ItemStack> reel, CaseDefinition def) {
        if (reelView == null) return;
        ClientCases.Result result = ClientCases.result();
        int index = result == null ? 40 : result.index();
        reelView.setReel(reel, index, rarityMap(def));
        if (fxView != null) fxView.setGuaranteed(result != null && result.guaranteed());
    }

    private static Map<String, String> rarityMap(CaseDefinition def) {
        Map<String, String> map = new HashMap<>();
        if (def == null) return map;
        int total = def.totalWeight();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null) continue;
            ItemStack stack = CaseCatalog.stack(reward, 1);
            map.put(CaseCatalog.stackRarityKey(stack), CaseCatalog.rewardRarity(reward, total));
        }
        return map;
    }

    private static String rarityOf(CaseDefinition def, ItemStack stack) {
        if (def == null || stack == null || stack.isEmpty()) return "common";
        return rarityMap(def).getOrDefault(CaseCatalog.stackRarityKey(stack), "common");
    }

    private void startReel() {
        if (resultShown || closed) return;
        ClientCases.Result result = ClientCases.result();
        if (result == null || reelView == null || root == null) return;
        com.coint.ui.CointUiMod.LOGGER.info("[Cases] reel start index={} cells={}",
                result.index(), result.reel().size());
        CaseDefinition def = CaseCatalog.byId(result.caseId());
        boolean legendary = "legendary".equals(rarityOf(def, result.reward()));
        long duration = legendary ? 7000L : 6200L;
        if (fxView != null) fxView.setGuaranteed(result.guaranteed());
        status.setText("Крутим...");
        reelView.start(duration, () -> {
            com.coint.ui.CointUiMod.LOGGER.info("[Cases] reel end, showing result");
            showResult(result);
        }, cell -> UiSounds.caseTick(0.8F + 1.1F * cell
                / Math.max(1F, result.reel().size() - 1F)));
        pendingResult = () -> showResult(result);
        root.postDelayed(pendingResult, duration + 4000L);
    }

    /** Waits until all reel icons are baked, so the reel never freezes on the first frame. */
    private static boolean iconsReady(List<ItemStack> reel) {
        for (ItemStack stack : reel) {
            if (!ItemIcons.ready(stack)) return false;
        }
        return true;
    }

    /** Running orbit animations of the reveal screen. */
    private final java.util.List<ValueAnimator> orbitAnims = new java.util.ArrayList<>();

    private void stopOrbits() {
        for (ValueAnimator anim : orbitAnims) anim.cancel();
        orbitAnims.clear();
        if (revealFx != null) {
            revealFx.stop();
            revealFx = null;
        }
    }

    /** Brief full-screen rarity-coloured flash when the winning card appears. */
    private void flashRarity(int color, String rarity) {
        if (root == null) return;
        int alpha = switch (rarity == null ? "common" : rarity.toLowerCase(Locale.ROOT)) {
            case "mystical" -> 0x4C;
            case "legendary" -> 0x3C;
            case "epic" -> 0x2E;
            case "rare" -> 0x22;
            case "uncommon" -> 0x1A;
            default -> 0x14;
        };
        View flash = new View(ctx);
        flash.setBackground(MuiUi.solid(withAlpha(color, alpha), d(0)));
        flash.setClickable(false);
        flash.setFocusable(false);
        root.addView(flash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ValueAnimator anim = ValueAnimator.ofFloat(1F, 0F);
        anim.setDuration(com.coint.ui.client.ClientPrefs.motionFx() ? 480L : 160L);
        anim.setInterpolator(MuiAnim.EASE_OUT);
        anim.addUpdateListener(a -> flash.setAlpha((float) a.getAnimatedValue()));
        anim.start();
        root.postDelayed(() -> {
            if (flash.getParent() instanceof ViewGroup vg) vg.removeView(flash);
        }, 520L);
    }

    /**
     * Reward names can carry legacy colour codes ({@code §bHV§r}) plus characters outside the
     * printable ranges (encoding leftovers). Keep colour codes, drop the garbage, and let
     * McText turn the codes into coloured spans so "(§bHV§r)" renders as a coloured HV.
     */
    private static CharSequence cleanRewardName(net.minecraft.world.item.ItemStack stack) {
        String raw = stack.getHoverName().getString();
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c == '§' || c == '&') && i + 1 < raw.length()
                    && Character.isLetterOrDigit(raw.charAt(i + 1))) {
                out.append(c).append(raw.charAt(i + 1));
                i++;
                continue;
            }
            boolean ok = (c >= 'А' && c <= 'я') || c == 'Ё' || c == 'ё'
                    || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || " .,:;!?()[]{}«»\"'%-—–/+&*#№_".indexOf(c) >= 0;
            if (ok) out.append(c);
        }
        String cleaned = out.toString().replaceAll("\\s{2,}", " ").trim();
        if (cleaned.isEmpty()) {
            return stack.getItem().getDescription().getString();
        }
        if (cleaned.length() * 100 / Math.max(1, raw.length()) < 55) {
            return stack.getItem().getDescription().getString();
        }
        return McText.format(cleaned);
    }

    private String rarityLabel(String rarity) {
        if (rarity == null) return "обычный";
        return switch (rarity.toLowerCase(java.util.Locale.ROOT)) {
            case "mystical" -> "мифический";
            case "legendary" -> "легендарный";
            case "epic" -> "эпический";
            case "rare" -> "редкий";
            case "uncommon" -> "необычный";
            default -> "обычный";
        };
    }

    private void showResult(ClientCases.Result result) {
        cancelPending();
        if (resultShown || root == null || closed) return;
        resultShown = true;
        skipRequested = false;
        claimed = false;
        lastRemaining = result.remaining();
        if (fxView != null) {
            fxView.setRunning(false);
            fxView.setVisibility(View.GONE);
        }
        status.setText("Забираем награду...");
        status.setTextColor(MUTED);
        status.setVisibility(View.VISIBLE);
        UiSounds.reward();
        applySpinState();
        status.setVisibility(View.GONE);

        resultCard.removeAllViews();
        resultCard.setBackground(null);
        resultCard.setClickable(true);
        resultCard.setOnClickListener(v -> finishResult());

        CaseDefinition def = CaseCatalog.byId(result.caseId());
        String rarity = rarityOf(def, result.reward());
        int color = CaseCatalog.rewardColor(rarity);

        // Soft rarity bloom behind the card (the "event horizon" glow), breathing slowly.
        View bloom = new View(ctx);
        GradientDrawable bloomBg = MuiUi.gradient(withAlpha(color, 0x77), 0x00000000, d(120));
        bloom.setBackground(bloomBg);
        resultCard.addView(bloom, at(640F, 470F, 0F, 0F));
        if (com.coint.ui.client.ClientPrefs.motionFx()) {
            ValueAnimator breathe = ValueAnimator.ofFloat(0F, 1F);
            breathe.setDuration(2600L);
            breathe.setRepeatCount(ValueAnimator.INFINITE);
            breathe.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                bloom.setAlpha(0.58F + 0.42F * (0.5F + 0.5F * (float) Math.sin(t * Math.PI * 2.0D)));
            });
            orbitAnims.add(breathe);
            breathe.start();
        }

        // Rarity-coloured rays/sparkles/sheen behind the reward card.
        revealFx = new CaseRevealFxView(ctx);
        revealFx.setColor(color);
        resultCard.addView(revealFx, at(640F, 470F, 0F, 0F));
        revealFx.start();

        // Quantum-style orbits: two thin rotated rings around the reward card.
        AbsoluteLayout orbits = new AbsoluteLayout(ctx);
        resultCard.addView(orbits, at(640F, 470F, 0F, 0F));
        for (int i = 0; i < 3; i++) {
            View line = new View(ctx);
            line.setBackground(MuiUi.solid(withAlpha(color, i == 0 ? 0x88 : 0x55), d(1)));
            float width = 470F + i * 70F;
            orbits.addView(line, at(width, 1.5F, (640F - width) / 2F, 234F + i * 2F));

            ValueAnimator spin = ValueAnimator.ofFloat(0F, 360F);
            spin.setDuration(16000L + i * 6000L);
            spin.setRepeatCount(ValueAnimator.INFINITE);
            final float speed = i % 2 == 0 ? 1F : -1F;
            spin.addUpdateListener(a -> line.setRotation((float) a.getAnimatedValue() * speed));
            orbitAnims.add(spin);
            spin.start();
        }

        addText(resultCard, "ПОЛУЧЕНО:", 34F, MuiUi.alumniBold(), WHITE,
                0F, 6F, 640F, 50F, Gravity.CENTER);

        AbsoluteLayout card = new AbsoluteLayout(ctx);
        resultCard.addView(card, at(420F, 320F, 110F, 70F));
        GradientDrawable resultBg = MuiUi.gradient(
                mix(color, 0xFF0A1424, 0.80F), 0xFF05080F, d(18));
        resultBg.setStroke(Math.max(1, d(2)), withAlpha(color, 0xCC));
        card.setBackground(resultBg);

        // Rarity banner, like the "Обычный / Мифический" pill in the reference.
        AbsoluteLayout pill = new AbsoluteLayout(ctx);
        GradientDrawable pillBg = MuiUi.solid(withAlpha(color, 0xE6), d(8));
        pill.setBackground(pillBg);
        addText(pill, rarityLabel(rarity).toUpperCase(java.util.Locale.ROOT), 11.5F,
                MuiUi.alumniBold(), 0xFF0A0F18, 0F, 0F, 170F, 24F, Gravity.CENTER);
        card.addView(pill, at(170F, 24F, 125F, 10F));

        ItemSurface icon = new ItemSurface(ctx, result.reward());
        icon.setShowCount(false);
        boolean privilegeReward = result.reward() != null && !result.reward().isEmpty()
                && result.reward().getItem() == com.coint.ui.UiItems.PRIVILEGE_CARD.get();
        float resultIconSize = privilegeReward ? 186F : 168F;
        card.addView(icon, at(resultIconSize, resultIconSize,
                (420F - resultIconSize) / 2F, privilegeReward ? 33F : 42F));

        TextView rewardName = MuiUi.text(ctx, cleanRewardName(result.reward()),
                18F, WHITE, MuiUi.alumniBold());
        rewardName.setGravity(Gravity.CENTER);
        rewardName.setMaxLines(1);
        card.addView(rewardName, at(380F, 30F, 20F, 216F));

        AbsoluteLayout again = button(result.remaining() > 0 ? "ПРОДОЛЖИТЬ" : "ЗАКРЫТЬ",
                200F, 44F, 0xFF175CFF);
        again.setOnClickListener(v -> finishResult());
        card.addView(again, at(200F, 44F, 110F, 256F));
        resultButton = again;



        // Grant only after the reel has finished, not on the initial click.
        CaseNetwork.claim(caseId);

        flashRarity(color, rarity);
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

    /** SPACE during the reel: jump to the winning cell and show the reward card immediately. */
    public boolean skipReel() {
        if (!spinClicked || resultShown || closed) return false;
        ClientCases.Result result = ClientCases.result();
        if (result == null || !caseId.equals(result.caseId())) {
            skipRequested = true;      // packet not here yet: skip as soon as it arrives
            return true;
        }
        started = true;
        if (reelView != null) {
            if (reelView.isEmpty()) fillReel(result.reel(), CaseCatalog.byId(caseId));
            reelView.finish();
        }
        showResult(result);
        return true;
    }

    private void cancelPending() {
        if (root != null) {
            if (pendingStart != null) root.removeCallbacks(pendingStart);
            if (pendingResult != null) root.removeCallbacks(pendingResult);
        }
        pendingStart = null;
        pendingResult = null;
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

    /** After a reward: stay on this screen when the player still has cases, else go to the tab. */
    private void finishResult() {
        stopOrbits();
        if (closed) return;
        int remaining = lastRemaining >= 0 ? lastRemaining : ClientCases.count(caseId);
        if (remaining > 0) resetToPreSpin();
        else closeToMenu();
    }

    private void resetToPreSpin() {
        cancelPending();
        disarmAutoClose();
        resultShown = false;
        started = false;
        spinClicked = false;
        claimed = false;
        skipRequested = false;
        lastRemaining = -1;
        if (reelView != null) reelView.clear();
        if (resultCard != null) {
            resultCard.removeAllViews();
            resultCard.setVisibility(View.GONE);
        }
        if (fxView != null) {
            fxView.setRunning(false);
            fxView.setVisibility(View.GONE);
        }
        if (status != null) {
            status.setText("");
            status.setVisibility(View.GONE);
        }
        ClientCases.clearResult();
        updateSpinButton();
        applySpinState();
    }

    private void closeToMenu() {
        if (closed) return;
        closed = true;
        cancelPending();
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
        MuiAnim.press(button);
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
