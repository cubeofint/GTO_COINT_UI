package com.coint.ui.client.mui;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticNames;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.data.BpReward;
import com.coint.ui.data.RewardPools;
import com.coint.ui.network.BpEditorNetwork;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.TextUtils;
import icyllis.modernui.text.TextWatcher;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Graphical battle-pass editor (OP 2, opened by {@code /coint bp editor}).
 *
 * <p>Two tracks (free/premium), one slot per level, season end date, item/case/gluon/cosmetic
 * reward types. Edits are kept as a client draft and saved to the server with "СОХРАНИТЬ";
 * saving stays in the editor (intermediate saves), applies to all players immediately and can be
 * repeated. Closing with unsaved changes asks to save or discard.</p>
 */
public final class BpEditorFragment extends Fragment {
    private static final float PANEL_W = 1500F;
    private static final float PANEL_H = 860F;
    private static final float CARD_W = 162F;
    private static final float CARD_H = 184F;
    private static final float CARD_GAP = 8F;
    private static final float GRID_X = 120F;
    private static final float FREE_Y = 184F;
    private static final float PREM_Y = 382F;
    private static final int TIERS_PER_PAGE = 5;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int GOLD = 0xFFFFD166;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;
    private static final int ORANGE = 0xFFFFA53A;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final String GLUON_PATH = "/assets/coint_ui/textures/gui/design/gluon.png";

    private enum EditMode { ITEM, CASE, GLUONS, COSMETIC }

    private static BpEditorFragment CURRENT;
    private static final Map<String, ImageDrawable> ART_CACHE = new HashMap<>();

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;

    private BpReward[] free = empty();
    private BpReward[] prem = empty();
    private LocalDateTime seasonStart = RewardPools.DEFAULT_SEASON_START;
    private LocalDateTime seasonEnd = RewardPools.DEFAULT_SEASON_END;

    private int page;
    private int selectedTier = 1;
    private boolean selectedPrem = false;
    private EditMode mode = EditMode.ITEM;

    private ItemStack editItem = ItemStack.EMPTY;
    private String editCaseId = "";
    private ItemStack editCosmetic = ItemStack.EMPTY;
    private String editCountText = "1";
    private String editAmountText = "5";
    private boolean formPending = false;
    private boolean dirty = false;
    private boolean closeAfterSave = false;
    private boolean saving = false;

    private String status = "";
    private int statusColor = MUTED;
    private TextView statusView;
    private TextView saveLabel;
    private EditText countField;
    private EditText amountField;
    private TextView moneyPreview;

    private View activeOverlay;
    private TooltipSurface tooltipSurface;
    private String itemQuery = "";
    private int itemPickerTab = 0;
    private int itemPage = 0;
    private String caseQuery = "";
    private int casePage = 0;
    private String cosmeticQuery = "";
    private int cosmeticPage = 0;

    public BpEditorFragment(String json) {
        applyJson(json);
    }

    public static void open(String json) {
        MuiDashboard.openBpEditor(json);
    }

    public static void result(List<String> errors, String json) {
        BpEditorFragment current = CURRENT;
        if (current == null) return;
        current.saving = false;
        if (errors != null && !errors.isEmpty()) {
            current.closeAfterSave = false;
            current.status = "Ошибка: " + errors.get(0);
            current.statusColor = RED;
            current.updateStatusUi();
            current.rebuild();
            return;
        }
        current.applyJson(json);
        current.dirty = false;
        current.status = "Сохранено";
        current.statusColor = GREEN;
        if (current.closeAfterSave) {
            current.closeAfterSave = false;
            current.closeImmediately();
            return;
        }
        current.rebuild();
    }

    private static BpReward[] empty() {
        BpReward[] a = new BpReward[RewardPools.SIZE];
        for (int i = 0; i < a.length; i++) a[i] = BpReward.empty();
        return a;
    }

    private void applyJson(String json) {
        RewardPools.EditorSnapshot snap = RewardPools.readEditor(json);
        for (int i = 0; i < RewardPools.SIZE; i++) {
            free[i] = snap.free[i];
            prem[i] = snap.premium[i];
        }
        seasonStart = snap.seasonStart == null ? RewardPools.DEFAULT_SEASON_START : snap.seasonStart;
        seasonEnd = snap.seasonEnd == null ? RewardPools.DEFAULT_SEASON_END : snap.seasonEnd;
        selectedTier = Math.max(1, Math.min(levelCount(), selectedTier));
        page = Math.max(0, Math.min(pages() - 1, page));
        formPending = false;
        loadFormFromDraft();
    }

    private BpReward rewardAt(int tier, boolean premium) {
        if (tier < 1 || tier > RewardPools.SIZE) return BpReward.empty();
        BpReward r = premium ? prem[tier - 1] : free[tier - 1];
        return r == null ? BpReward.empty() : r;
    }

    private void setDraft(int tier, boolean premium, BpReward reward) {
        if (tier < 1 || tier > RewardPools.SIZE) return;
        BpReward next = reward == null ? BpReward.empty() : reward;
        if (premium) prem[tier - 1] = next;
        else free[tier - 1] = next;
    }

    private int levelCount() {
        int max = 75;
        for (int i = 0; i < RewardPools.SIZE; i++) {
            if ((free[i] != null && !free[i].isEmpty())
                    || (prem[i] != null && !prem[i].isEmpty())) {
                max = Math.max(max, i + 1);
            }
        }
        return Math.min(RewardPools.SIZE, max);
    }

    private int pages() {
        return Math.max(1, (levelCount() + TIERS_PER_PAGE - 1) / TIERS_PER_PAGE);
    }

    private int filled(boolean premium) {
        BpReward[] arr = premium ? prem : free;
        int n = 0;
        for (BpReward r : arr) if (r != null && !r.isEmpty()) n++;
        return n;
    }

    /* --------------------------------------------------------------- lifecycle */

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        CURRENT = this;
    }

    @Override
    public void onStop() {
        if (CURRENT == this) CURRENT = null;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen == null) mc.mouseHandler.grabMouse();
        });
        super.onStop();
    }

    private void closeImmediately() {
        removeActiveOverlay();
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.screen instanceof icyllis.modernui.mc.MuiScreen mui) {
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) { }
        mc.setScreen(null);
    }

    private void requestClose() {
        commitFormSilent();
        if (!dirty) {
            closeImmediately();
            return;
        }
        openConfirmClose();
    }

    private void openConfirmClose() {
        AbsoluteLayout p = openOverlay(600F, 250F);
        label(p, "ЕСТЬ НЕСОХРАНЁННЫЕ ИЗМЕНЕНИЯ", 20F, GOLD, MuiUi.alumniBold(), 24F, 22F, 552F, 30F);
        label(p, "Сохранить правки перед выходом или выйти без них?",
                13F, MUTED, MuiUi.alumni(), 24F, 58F, 552F, 22F);
        button(p, "СОХРАНИТЬ", 182F, 42F, 20F, 172F, true, () -> {
            removeActiveOverlay();
            closeAfterSave = true;
            save();
        });
        button(p, "ВЫЙТИ БЕЗ СОХРАНЕНИЯ", 230F, 42F, 210F, 172F, false, () -> {
            removeActiveOverlay();
            closeImmediately();
        });
        button(p, "ОТМЕНА", 120F, 42F, 452F, 172F, false, this::removeActiveOverlay);
    }

    /* ----------------------------------------------------------------- rebuild */

    private void rebuild() {
        if (root == null || ctx == null) return;
        removeActiveOverlay();
        root.removeAllViews();
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels;
        int vh = dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        this.s = Math.min(vw * 0.96F / PANEL_W, vh * 0.94F / PANEL_H);
        if (s <= 0F) s = 1F;

        clampSelection();
        root.setBackground(MuiUi.solid(0x9903070C, 0F));
        root.setOnClickListener(v -> requestClose());

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(0xFF0C1830, 0xFF060C17, d(18));
        bg.setStroke(Math.max(1, d(1)), 0xFF21428F);
        panel.setBackground(bg);
        panel.setClickable(true);
        panel.setOnClickListener(v -> { });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        lp.gravity = Gravity.CENTER;
        root.addView(panel, lp);

        buildHeader(panel);
        buildTopRow(panel);
        buildGrid(panel);
        buildEditorPanel(panel);
        buildFooter(panel);
        installTooltipOverlay();
    }

    private void clampSelection() {
        selectedTier = Math.max(1, Math.min(levelCount(), selectedTier));
        page = Math.max(0, Math.min(pages() - 1, page));
        int pageOfSelected = (selectedTier - 1) / TIERS_PER_PAGE;
        if (pageOfSelected != page) page = Math.min(pages() - 1, pageOfSelected);
    }

    private void buildHeader(AbsoluteLayout panel) {
        label(panel, "РЕДАКТОР БОЕВОГО ПРОПУСКА", 24F, GOLD, MuiUi.alumniBold(),
                24F, 12F, 760F, 32F);
        label(panel, "2 трека · 1 слот = 1 уровень · сохраняется в config/coint_ui_rewards.json",
                13F, MUTED, MuiUi.alumni(), 24F, 44F, 900F, 18F);

        AbsoluteLayout saveBtn = button(panel, dirty ? "СОХРАНИТЬ *" : "СОХРАНИТЬ",
                190F, 42F, PANEL_W - 348F, 12F, true, this::save);
        // Keep the label reference for quick dirty-indicator updates.
        if (saveBtn.getChildCount() > 0 && saveBtn.getChildAt(0) instanceof TextView tv) {
            saveLabel = tv;
        }
        button(panel, "X", 44F, 42F, PANEL_W - 70F, 12F, false, this::requestClose);
    }

    private void buildTopRow(AbsoluteLayout panel) {
        AbsoluteLayout dateCard = new AbsoluteLayout(ctx);
        GradientDrawable dbg = MuiUi.solid(0x2204101F, d(10));
        dbg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        dateCard.setBackground(dbg);
        panel.addView(dateCard, at(744F, 68F, 24F, 72F));
        label(dateCard, "ОКОНЧАНИЕ СЕЗОНА", 12F, MUTED, MuiUi.alumniBold(), 18F, 8F, 300F, 16F);
        label(dateCard, "начало: " + seasonStart.format(DATE_FMT), 12F, MUTED,
                MuiUi.alumni(), 18F, 42F, 300F, 16F);
        label(dateCard, seasonEnd.format(DATE_FMT), 22F, WHITE, MuiUi.alumniBold(),
                18F, 23F, 320F, 26F);
        button(dateCard, "ИЗМЕНИТЬ ДАТУ", 190F, 36F, 18F + 420F, 16F, false, this::openDatePicker);

        AbsoluteLayout infoCard = new AbsoluteLayout(ctx);
        GradientDrawable ibg = MuiUi.solid(0x2204101F, d(10));
        ibg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        infoCard.setBackground(ibg);
        panel.addView(infoCard, at(708F, 68F, 768F, 72F));
        int levels = levelCount();
        label(infoCard, "Уровней: " + levels + "   ·   Бесплатно: " + filled(false)
                        + "/" + levels + "   ·   Премиум: " + filled(true) + "/" + levels,
                15F, WHITE, MuiUi.alumniBold(), 18F, 10F, 672F, 22F);
        label(infoCard, "Изменения применяются после «Сохранить». Глюоны идут на кошелёк, кейсы — в инвентарь кейсов, косметика разблокируется.",
                12F, MUTED, MuiUi.alumni(), 18F, 38F, 672F, 20F);
    }

    private void buildGrid(AbsoluteLayout panel) {
        label(panel, "УРОВНИ", 16F, GOLD, MuiUi.alumniBold(), 24F, 148F, 100F, 26F);
        button(panel, "‹", 36F, 30F, 124F, 148F, false, () -> flipPage(-1));
        label(panel, (page + 1) + " / " + pages(), 15F, WHITE, MuiUi.alumniBold(),
                170F, 148F, 84F, 30F).setGravity(Gravity.CENTER);
        button(panel, "›", 36F, 30F, 264F, 148F, false, () -> flipPage(1));
        int from = page * TIERS_PER_PAGE + 1;
        int to = Math.min(levelCount(), from + TIERS_PER_PAGE - 1);
        label(panel, "уровни " + from + "–" + to, 12F, MUTED, MuiUi.alumni(),
                316F, 148F, 220F, 30F);

        addTrackLabel(panel, false, 24F, FREE_Y);
        addTrackLabel(panel, true, 24F, PREM_Y);

        for (int i = 0; i < TIERS_PER_PAGE; i++) {
            int tier = page * TIERS_PER_PAGE + i + 1;
            if (tier > levelCount()) break;
            float x = GRID_X + i * (CARD_W + CARD_GAP);
            panel.addView(buildSlotCard(tier, false), at(CARD_W, CARD_H, x, FREE_Y));
            panel.addView(buildSlotCard(tier, true), at(CARD_W, CARD_H, x, PREM_Y));
        }
    }

    private void addTrackLabel(AbsoluteLayout panel, boolean premium, float x, float y) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(premium ? 0xFF1A1408 : 0xFF0A1A33,
                premium ? 0xFF0C0904 : 0xFF061020, d(12));
        bg.setStroke(Math.max(1, d(1)), premium ? 0x99FFD166 : 0xFF1B3466);
        card.setBackground(bg);
        TextView text = MuiUi.text(ctx, premium ? "ПРЕМИУМ\nТРЕК" : "БЕСПЛАТ-\nНЫЙ ТРЕК",
                fs(15F), premium ? GOLD : CYAN, MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        card.addView(text, at(88F, CARD_H, 0F, 0F));
        panel.addView(card, at(88F, CARD_H, x, y));
    }

    private View buildSlotCard(int tier, boolean premium) {
        BpReward reward = rewardAt(tier, premium);
        boolean selected = selectedTier == tier && selectedPrem == premium;
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(premium ? (selected ? 0xFF241B0A : 0xFF171305)
                        : (selected ? 0xFF0E2244 : 0xFF0A1A33),
                premium ? 0xFF0C0904 : 0xFF061020, d(12));
        bg.setStroke(Math.max(1, d(selected ? 2 : 1)),
                selected ? (premium ? GOLD : CYAN) : (premium ? 0x55FFD166 : 0xFF13264E));
        card.setBackground(bg);
        card.setClickable(true);
        attachRewardTooltip(card, reward);
        card.setOnClickListener(v -> {
            UiSounds.click();
            hideTooltip();
            commitFormSilent();
            selectedTier = tier;
            selectedPrem = premium;
            loadFormFromDraft();
            rebuild();
        });

        AbsoluteLayout chip = new AbsoluteLayout(ctx);
        chip.setBackground(MuiUi.solid(0xFF04101F, d(8)));
        chip.addView(MuiUi.text(ctx, String.valueOf(tier), fs(13F),
                selected ? (premium ? GOLD : CYAN) : DIM, MuiUi.alumniBold()),
                at(34F, 20F, 0F, 0F));
        ((TextView) chip.getChildAt(0)).setGravity(Gravity.CENTER);
        card.addView(chip, at(34F, 20F, 8F, 7F));

        if (reward.isEmpty()) {
            TextView dash = MuiUi.text(ctx, "—", fs(30F), MUTED, MuiUi.alumniBold());
            dash.setGravity(Gravity.CENTER);
            card.addView(dash, at(CARD_W - 16F, 62F, 8F, 30F));
            TextView empty = MuiUi.text(ctx, "пусто", fs(12F), MUTED, MuiUi.alumni());
            empty.setGravity(Gravity.CENTER);
            card.addView(empty, at(CARD_W - 16F, 20F, 8F, 98F));
        } else {
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (!applyRewardIcon(icon, reward)) {
                icon.setImageDrawable(null);
            }
            card.addView(icon, at(64F, 64F, (CARD_W - 64F) / 2F, 28F));

            TextView name = MuiUi.text(ctx, rewardTitle(reward), fs(12.5F), WHITE, MuiUi.alumni());
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(name, at(CARD_W - 16F, 38F, 8F, 100F));

            TextView meta = MuiUi.text(ctx, rewardMeta(reward), fs(12F),
                    premium ? GOLD : CYAN, MuiUi.alumniBold());
            meta.setGravity(Gravity.CENTER);
            meta.setSingleLine(true);
            card.addView(meta, at(CARD_W - 16F, 20F, 8F, 146F));
        }
        return card;
    }

    private String rewardTitle(BpReward reward) {
        if (reward == null || reward.isEmpty()) return "—";
        if (reward.isGluons()) return L10n.tr("coint_ui.bp.gluons");
        if (reward.isCase()) {
            CaseDefinition def = CaseCatalog.find(reward.caseId());
            return def == null ? reward.caseId() : def.name;
        }
        ItemStack stack = reward.stack();
        return clean(stack.getHoverName().getString());
    }

    private String rewardMeta(BpReward reward) {
        if (reward == null || reward.isEmpty()) return "";
        if (reward.isGluons()) return "+" + BpReward.money(reward.units());
        if (reward.isCase()) return "×" + reward.caseCount() + " кейс.";
        ItemStack stack = reward.stack();
        if (isCosmeticStack(stack)) return "косметика";
        return "×" + stack.getCount();
    }

    private boolean isCosmeticStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && "coint_cosmetics".equals(id.getNamespace());
    }

    private boolean applyRewardIcon(ImageView view, BpReward reward) {
        if (reward == null || reward.isEmpty()) return false;
        if (reward.isGluons()) {
            ImageDrawable art = resourceImage(GLUON_PATH);
            if (art != null) {
                view.setImageDrawable(art);
                return true;
            }
            return false;
        }
        if (reward.isCase()) {
            CaseDefinition def = CaseCatalog.find(reward.caseId());
            ImageDrawable art = def == null ? null : CasesTabView.caseArt(CaseCatalog.artFile(def));
            if (art != null) {
                view.setImageDrawable(art);
                return true;
            }
            ItemIcons.apply(view, CaseCatalog.icon(def));
            return true;
        }
        ItemStack stack = reward.stack();
        String cosmeticArt = cosmeticArtPath(stack);
        if (cosmeticArt != null) {
            ImageDrawable art = resourceImage(cosmeticArt);
            if (art != null) {
                view.setImageDrawable(art);
                return true;
            }
        }
        ItemIcons.apply(view, stack);
        return true;
    }

    private String cosmeticArtPath(ItemStack stack) {
        if (!isCosmeticStack(stack)) return null;
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return "/assets/coint_cosmetics/textures/gui/cards/" + id.getPath() + ".png";
    }

    /* ------------------------------------------------------------- editor panel */

    private void buildEditorPanel(AbsoluteLayout panel) {
        AbsoluteLayout ed = new AbsoluteLayout(ctx);
        GradientDrawable ebg = MuiUi.solid(0x3304101F, d(12));
        ebg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        ed.setBackground(ebg);
        panel.addView(ed, at(490F, 658F, 986F, 132F));

        BpReward current = rewardAt(selectedTier, selectedPrem);
        label(ed, "НАГРАДА · УРОВЕНЬ " + selectedTier, 18F, WHITE, MuiUi.alumniBold(),
                18F, 12F, 310F, 26F);
        TextView trackBadge = MuiUi.text(ctx, selectedPrem ? "ПРЕМИУМ" : "БЕСПЛАТНЫЙ",
                fs(12F), selectedPrem ? GOLD : CYAN, MuiUi.alumniBold());
        trackBadge.setGravity(Gravity.CENTER);
        GradientDrawable tbg = MuiUi.solid(selectedPrem ? 0x33FFD166 : 0x3362D7FF, d(7));
        tbg.setStroke(Math.max(1, d(1)), selectedPrem ? 0x99FFD166 : 0x9962D7FF);
        trackBadge.setBackground(tbg);
        ed.addView(trackBadge, at(118F, 24F, 352F, 13F));

        AbsoluteLayout preview = new AbsoluteLayout(ctx);
        preview.setBackground(MuiUi.solid(0x2204101F, d(8)));
        attachRewardTooltip(preview, current);
        ed.addView(preview, at(454F, 104F, 18F, 48F));
        if (current.isEmpty()) {
            TextView none = MuiUi.text(ctx, "Слот пуст", fs(16F), MUTED, MuiUi.alumni());
            none.setGravity(Gravity.CENTER);
            preview.addView(none, at(454F, 104F, 0F, 0F));
        } else {
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            applyRewardIcon(icon, current);
            preview.addView(icon, at(64F, 64F, 14F, 20F));
            TextView title = MuiUi.text(ctx, rewardTitle(current), fs(16F), WHITE, MuiUi.alumniBold());
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            preview.addView(title, at(356F, 24F, 86F, 16F));
            TextView sub = MuiUi.text(ctx, rewardMeta(current), fs(14F),
                    selectedPrem ? GOLD : CYAN, MuiUi.alumni());
            sub.setSingleLine(true);
            preview.addView(sub, at(356F, 22F, 86F, 44F));
            String extra = currentExtra(current);
            if (!extra.isEmpty()) {
                TextView ex = MuiUi.text(ctx, extra, fs(11.5F), MUTED, MuiUi.alumni());
                ex.setSingleLine(true);
                ex.setEllipsize(TextUtils.TruncateAt.END);
                preview.addView(ex, at(356F, 20F, 86F, 70F));
            }
        }

        String[] tabs = {"ПРЕДМЕТ", "КЕЙС", "ВАЛЮТА", "КОСМЕТИКА"};
        EditMode[] modes = {EditMode.ITEM, EditMode.CASE, EditMode.GLUONS, EditMode.COSMETIC};
        for (int i = 0; i < 4; i++) {
            EditMode tabMode = modes[i];
            boolean active = mode == tabMode;
            AbsoluteLayout b = new AbsoluteLayout(ctx);
            GradientDrawable bbg = MuiUi.solid(active ? 0x332168FF : 0x22000000, d(8));
            if (active) bbg.setStroke(Math.max(1, d(1)), CYAN);
            b.setBackground(bbg);
            TextView t = MuiUi.text(ctx, tabs[i], fs(11.5F), active ? WHITE : MUTED, MuiUi.alumniBold());
            t.setGravity(Gravity.CENTER);
            MuiUi.fitToWidth(t, d(101F));
            b.addView(t, at(109F, 32F, 0F, 0F));
            b.setClickable(true);
            b.setOnClickListener(v -> {
                UiSounds.click();
                switchMode(tabMode);
            });
            ed.addView(b, at(109F, 32F, 18F + i * 115F, 164F));
        }

        countField = null;
        amountField = null;
        moneyPreview = null;
        switch (mode) {
            case ITEM -> buildItemForm(ed);
            case CASE -> buildCaseForm(ed);
            case GLUONS -> buildGluonsForm(ed);
            case COSMETIC -> buildCosmeticForm(ed);
        }

        button(ed, "ПРИМЕНИТЬ", 220F, 42F, 18F, 520F, true, () -> {
            formPending = true;
            if (applyForm(true)) {
                status = "Награда обновлена";
                statusColor = CYAN;
                formPending = false;
                rebuild();
            } else {
                rebuild();
            }
        });
        button(ed, "ОЧИСТИТЬ СЛОТ", 218F, 42F, 254F, 520F, false, this::clearSelected);

        label(ed, "Слот = уровень. Награда проверяется сервером при сохранении; пустой слот остаётся пустым.\n"
                        + "Глюоны: сумма в G (можно 12.5). Кейсы: выпадают в инвентарь кейсов. Косметика: открывается в меню косметики.",
                11.5F, MUTED, MuiUi.alumni(), 18F, 572F, 454F, 60F);
    }

    private String currentExtra(BpReward r) {
        if (r.isGluons()) return "зачисляется на кошелёк";
        if (r.isCase()) {
            CaseDefinition def = CaseCatalog.find(r.caseId());
            return "id: " + r.caseId() + (def == null ? "" : " · " + def.grade);
        }
        if (isCosmeticStack(r.stack())) {
            var id = ForgeRegistries.ITEMS.getKey(r.stack().getItem());
            return id == null ? "" : id.toString();
        }
        var id = ForgeRegistries.ITEMS.getKey(r.stack().getItem());
        return id == null ? "" : id.toString();
    }

    private void buildItemForm(AbsoluteLayout ed) {
        label(ed, "ПРЕДМЕТ", 12F, MUTED, MuiUi.alumniBold(), 18F, 208F, 300F, 16F);
        String name = editItem.isEmpty() ? "не выбран" : clean(editItem.getHoverName().getString());
        TextView itemName = label(ed, name, 14F, editItem.isEmpty() ? MUTED : WHITE, MuiUi.alumni(),
                18F, 228F, 454F, 30F);
        if (!editItem.isEmpty()) attachItemTooltip(itemName, editItem);
        button(ed, "ВЫБРАТЬ ПРЕДМЕТ (EMI)", 278F, 38F, 18F, 272F, false, this::openItemPicker);
        button(ed, "ИЗ РУКИ", 164F, 38F, 308F, 272F, false, this::pickHeldItem);

        label(ed, "КОЛИЧЕСТВО", 12F, MUTED, MuiUi.alumniBold(), 18F, 332F, 140F, 16F);
        countField = field(ed, "1", editCountText, 112F, 36F, 18F, 352F);
        countField.addTextChangedListener(new SimpleWatcher(() -> {
            editCountText = text(countField);
            markFormEdited();
        }));
        button(ed, "−", 38F, 36F, 140F, 352F, false,
                () -> bumpCount(countField, -1, 1, 127));
        button(ed, "+", 38F, 36F, 186F, 352F, false,
                () -> bumpCount(countField, 1, 1, 127));
        label(ed, "1–127", 12F, MUTED, MuiUi.alumni(), 236F, 352F, 220F, 36F);
        label(ed, "NBT предмета из инвентаря сохраняется. Поиск EMI: название, @mod, #тег, *id.\n"
                        + "Если выбрать косметику здесь, при получении она всё равно разблокируется как косметика.",
                11.5F, MUTED, MuiUi.alumni(), 18F, 402F, 454F, 46F);
    }

    private void buildCaseForm(AbsoluteLayout ed) {
        label(ed, "КЕЙС", 12F, MUTED, MuiUi.alumniBold(), 18F, 208F, 300F, 16F);
        CaseDefinition def = CaseCatalog.find(editCaseId);
        String name = def != null ? def.name : (editCaseId.isBlank() ? "Выберите кейс  ▼" : editCaseId + "  ▼");
        button(ed, name, 454F, 40F, 18F, 228F, false, this::openCasePicker);
        label(ed, def == null ? (editCaseId.isBlank() ? "кейс не выбран" : "id: " + editCaseId)
                        : "id: " + def.id + " · редкость: " + def.grade,
                12F, MUTED, MuiUi.alumni(), 18F, 272F, 454F, 20F);

        label(ed, "КОЛИЧЕСТВО КЕЙСОВ", 12F, MUTED, MuiUi.alumniBold(), 18F, 324F, 220F, 16F);
        countField = field(ed, "1", editCountText, 112F, 36F, 18F, 344F);
        countField.addTextChangedListener(new SimpleWatcher(() -> {
            editCountText = text(countField);
            markFormEdited();
        }));
        button(ed, "−", 38F, 36F, 140F, 344F, false,
                () -> bumpCount(countField, -1, 1, 1000));
        button(ed, "+", 38F, 36F, 186F, 344F, false,
                () -> bumpCount(countField, 1, 1, 1000));
        label(ed, "1–1000", 12F, MUTED, MuiUi.alumni(), 236F, 344F, 220F, 36F);
        label(ed, "Кейс выбирается из каталога (дропдаун). При получении награды он попадает\n"
                        + "в инвентарь кейсов, а не в обычный инвентарь.",
                11.5F, MUTED, MuiUi.alumni(), 18F, 402F, 454F, 46F);
    }

    private void buildGluonsForm(AbsoluteLayout ed) {
        label(ed, "СУММА НАГРАДЫ (G)", 12F, MUTED, MuiUi.alumniBold(), 18F, 208F, 300F, 16F);
        amountField = field(ed, "5", editAmountText, 200F, 40F, 18F, 230F);
        amountField.addTextChangedListener(new SimpleWatcher(() -> {
            editAmountText = text(amountField);
            markFormEdited();
            updateMoneyPreview();
        }));
        label(ed, "G", 20F, GOLD, MuiUi.alumniBold(), 226F, 230F, 30F, 40F);

        long[] quick = {5, 10, 50, 100};
        for (int i = 0; i < quick.length; i++) {
            long add = quick[i];
            button(ed, "+" + add, 92F, 34F, 18F + i * 100F, 284F, false,
                    () -> addAmount(add));
        }
        moneyPreview = MuiUi.text(ctx, previewMoneyText(), fs(14F), CYAN, MuiUi.alumniBold());
        moneyPreview.setSingleLine(true);
        ed.addView(moneyPreview, at(454F, 24F, 18F, 336F));
        label(ed, "Можно вводить дробные значения: 12.5 = 12.5 G. Начисляется на кошелёк,\n"
                        + "место в инвентаре не нужно. Максимум 10 000 000 G.",
                11.5F, MUTED, MuiUi.alumni(), 18F, 374F, 454F, 46F);
    }

    private void buildCosmeticForm(AbsoluteLayout ed) {
        label(ed, "КОСМЕТИКА", 12F, MUTED, MuiUi.alumniBold(), 18F, 208F, 300F, 16F);
        String name = editCosmetic.isEmpty() ? "не выбрана"
                : CosmeticNames.of(editCosmetic.getItem());
        TextView cosmeticName = label(ed, name, 14F, editCosmetic.isEmpty() ? MUTED : WHITE, MuiUi.alumni(),
                18F, 228F, 454F, 30F);
        if (!editCosmetic.isEmpty()) attachItemTooltip(cosmeticName, editCosmetic);
        button(ed, "ВЫБРАТЬ КОСМЕТИКУ", 454F, 40F, 18F, 272F, false, this::openCosmeticPicker);
        String id = "id: —";
        if (!editCosmetic.isEmpty()) {
            var key = ForgeRegistries.ITEMS.getKey(editCosmetic.getItem());
            id = "id: " + (key == null ? "?" : key.toString());
            if (editCosmetic.getItem() instanceof CosmeticItem ci) {
                id += " · слот: " + L10n.tr(ci.category().displayNameKey());
            }
        }
        label(ed, id, 12F, MUTED, MuiUi.alumni(), 18F, 320F, 454F, 20F);
        label(ed, "Косметика выбирается из всех зарегистрированных предметов coint_cosmetics.\n"
                        + "При получении она разблокируется в ownership и становится доступна в меню косметики.",
                11.5F, MUTED, MuiUi.alumni(), 18F, 362F, 454F, 46F);
    }

    private void updateMoneyPreview() {
        if (moneyPreview != null) moneyPreview.setText(previewMoneyText());
    }

    private String previewMoneyText() {
        long units = parseGluons(editAmountText);
        return units > 0L ? "Будет начислено: +" + BpReward.money(units)
                : "Введите сумму больше 0";
    }

    private void addAmount(long add) {
        long units = parseGluons(editAmountText);
        long cur = units > 0L ? units : 0L;
        long next = Math.min(10_000_000_000L, cur + add * 1000L);
        editAmountText = plainMoney(next);
        if (amountField != null) amountField.setText(editAmountText);
        markFormEdited();
        updateMoneyPreview();
    }

    private void bumpCount(EditText field, int delta, int min, int max) {
        if (field == null) return;
        int cur;
        try { cur = Integer.parseInt(text(field).trim()); } catch (Throwable t) { cur = min; }
        cur = Math.max(min, Math.min(max, cur + delta));
        field.setText(String.valueOf(cur));
        editCountText = String.valueOf(cur);
        markFormEdited();
    }

    private void markFormEdited() {
        if (!formPending) formPending = true;
        dirty = true;
        updateStatusUi();
    }

    private void markDirty() {
        dirty = true;
        updateStatusUi();
    }

    private void updateStatusUi() {
        if (statusView != null) {
            statusView.setText(status);
            statusView.setTextColor(statusColor);
        }
        if (saveLabel != null) {
            saveLabel.setText(dirty ? "СОХРАНИТЬ *" : "СОХРАНИТЬ");
        }
    }

    private void clearSelected() {
        UiSounds.click();
        if (mode == EditMode.GLUONS) {
            editAmountText = "5";
            if (amountField != null) amountField.setText(editAmountText);
        } else if (mode == EditMode.ITEM) {
            editItem = ItemStack.EMPTY;
            editCountText = "1";
        } else if (mode == EditMode.CASE) {
            editCaseId = "";
            editCountText = "1";
        } else {
            editCosmetic = ItemStack.EMPTY;
        }
        setDraft(selectedTier, selectedPrem, BpReward.empty());
        formPending = false;
        status = "Слот очищен";
        statusColor = ORANGE;
        markDirty();
        rebuild();
    }

    private void switchMode(EditMode next) {
        if (next == mode) return;
        commitFormSilent();
        BpReward cur = rewardAt(selectedTier, selectedPrem);
        mode = next;
        formPending = false;
        switch (next) {
            case ITEM -> {
                editItem = (cur == null || cur.isEmpty() || cur.isGluons() || cur.isCase())
                        ? ItemStack.EMPTY : cur.stack().copy();
                if (!editItem.isEmpty()) editCountText = String.valueOf(editItem.getCount());
                else editCountText = "1";
            }
            case CASE -> {
                editCaseId = cur != null && cur.isCase() ? cur.caseId() : "";
                editCountText = cur != null && cur.isCase() ? String.valueOf(cur.caseCount()) : "1";
            }
            case GLUONS -> {
                editAmountText = cur != null && cur.isGluons()
                        ? plainMoney(cur.units()) : "5";
            }
            case COSMETIC -> {
                editCosmetic = cur != null && !cur.isEmpty() && isCosmeticStack(cur.stack())
                        ? cur.stack().copyWithCount(1) : ItemStack.EMPTY;
            }
        }
        rebuild();
    }

    private void loadFormFromDraft() {
        BpReward r = rewardAt(selectedTier, selectedPrem);
        editItem = ItemStack.EMPTY;
        editCaseId = "";
        editCosmetic = ItemStack.EMPTY;
        editCountText = "1";
        editAmountText = "5";
        if (r == null || r.isEmpty()) {
            mode = EditMode.ITEM;
        } else if (r.isGluons()) {
            mode = EditMode.GLUONS;
            editAmountText = plainMoney(r.units());
        } else if (r.isCase()) {
            mode = EditMode.CASE;
            editCaseId = r.caseId();
            editCountText = String.valueOf(r.caseCount());
        } else if (isCosmeticStack(r.stack())) {
            mode = EditMode.COSMETIC;
            editCosmetic = r.stack().copyWithCount(1);
        } else {
            mode = EditMode.ITEM;
            editItem = r.stack().copy();
            editCountText = String.valueOf(r.stack().getCount());
        }
        formPending = false;
    }

    private void commitFormSilent() {
        syncFields();
        if (!formPending) return;
        if (applyForm(false)) formPending = false;
        else {
            // Keep an explicit Apply validation error only when the user asks for it; switching
            // away from an incomplete form discards the unfinished edit.
            formPending = false;
        }
    }

    private void syncFields() {
        if (countField != null) editCountText = text(countField);
        if (amountField != null) editAmountText = text(amountField);
    }

    private boolean applyForm(boolean showErrors) {
        syncFields();
        BpReward next;
        if (mode == EditMode.ITEM) {
            if (editItem == null || editItem.isEmpty()) {
                return fail(showErrors, "Выберите предмет");
            }
            int count = parseInt(editCountText, -1);
            if (count < 1 || count > 127) return fail(showErrors, "Количество предмета: целое число 1–127");
            ItemStack stack = editItem.copy();
            stack.setCount(count);
            editItem = stack.copy();
            editCountText = String.valueOf(count);
            next = BpReward.item(stack);
        } else if (mode == EditMode.CASE) {
            if (editCaseId == null || editCaseId.isBlank()) {
                return fail(showErrors, "Выберите кейс из списка");
            }
            if (CaseCatalog.find(editCaseId) == null) {
                return fail(showErrors, "Неизвестный кейс: " + editCaseId);
            }
            int count = parseInt(editCountText, -1);
            if (count < 1 || count > 1000) return fail(showErrors, "Количество кейсов: 1–1000");
            editCountText = String.valueOf(count);
            next = BpReward.caseReward(editCaseId, count);
        } else if (mode == EditMode.GLUONS) {
            long units = parseGluons(editAmountText);
            if (units <= 0L || units > 10_000_000_000L) {
                return fail(showErrors, "Сумма глюонов: число больше 0 и до 10 000 000 G");
            }
            next = BpReward.gluons(units);
        } else {
            if (editCosmetic == null || editCosmetic.isEmpty()) {
                return fail(showErrors, "Выберите косметику");
            }
            next = BpReward.item(editCosmetic.copyWithCount(1));
        }
        setDraft(selectedTier, selectedPrem, next);
        dirty = true;
        formPending = false;
        return true;
    }

    private boolean fail(boolean showErrors, String message) {
        if (showErrors) {
            status = message;
            statusColor = RED;
            updateStatusUi();
            UiSounds.notice();
        }
        return false;
    }

    private void save() {
        if (saving) return;
        if (formPending) {
            if (!applyForm(true)) {
                status = status == null || status.isBlank() ? "Проверьте награду" : status;
                statusColor = RED;
                closeAfterSave = false;
                rebuild();
                return;
            }
        }
        if (seasonStart != null && seasonEnd != null && !seasonEnd.isAfter(seasonStart)) {
            status = "Дата окончания должна быть позже даты начала";
            statusColor = RED;
            closeAfterSave = false;
            rebuild();
            return;
        }
        saving = true;
        status = "Сохранение...";
        statusColor = MUTED;
        updateStatusUi();
        BpEditorNetwork.save(RewardPools.toEditorJson(free, prem, seasonStart, seasonEnd));
    }

    private void buildFooter(AbsoluteLayout panel) {
        statusView = MuiUi.text(ctx, status == null ? "" : status, fs(13.5F),
                statusColor, MuiUi.alumniBold());
        statusView.setSingleLine(true);
        panel.addView(statusView, at(1100F, 34F, 24F, 806F));
        button(panel, "ЗАКРЫТЬ", 150F, 38F, PANEL_W - 174F, 802F, false, this::requestClose);
    }

    /* --------------------------------------------------------------- pickers */

    private void pickHeldItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (held.isEmpty()) {
            held = mc.player.getOffhandItem();
        }
        if (held.isEmpty()) {
            status = "Возьмите предмет в руку";
            statusColor = RED;
            updateStatusUi();
            return;
        }
        commitFormSilent();
        mode = EditMode.ITEM;
        editItem = held.copyWithCount(1);
        editCountText = String.valueOf(Math.max(1, Math.min(127, held.getCount())));
        formPending = true;
        if (applyForm(true)) {
            status = "Предмет из руки выбран (NBT сохранён)";
            statusColor = CYAN;
        }
        rebuild();
    }

    private void openItemPicker() {
        commitFormSilent();
        final int[] tab = {itemPickerTab};
        final int[] pg = {itemPage};
        final List<ItemStack>[] shown = new List[]{new ArrayList<>()};
        final Runnable[] refreshRef = new Runnable[1];

        AbsoluteLayout p = openOverlay(1200F, 760F);
        label(p, "ВЫБОР ПРЕДМЕТА · ПОИСК EMI", 22F, GOLD, MuiUi.alumniBold(), 24F, 14F, 800F, 30F);
        button(p, "X", 42F, 34F, 1134F, 12F, false, this::removeActiveOverlay);

        AbsoluteLayout tabSearch = new AbsoluteLayout(ctx);
        AbsoluteLayout tabInv = new AbsoluteLayout(ctx);
        tabSearch.setClickable(true);
        tabInv.setClickable(true);
        TextView tabSearchText = MuiUi.text(ctx, "ПОИСК EMI", fs(13.5F), CYAN, MuiUi.alumniBold());
        tabSearchText.setGravity(Gravity.CENTER);
        tabSearch.addView(tabSearchText, at(150F, 32F, 0F, 0F));
        TextView tabInvText = MuiUi.text(ctx, "ИНВЕНТАРЬ", fs(13.5F), MUTED, MuiUi.alumniBold());
        tabInvText.setGravity(Gravity.CENTER);
        tabInv.addView(tabInvText, at(150F, 32F, 0F, 0F));
        p.addView(tabSearch, at(150F, 32F, 24F, 58F));
        p.addView(tabInv, at(150F, 32F, 184F, 58F));
        TextView countLabel = MuiUi.text(ctx, "", fs(12F), MUTED, MuiUi.alumni());
        countLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        p.addView(countLabel, at(260F, 20F, 916F, 654F));

        EditText search = new EditText(ctx);
        search.setHint("Поиск: название, @mod, #тег, *id…");
        search.setText(itemQuery);
        search.setTextColor(WHITE);
        search.setHintTextColor(MUTED);
        MuiUi.textSizePx(search, fs(14F));
        search.setSingleLine(true);
        search.setBackground(MuiUi.solid(0x3304101F, d(6)));
        if (tab[0] == 1) search.setVisibility(View.GONE);
        p.addView(search, at(672F, 32F, 514F, 58F));

        AbsoluteLayout grid = new AbsoluteLayout(ctx);
        p.addView(grid, at(1152F, 540F, 24F, 102F));

        label(p, "EMI-синтаксис: пробел = И, @mod — мод, #тег — тег, *id — часть registry id. Клик по предмету выбирает его.",
                11.5F, MUTED, MuiUi.alumni(), 24F, 654F, 900F, 20F);
        button(p, "‹", 36F, 34F, 510F, 684F, false, () -> {
            if (pg[0] > 0) {
                pg[0]--;
                itemPage = pg[0];
                if (refreshRef[0] != null) refreshRef[0].run();
            }
        });
        TextView pageLbl = MuiUi.text(ctx, "", fs(14F), WHITE, MuiUi.alumniBold());
        pageLbl.setGravity(Gravity.CENTER);
        p.addView(pageLbl, at(90F, 34F, 558F, 684F));
        button(p, "›", 36F, 34F, 650F, 684F, false, () -> {
            int perPage = tab[0] == 0 ? 40 : 45;
            int max = Math.max(0, (shown[0].size() + perPage - 1) / perPage - 1);
            if (pg[0] < max) {
                pg[0]++;
                itemPage = pg[0];
                if (refreshRef[0] != null) refreshRef[0].run();
            }
        });
        label(p, "NBT предмета из инвентаря сохраняется", 11F, MUTED, MuiUi.alumni(), 760F, 684F, 400F, 34F);

        Runnable paintTabs = () -> {
            tabSearchText.setTextColor(tab[0] == 0 ? CYAN : MUTED);
            tabInvText.setTextColor(tab[0] == 1 ? CYAN : MUTED);
        };

        Runnable refresh = () -> {
            String q = search.getText() == null ? "" : search.getText().toString();
            itemQuery = q;
            if (tab[0] == 0) {
                shown[0] = filterItems(q);
            } else {
                shown[0] = inventoryStacks();
            }
            int perPage = tab[0] == 0 ? 40 : 45;
            int maxPage = Math.max(0, (shown[0].size() + perPage - 1) / perPage - 1);
            pg[0] = Math.max(0, Math.min(maxPage, pg[0]));
            itemPage = pg[0];
            itemPickerTab = tab[0];
            paintTabs.run();
            refreshItemOverlay(grid, shown[0], pg, tab[0], countLabel, tabSearch, tabInv);
            pageLbl.setText((pg[0] + 1) + " / " + (maxPage + 1));
        };
        refreshRef[0] = refresh;

        search.addTextChangedListener(new SimpleWatcher(() -> {
            pg[0] = 0;
            refreshRef[0].run();
        }));
        tabSearch.setOnClickListener(v -> {
            if (tab[0] == 0) return;
            tab[0] = 0;
            pg[0] = 0;
            search.setVisibility(View.VISIBLE);
            refreshRef[0].run();
        });
        tabInv.setOnClickListener(v -> {
            if (tab[0] == 1) return;
            tab[0] = 1;
            pg[0] = 0;
            search.setVisibility(View.GONE);
            refreshRef[0].run();
        });
        refresh.run();
    }

    private void refreshItemOverlay(AbsoluteLayout grid, List<ItemStack> stacks, int[] pg,
                                    int tab, TextView countLabel, View tabSearch, View tabInv) {
        grid.removeAllViews();
        // simple tab highlight by background
        tabSearch.setBackground(tab == 0 ? MuiUi.solid(0x332168FF, d(6)) : null);
        tabInv.setBackground(tab == 1 ? MuiUi.solid(0x332168FF, d(6)) : null);
        int perPage = tab == 0 ? 40 : 45;
        countLabel.setText("найдено: " + stacks.size());
        int start = pg[0] * perPage;
        if (tab == 0) {
            int cols = 8;
            float cw = 138F, ch = 96F, gap = 6F;
            for (int i = 0; i < perPage && start + i < stacks.size(); i++) {
                ItemStack stack = stacks.get(start + i);
                int col = i % cols;
                int row = i / cols;
                AbsoluteLayout cell = itemCell(stack, cw, ch, 40F, true);
                cell.setOnClickListener(v -> {
                    removeActiveOverlay();
                    pickStackIntoForm(stack, false);
                });
                grid.addView(cell, at(cw, ch, col * (cw + gap), row * (ch + gap)));
            }
        } else {
            int cols = 9;
            float cellS = 58F, gap = 4F;
            for (int i = 0; i < perPage && start + i < stacks.size(); i++) {
                ItemStack stack = stacks.get(start + i);
                int col = i % cols;
                int row = i / cols;
                AbsoluteLayout cell = itemCell(stack, cellS, cellS, 40F, false);
                cell.setOnClickListener(v -> {
                    removeActiveOverlay();
                    pickStackIntoForm(stack, true);
                });
                grid.addView(cell, at(cellS, cellS, col * (cellS + gap), row * (cellS + gap)));
            }
        }
    }

    private AbsoluteLayout itemCell(ItemStack stack, float w, float h, float iconSize, boolean showName) {
        AbsoluteLayout cell = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(0x3304101F, d(6));
        bg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        cell.setBackground(bg);
        cell.setClickable(true);
        attachItemTooltip(cell, stack);
        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ItemIcons.apply(icon, stack);
        if (showName) {
            cell.addView(icon, at(iconSize, iconSize, (w - iconSize) / 2F, 8F));
            TextView name = MuiUi.text(ctx, clean(stack.getHoverName().getString()), fs(11F),
                    WHITE, MuiUi.alumni());
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(name, at(w - 12F, 34F, 6F, 52F));
        } else {
            cell.addView(icon, at(iconSize, iconSize, (w - iconSize) / 2F, 6F));
            if (stack.getCount() > 1) {
                TextView cnt = MuiUi.text(ctx, String.valueOf(stack.getCount()), fs(11F),
                        0xFFFFFFFF, MuiUi.alumniBold());
                cnt.setGravity(Gravity.END | Gravity.BOTTOM);
                cell.addView(cnt, at(w - 8F, 16F, 4F, h - 20F));
            }
        }
        return cell;
    }

    private void pickStackIntoForm(ItemStack stack, boolean fromInventory) {
        mode = EditMode.ITEM;
        editItem = stack.copyWithCount(1);
        int count = fromInventory ? Math.max(1, Math.min(127, stack.getCount())) : 1;
        editCountText = String.valueOf(count);
        formPending = true;
        if (applyForm(true)) {
            status = "Предмет выбран: " + clean(stack.getHoverName().getString());
            statusColor = CYAN;
        }
        rebuild();
    }

    private List<ItemStack> filterItems(String query) {
        List<BpEditorEmiIndex.Entry> entries = BpEditorEmiIndex.search(query, 4000);
        List<ItemStack> out = new ArrayList<>(entries.size());
        for (BpEditorEmiIndex.Entry e : entries) out.add(e.stack().copy());
        return out;
    }

    private List<ItemStack> inventoryStacks() {
        List<ItemStack> out = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        Inventory inv = mc.player == null ? null : mc.player.getInventory();
        if (inv == null) return out;
        for (int i = 9; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty()) out.add(st.copy());
        }
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty()) out.add(st.copy());
        }
        for (ItemStack off : inv.offhand) if (!off.isEmpty()) out.add(off.copy());
        return out;
    }

    private void openCasePicker() {
        final int[] pg = {casePage};
        final List<CaseDefinition>[] shown = new List[]{new ArrayList<>()};
        AbsoluteLayout p = openOverlay(640F, 680F);
        label(p, "ВЫБОР КЕЙСА", 21F, GOLD, MuiUi.alumniBold(), 24F, 14F, 460F, 30F);
        button(p, "X", 40F, 32F, 576F, 12F, false, this::removeActiveOverlay);
        EditText search = new EditText(ctx);
        search.setHint("Поиск кейса по названию или id…");
        search.setText(caseQuery);
        search.setTextColor(WHITE);
        search.setHintTextColor(MUTED);
        MuiUi.textSizePx(search, fs(14F));
        search.setSingleLine(true);
        search.setBackground(MuiUi.solid(0x3304101F, d(6)));
        p.addView(search, at(592F, 34F, 24F, 56F));
        AbsoluteLayout list = new AbsoluteLayout(ctx);
        p.addView(list, at(592F, 480F, 24F, 100F));
        label(p, "Каталог кейсов (CaseCatalog). Клик выбирает кейс для выбранного слота.", 11.5F, MUTED,
                MuiUi.alumni(), 24F, 590F, 592F, 20F);
        button(p, "‹", 36F, 34F, 250F, 626F, false, () -> {
            if (pg[0] > 0) { pg[0]--; casePage = pg[0]; }
            rebuildCaseList(list, shown[0], pg);
        });
        label(p, "", 14F, WHITE, MuiUi.alumniBold(), 296F, 626F, 80F, 34F);
        TextView pageLbl = (TextView) p.getChildAt(p.getChildCount() - 1);
        button(p, "›", 36F, 34F, 388F, 626F, false, () -> {
            int max = Math.max(0, (shown[0].size() + 7) / 8 - 1);
            if (pg[0] < max) { pg[0]++; casePage = pg[0]; }
            rebuildCaseList(list, shown[0], pg);
        });
        Runnable refresh = () -> {
            caseQuery = search.getText() == null ? "" : search.getText().toString();
            shown[0] = filterCases(caseQuery);
            int max = Math.max(0, (shown[0].size() + 7) / 8 - 1);
            pg[0] = Math.max(0, Math.min(max, pg[0]));
            casePage = pg[0];
            rebuildCaseList(list, shown[0], pg);
            pageLbl.setText((pg[0] + 1) + " / " + (max + 1));
        };
        search.addTextChangedListener(new SimpleWatcher(() -> { pg[0] = 0; refresh.run(); }));
        refresh.run();
    }

    private List<CaseDefinition> filterCases(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<CaseDefinition> out = new ArrayList<>();
        for (CaseDefinition def : CaseCatalog.all()) {
            if (def == null) continue;
            if (q.isEmpty() || (def.name != null && def.name.toLowerCase(Locale.ROOT).contains(q))
                    || (def.id != null && def.id.toLowerCase(Locale.ROOT).contains(q))
                    || (def.grade != null && def.grade.toLowerCase(Locale.ROOT).contains(q))) {
                out.add(def);
            }
        }
        return out;
    }

    private void rebuildCaseList(AbsoluteLayout list, List<CaseDefinition> cases, int[] pg) {
        list.removeAllViews();
        int start = pg[0] * 8;
        for (int i = 0; i < 8 && start + i < cases.size(); i++) {
            CaseDefinition def = cases.get(start + i);
            boolean selected = def.id.equals(editCaseId);
            AbsoluteLayout row = new AbsoluteLayout(ctx);
            GradientDrawable bg = MuiUi.solid(selected ? 0x332168FF : 0x22000000, d(7));
            if (selected) bg.setStroke(Math.max(1, d(1)), CYAN);
            row.setBackground(bg);
            row.setClickable(true);
            attachTextTooltip(row, () -> caseTooltipLines(def));
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ImageDrawable art = CasesTabView.caseArt(CaseCatalog.artFile(def));
            if (art != null) icon.setImageDrawable(art);
            else ItemIcons.apply(icon, CaseCatalog.icon(def));
            row.addView(icon, at(44F, 44F, 8F, 4F));
            TextView name = MuiUi.text(ctx, def.name == null ? def.id : def.name, fs(15F), WHITE, MuiUi.alumniBold());
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(name, at(500F, 20F, 60F, 3F));
            TextView meta = MuiUi.text(ctx, def.id + " · " + (def.grade == null ? "common" : def.grade),
                    fs(11.5F), MUTED, MuiUi.alumni());
            meta.setSingleLine(true);
            row.addView(meta, at(500F, 18F, 60F, 25F));
            row.setOnClickListener(v -> {
                removeActiveOverlay();
                mode = EditMode.CASE;
                editCaseId = def.id;
                if (parseInt(editCountText, -1) < 1) editCountText = "1";
                formPending = true;
                if (applyForm(true)) {
                    status = "Кейс выбран: " + (def.name == null ? def.id : def.name);
                    statusColor = CYAN;
                }
                rebuild();
            });
            list.addView(row, at(592F, 54F, 0F, i * 59F));
        }
        if (cases.isEmpty()) {
            TextView empty = MuiUi.text(ctx, "Ничего не найдено", fs(15F), MUTED, MuiUi.alumni());
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, at(592F, 120F, 0F, 120F));
        }
    }

    private void openCosmeticPicker() {
        final int[] pg = {cosmeticPage};
        List<Item> all = cosmeticItems();
        final List<Item>[] shown = new List[]{new ArrayList<>()};
        AbsoluteLayout p = openOverlay(1080F, 740F);
        label(p, "ВЫБОР КОСМЕТИКИ", 21F, GOLD, MuiUi.alumniBold(), 24F, 14F, 500F, 30F);
        button(p, "X", 40F, 32F, 1016F, 12F, false, this::removeActiveOverlay);
        EditText search = new EditText(ctx);
        search.setHint("Поиск косметики: название, id, слот…");
        search.setText(cosmeticQuery);
        search.setTextColor(WHITE);
        search.setHintTextColor(MUTED);
        MuiUi.textSizePx(search, fs(14F));
        search.setSingleLine(true);
        search.setBackground(MuiUi.solid(0x3304101F, d(6)));
        p.addView(search, at(1032F, 34F, 24F, 56F));
        AbsoluteLayout grid = new AbsoluteLayout(ctx);
        p.addView(grid, at(1032F, 548F, 24F, 102F));
        label(p, "", 14F, WHITE, MuiUi.alumniBold(), 494F, 682F, 90F, 34F);
        TextView pageLbl = (TextView) p.getChildAt(p.getChildCount() - 1);
        button(p, "‹", 36F, 34F, 430F, 682F, false, () -> {
            if (pg[0] > 0) { pg[0]--; cosmeticPage = pg[0]; }
            rebuildCosmeticGrid(grid, shown[0], pg, p);
        });
        button(p, "›", 36F, 34F, 650F, 682F, false, () -> {
            int max = Math.max(0, (shown[0].size() + 11) / 12 - 1);
            if (pg[0] < max) { pg[0]++; cosmeticPage = pg[0]; }
            rebuildCosmeticGrid(grid, shown[0], pg, p);
        });
        Runnable refresh = () -> {
            cosmeticQuery = search.getText() == null ? "" : search.getText().toString();
            shown[0] = filterCosmetics(all, cosmeticQuery);
            int max = Math.max(0, (shown[0].size() + 11) / 12 - 1);
            pg[0] = Math.max(0, Math.min(max, pg[0]));
            cosmeticPage = pg[0];
            rebuildCosmeticGrid(grid, shown[0], pg, p);
            pageLbl.setText((pg[0] + 1) + " / " + (max + 1));
        };
        search.addTextChangedListener(new SimpleWatcher(() -> { pg[0] = 0; refresh.run(); }));
        refresh.run();
    }

    private List<Item> cosmeticItems() {
        List<Item> out = new ArrayList<>();
        for (Item item : CosmeticMod.allCosmetics()) {
            if (item instanceof CosmeticItem ci && ci.hiddenFromMenu()) continue;
            out.add(item);
        }
        return out;
    }

    private List<Item> filterCosmetics(List<Item> all, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return all;
        List<Item> out = new ArrayList<>();
        for (Item item : all) {
            var key = ForgeRegistries.ITEMS.getKey(item);
            String id = key == null ? "" : key.toString().toLowerCase(Locale.ROOT);
            String name = CosmeticNames.of(item).toLowerCase(Locale.ROOT);
            String cat = item instanceof CosmeticItem ci ? ci.category().id() : "";
            if (id.contains(q) || name.contains(q) || cat.contains(q)) out.add(item);
        }
        return out;
    }

    private void rebuildCosmeticGrid(AbsoluteLayout grid, List<Item> items, int[] pg, AbsoluteLayout overlayPanel) {
        grid.removeAllViews();
        int start = pg[0] * 12;
        float cw = 246F, ch = 176F, gap = 8F;
        for (int i = 0; i < 12 && start + i < items.size(); i++) {
            ItemStack stack = new ItemStack(items.get(start + i));
            int col = i % 4;
            int row = i / 4;
            AbsoluteLayout card = new AbsoluteLayout(ctx);
            GradientDrawable bg = MuiUi.gradient(0xFF0A1A33, 0xFF061020, d(10));
            bg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
            card.setBackground(bg);
            card.setClickable(true);
            attachItemTooltip(card, stack);
            var key = ForgeRegistries.ITEMS.getKey(stack.getItem());
            String id = key == null ? "" : key.getPath();
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ImageDrawable art = resourceImage("/assets/coint_cosmetics/textures/gui/cards/" + id + ".png");
            if (art != null) icon.setImageDrawable(art);
            else ItemIcons.apply(icon, stack);
            card.addView(icon, at(86F, 86F, 10F, 16F));
            TextView name = MuiUi.text(ctx, CosmeticNames.of(stack.getItem()), fs(13F), WHITE, MuiUi.alumniBold());
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(name, at(138F, 42F, 100F, 16F));
            if (stack.getItem() instanceof CosmeticItem ci) {
                String cat = L10n.tr(ci.category().displayNameKey());
                TextView catView = MuiUi.text(ctx, cat, fs(11F), CYAN, MuiUi.alumni());
                catView.setSingleLine(true);
                card.addView(catView, at(138F, 20F, 100F, 62F));
            }
            TextView idView = MuiUi.text(ctx, id, fs(10.5F), MUTED, MuiUi.alumni());
            idView.setSingleLine(true);
            idView.setEllipsize(TextUtils.TruncateAt.START);
            card.addView(idView, at(138F, 18F, 100F, 84F));
            card.setOnClickListener(v -> {
                removeActiveOverlay();
                mode = EditMode.COSMETIC;
                editCosmetic = stack.copyWithCount(1);
                formPending = true;
                if (applyForm(true)) {
                    status = "Косметика выбрана: " + CosmeticNames.of(stack.getItem());
                    statusColor = CYAN;
                }
                rebuild();
            });
            grid.addView(card, at(cw, ch, col * (cw + gap), row * (ch + gap)));
        }
        if (items.isEmpty()) {
            TextView empty = MuiUi.text(ctx, "Косметика не найдена", fs(15F), MUTED, MuiUi.alumni());
            empty.setGravity(Gravity.CENTER);
            grid.addView(empty, at(1032F, 120F, 0F, 120F));
        }
    }

    private void openDatePicker() {
        final YearMonth[] month = {YearMonth.from(seasonEnd)};
        final LocalDate[] picked = {seasonEnd.toLocalDate()};
        final Runnable[] rebuildCalendarRef = new Runnable[1];
        AbsoluteLayout p = openOverlay(660F, 566F);
        label(p, "ДАТА ОКОНЧАНИЯ СЕЗОНА", 21F, GOLD, MuiUi.alumniBold(), 24F, 14F, 540F, 30F);
        button(p, "X", 40F, 32F, 596F, 12F, false, this::removeActiveOverlay);

        label(p, "Начало сезона: " + seasonStart.format(DATE_FMT) + " (меняется в конфиге сезона)",
                12F, MUTED, MuiUi.alumni(), 24F, 50F, 612F, 18F);

        final TextView[] monthLabel = new TextView[1];
        monthLabel[0] = MuiUi.text(ctx, "", fs(17F), WHITE, MuiUi.alumniBold());
        monthLabel[0].setGravity(Gravity.CENTER);
        p.addView(monthLabel[0], at(300F, 34F, 180F, 76F));
        button(p, "«", 38F, 32F, 24F, 76F, false, () -> { month[0] = month[0].minusYears(1); if (rebuildCalendarRef[0] != null) rebuildCalendarRef[0].run(); });
        button(p, "‹", 38F, 32F, 66F, 76F, false, () -> { month[0] = month[0].minusMonths(1); if (rebuildCalendarRef[0] != null) rebuildCalendarRef[0].run(); });
        button(p, "›", 38F, 32F, 534F, 76F, false, () -> { month[0] = month[0].plusMonths(1); if (rebuildCalendarRef[0] != null) rebuildCalendarRef[0].run(); });
        button(p, "»", 38F, 32F, 576F, 76F, false, () -> { month[0] = month[0].plusYears(1); if (rebuildCalendarRef[0] != null) rebuildCalendarRef[0].run(); });

        String[] wd = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};
        for (int i = 0; i < 7; i++) {
            TextView w = MuiUi.text(ctx, wd[i], fs(12F), MUTED, MuiUi.alumniBold());
            w.setGravity(Gravity.CENTER);
            p.addView(w, at(76F, 20F, 46F + i * 80F, 116F));
        }
        AbsoluteLayout days = new AbsoluteLayout(ctx);
        p.addView(days, at(560F, 300F, 50F, 142F));

        final TextView[] pickedLabel = new TextView[1];
        pickedLabel[0] = MuiUi.text(ctx, "", fs(13F), CYAN, MuiUi.alumniBold());
        pickedLabel[0].setGravity(Gravity.CENTER);
        p.addView(pickedLabel[0], at(612F, 24F, 24F, 446F));

        Runnable rebuildCalendar = () -> {
            updateCalendarLabels(p, month[0], monthLabel[0]);
            days.removeAllViews();
            LocalDate first = month[0].atDay(1);
            int offset = first.getDayOfWeek().getValue() - 1;
            int length = month[0].lengthOfMonth();
            for (int d = 1; d <= length; d++) {
                LocalDate date = month[0].atDay(d);
                int idx = offset + d - 1;
                int col = idx % 7;
                int row = idx / 7;
                boolean sel = date.equals(picked[0]);
                AbsoluteLayout cell = new AbsoluteLayout(ctx);
                GradientDrawable bg = MuiUi.solid(sel ? 0x332168FF : 0x22000000, d(6));
                if (sel) bg.setStroke(Math.max(1, d(1)), CYAN);
                cell.setBackground(bg);
                cell.setClickable(true);
                TextView num = MuiUi.text(ctx, String.valueOf(d), fs(14F), sel ? WHITE : DIM, MuiUi.alumniBold());
                num.setGravity(Gravity.CENTER);
                cell.addView(num, at(72F, 42F, 0F, 0F));
                cell.setOnClickListener(v -> {
                    picked[0] = date;
                    pickedLabel[0].setText("Выбрано: " + picked[0].format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                            + " 23:59");
                    if (rebuildCalendarRef[0] != null) rebuildCalendarRef[0].run();
                });
                days.addView(cell, at(72F, 42F, col * 80F, row * 46F));
            }
            pickedLabel[0].setText("Выбрано: " + picked[0].format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                    + " 23:59");
        };
        rebuildCalendarRef[0] = rebuildCalendar;
        rebuildCalendar.run();

        button(p, "СЕГОДНЯ", 130F, 34F, 24F, 494F, false, () -> {
            picked[0] = LocalDate.now();
            month[0] = YearMonth.of(picked[0].getYear(), picked[0].getMonthValue());
            if (rebuildCalendarRef[0] != null) rebuildCalendarRef[0].run();
        });
        button(p, "ОТМЕНА", 140F, 38F, 360F, 488F, false, this::removeActiveOverlay);
        button(p, "ПРИМЕНИТЬ", 170F, 38F, 466F, 488F, true, () -> {
            LocalDate date = picked[0];
            if (date == null) return;
            seasonEnd = date.atTime(23, 59, 59);
            removeActiveOverlay();
            status = "Дата окончания: " + seasonEnd.format(DATE_FMT);
            statusColor = CYAN;
            markDirty();
            rebuild();
        });
    }

    private void updateCalendarLabels(AbsoluteLayout p, YearMonth month, TextView monthLabel) {
        monthLabel.setText(monthLabelText(month));
    }

    private String monthLabelText(YearMonth month) {
        String[] names = {"ЯНВАРЬ", "ФЕВРАЛЬ", "МАРТ", "АПРЕЛЬ", "МАЙ", "ИЮНЬ",
                "ИЮЛЬ", "АВГУСТ", "СЕНТЯБРЬ", "ОКТЯБРЬ", "НОЯБРЬ", "ДЕКАБРЬ"};
        return names[month.getMonthValue() - 1] + " " + month.getYear();
    }

    /* -------------------------------------------------------------- overlays */

    private AbsoluteLayout openOverlay(float w, float h) {
        removeActiveOverlay();
        hideTooltip();
        FrameLayout scrim = new FrameLayout(ctx);
        scrim.setBackground(MuiUi.solid(0xD803070C, 0F));
        scrim.setClickable(true);
        AbsoluteLayout content = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(0xFF0C1830, 0xFF060C17, d(16));
        bg.setStroke(Math.max(1, d(1)), 0xFF21428F);
        content.setBackground(bg);
        content.setClickable(true);
        content.setOnClickListener(v -> { });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(d(w), d(h));
        lp.gravity = Gravity.CENTER;
        scrim.addView(content, lp);
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        activeOverlay = scrim;
        bringTooltipToFront();
        return content;
    }

    private void removeActiveOverlay() {
        hideTooltip();
        View overlay = activeOverlay;
        activeOverlay = null;
        if (overlay != null && overlay.getParent() instanceof ViewGroup parent) {
            parent.removeView(overlay);
        }
    }

    /* ------------------------------------------------------------ tooltips */

    private void installTooltipOverlay() {
        if (tooltipSurface == null) tooltipSurface = new TooltipSurface(ctx);
        if (tooltipSurface.getParent() instanceof ViewGroup old) old.removeView(tooltipSurface);
        tooltipSurface.setStack(ItemStack.EMPTY);
        tooltipSurface.setUiScale(s);
        root.addView(tooltipSurface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void bringTooltipToFront() {
        if (tooltipSurface == null || root == null) return;
        if (tooltipSurface.getParent() instanceof ViewGroup old) old.removeView(tooltipSurface);
        root.addView(tooltipSurface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void hideTooltip() {
        if (tooltipSurface != null) tooltipSurface.setStack(ItemStack.EMPTY);
    }

    private void attachRewardTooltip(View view, BpReward reward) {
        if (view == null || reward == null || reward.isEmpty()) return;
        if (reward.isGluons()) {
            final long units = reward.units();
            attachTextTooltip(view, () -> List.of(
                    Component.translatable("coint_ui.bp.gluons").withStyle(ChatFormatting.AQUA),
                    Component.literal(BpReward.money(units)).withStyle(ChatFormatting.GOLD),
                    Component.translatable("coint_ui.bp.gluons_hint").withStyle(ChatFormatting.GRAY)));
        } else if (reward.isCase()) {
            final String caseId = reward.caseId();
            final int count = reward.caseCount();
            attachTextTooltip(view, () -> caseTooltipLines(CaseCatalog.find(caseId), caseId, count));
        } else {
            attachItemTooltip(view, reward.stack());
        }
    }

    private List<Component> caseTooltipLines(CaseDefinition def) {
        return caseTooltipLines(def, def == null ? "" : def.id, 1);
    }

    private List<Component> caseTooltipLines(CaseDefinition def, String fallbackId, int count) {
        String name = def == null ? (fallbackId == null || fallbackId.isBlank() ? "Кейс" : fallbackId) : def.name;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(name == null ? "Кейс" : name).withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal("Кейс боевого пропуска ×" + Math.max(1, count))
                .withStyle(ChatFormatting.GRAY));
        if (def != null) {
            lines.add(Component.literal("id: " + def.id + " · редкость: "
                    + (def.grade == null ? "common" : def.grade)).withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private void attachItemTooltip(View view, ItemStack stack) {
        if (view == null || stack == null || stack.isEmpty()) return;
        final ItemStack shown = stack.copy();
        view.setClickable(true);
        view.setOnHoverListener((v, event) -> {
            if (tooltipSurface == null) return false;
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (in) tooltipSurface.setStack(shown);
            else tooltipSurface.setStack(ItemStack.EMPTY);
            return false;
        });
    }

    private void attachTextTooltip(View view, java.util.function.Supplier<List<Component>> lines) {
        if (view == null) return;
        view.setClickable(true);
        view.setOnHoverListener((v, event) -> {
            if (tooltipSurface == null) return false;
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (in) tooltipSurface.setText(lines.get());
            else tooltipSurface.setStack(ItemStack.EMPTY);
            return false;
        });
    }

    /* --------------------------------------------------------------- helpers */

    private static ImageDrawable resourceImage(String path) {
        if (ART_CACHE.containsKey(path)) return ART_CACHE.get(path);
        try (InputStream in = BpEditorFragment.class.getResourceAsStream(path)) {
            if (in == null) {
                ART_CACHE.put(path, null);
                return null;
            }
            ImageDrawable drawable = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
            ART_CACHE.put(path, drawable);
            return drawable;
        } catch (Throwable t) {
            ART_CACHE.put(path, null);
            return null;
        }
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("(?i)\u00a7[0-9a-fk-orx]", "");
    }

    private static String text(EditText field) {
        if (field == null || field.getText() == null) return "";
        return field.getText().toString();
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static long parseGluons(String value) {
        try {
            String normalized = value == null ? "" : value.trim().replace(',', '.');
            if (normalized.isEmpty()) return 0L;
            BigDecimal decimal = new BigDecimal(normalized);
            if (decimal.signum() <= 0) return 0L;
            return decimal.movePointRight(3).setScale(0, RoundingMode.HALF_UP).longValueExact();
        } catch (Throwable t) {
            return 0L;
        }
    }

    private static String plainMoney(long units) {
        long whole = units / 1000L;
        long frac = units % 1000L;
        if (frac == 0L) return String.valueOf(whole);
        String decimals = String.format(Locale.ROOT, "%03d", frac);
        int end = decimals.length();
        while (end > 0 && decimals.charAt(end - 1) == '0') end--;
        return whole + "." + decimals.substring(0, end);
    }

    private void flipPage(int delta) {
        int target = Math.max(0, Math.min(pages() - 1, page + delta));
        if (target == page) return;
        commitFormSilent();
        UiSounds.click();
        page = target;
        selectedTier = Math.min(levelCount(), page * TIERS_PER_PAGE + 1);
        loadFormFromDraft();
        rebuild();
    }

    /* --------------------------------------------------------------- widgets */

    private static final class SimpleWatcher implements TextWatcher {
        private final Runnable onChange;
        SimpleWatcher(Runnable onChange) { this.onChange = onChange; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { onChange.run(); }
        @Override public void afterTextChanged(Editable s) { }
    }

    private TextView label(AbsoluteLayout parent, String text, float size, int color,
                           icyllis.modernui.text.Typeface face, float x, float y, float w, float h) {
        TextView view = MuiUi.text(ctx, text, fs(size), color, face);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(view, d(w));
        parent.addView(view, at(w, h, x, y));
        return view;
    }

    private EditText field(AbsoluteLayout parent, String hint, String value,
                           float w, float h, float x, float y) {
        EditText field = new EditText(ctx);
        field.setHint(hint);
        field.setText(value == null ? "" : value);
        field.setHintTextColor(MUTED);
        field.setTextColor(WHITE);
        MuiUi.textSizePx(field, fs(14F));
        field.setSingleLine(true);
        field.setBackground(MuiUi.solid(0x3304101F, d(6)));
        parent.addView(field, at(w, h, x, y));
        return field;
    }

    private AbsoluteLayout button(AbsoluteLayout parent, String text, float w, float h,
                                  float x, float y, boolean primary, Runnable click) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = primary
                ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(8))
                : MuiUi.solid(0x3304101F, d(8));
        if (!primary) bg.setStroke(Math.max(1, d(1)), 0xFF2F4A78);
        button.setBackground(bg);
        TextView label = MuiUi.text(ctx, text, fs(14F), primary ? WHITE : MUTED, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        MuiUi.fitToWidth(label, d(w - 10F));
        button.addView(label, at(w, h, 0F, 0F));
        button.setClickable(true);
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (primary) {
                v.setBackground(in ? MuiUi.gradient(0xFF1F6BFF, 0xFF0B52BC, d(8)) : bg);
            } else {
                v.setBackground(in ? MuiUi.solid(0x332F6BD8, d(8)) : bg);
            }
            return false;
        });
        button.setOnClickListener(v -> {
            UiSounds.click();
            click.run();
        });
        parent.addView(button, at(w, h, x, y));
        return button;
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
