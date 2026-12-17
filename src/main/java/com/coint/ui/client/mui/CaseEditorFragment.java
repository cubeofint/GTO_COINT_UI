package com.coint.ui.client.mui;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticNames;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.CaseEditorNetwork;
import com.coint.ui.playerinfo.Privilege;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Graphical case editor (OP 2, opened by {@code /coint cases editor}).
 *
 * <p>Dropdown of case cards, editable display name/grade, reward pool with item/cosmetic/privilege
 * kinds, EMI item search, explicit loot rarity, drop percentage/quantities and privilege duration.
 * Edits are a client draft saved to the server with "СОХРАНИТЬ".</p>
 */
public final class CaseEditorFragment extends Fragment {
    private static final float PANEL_W = 1500F, PANEL_H = 860F;
    private static final int REWARDS_PER_PAGE = 6;
    private static final double CAP_MYSTICAL = CaseDefinition.DEFAULT_MYSTICAL_PCT;
    private static final double CAP_LEGENDARY = CaseDefinition.DEFAULT_LEGENDARY_PCT;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int GOLD = 0xFFFFD166;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;
    private static final int ORANGE = 0xFFFFA53A;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private enum EditKind { ITEM, COSMETIC, PRIVILEGE }

    private static CaseEditorFragment CURRENT;
    private static final Map<String, ImageDrawable> ART_CACHE = new HashMap<>();

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private List<CaseDefinition> cases = new ArrayList<>();
    private String selectedCaseId = "";
    private int selectedReward = -1;
    private int rewardPage = 0;

    private EditKind kind = EditKind.ITEM;
    private ItemStack editItem = ItemStack.EMPTY;
    private ItemStack editCosmetic = ItemStack.EMPTY;
    private String editPrivilege = "";
    private String editDays = "30";
    private String editPercent = "1";
    private String editMysticalPct = "1.5";
    private String editLegendaryPct = "8";
    private String editMin = "1";
    private String editMax = "1";
    private String editRarity = "common";
    private boolean formPending = false;
    private boolean dirty = false;
    private boolean closeAfterSave = false;
    private boolean saving = false;

    private String status = "";
    private int statusColor = MUTED;
    private TextView statusView;
    private TextView saveLabel;
    private EditText nameField;
    private EditText percentField;
    private EditText mysticalPctField;
    private EditText legendaryPctField;
    private EditText minField;
    private EditText maxField;
    private EditText daysField;

    private View activeOverlay;
    private TooltipSurface tooltipSurface;
    private String itemQuery = "";
    private int itemPickerTab = 0;
    private int itemPage = 0;
    private String cosmeticQuery = "";
    private int cosmeticPage = 0;
    private String caseQuery = "";

    public CaseEditorFragment(String json) {
        applyJson(json);
    }

    public static void open(String json) {
        MuiDashboard.openCaseEditor(json);
    }

    public static void result(List<String> errors, String json) {
        CaseEditorFragment current = CURRENT;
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

    private void applyJson(String json) {
        List<CaseDefinition> parsed = CaseCatalog.parseEditor(json);
        cases = new ArrayList<>(parsed);
        if (findDraftCase(selectedCaseId) == null && !cases.isEmpty()) {
            selectedCaseId = cases.get(0).id;
        }
        CaseDefinition def = currentCase();
        if (def == null || def.pool.isEmpty()) selectedReward = -1;
        else selectedReward = Math.max(0, Math.min(def.pool.size() - 1, selectedReward));
        if (selectedReward >= 0) {
            int pageOfSelected = selectedReward / REWARDS_PER_PAGE;
            if (pageOfSelected != rewardPage) rewardPage = pageOfSelected;
        }
        rewardPage = Math.max(0, Math.min(pages() - 1, rewardPage));
        formPending = false;
        loadRewardForm();
    }

    private CaseDefinition currentCase() {
        CaseDefinition def = findDraftCase(selectedCaseId);
        if (def == null && !cases.isEmpty()) {
            def = cases.get(0);
            selectedCaseId = def.id;
        }
        return def;
    }

    private CaseDefinition findDraftCase(String id) {
        if (id == null) return null;
        for (CaseDefinition def : cases) {
            if (def != null && id.equalsIgnoreCase(def.id)) return def;
        }
        return null;
    }

    private List<CaseDefinition.Reward> rewards() {
        CaseDefinition def = currentCase();
        if (def == null) return List.of();
        if (def.pool == null) def.pool = new ArrayList<>();
        return def.pool;
    }

    private CaseDefinition.Reward selectedRewardObj() {
        List<CaseDefinition.Reward> list = rewards();
        if (selectedReward < 0 || selectedReward >= list.size()) return null;
        return list.get(selectedReward);
    }

    private int pages() {
        int n = rewards().size();
        return Math.max(1, (n + REWARDS_PER_PAGE - 1) / REWARDS_PER_PAGE);
    }

    private void clampSelection() {
        if (findDraftCase(selectedCaseId) == null && !cases.isEmpty()) {
            selectedCaseId = cases.get(0).id;
            selectedReward = rewards().isEmpty() ? -1 : 0;
            rewardPage = 0;
        }
        int size = rewards().size();
        if (size == 0) {
            selectedReward = -1;
            rewardPage = 0;
        } else {
            if (selectedReward < 0) selectedReward = 0;
            selectedReward = Math.min(size - 1, selectedReward);
            int pageOfSelected = selectedReward / REWARDS_PER_PAGE;
            if (pageOfSelected != rewardPage) rewardPage = pageOfSelected;
            rewardPage = Math.max(0, Math.min(pages() - 1, rewardPage));
        }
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
        syncFields();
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
        clampSelection();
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
        buildRewardList(panel);
        buildEditorPanel(panel);
        buildFooter(panel);
        installTooltipOverlay();
    }

    private void buildHeader(AbsoluteLayout panel) {
        label(panel, "РЕДАКТОР КЕЙСОВ", 24F, GOLD, MuiUi.alumniBold(), 24F, 12F, 760F, 32F);
        label(panel, "Карточки кейсов · предметы / косметика / привилегии · сохраняется в config/coint_ui/cases.json",
                13F, MUTED, MuiUi.alumni(), 24F, 44F, 1000F, 18F);
        AbsoluteLayout createBtn = button(panel, "СОЗДАТЬ КЕЙС",
                190F, 42F, PANEL_W - 558F, 12F, false, this::openCreateCaseDialog);
        if (createBtn.getChildCount() > 0 && createBtn.getChildAt(0) instanceof TextView tv) {
            tv.setTextColor(WHITE);
        }
        AbsoluteLayout saveBtn = button(panel, dirty ? "СОХРАНИТЬ *" : "СОХРАНИТЬ",
                190F, 42F, PANEL_W - 348F, 12F, true, this::save);
        if (saveBtn.getChildCount() > 0 && saveBtn.getChildAt(0) instanceof TextView tv) saveLabel = tv;
        button(panel, "X", 44F, 42F, PANEL_W - 70F, 12F, false, this::requestClose);
    }

    private void buildTopRow(AbsoluteLayout panel) {
        CaseDefinition def = currentCase();
        // case dropdown card
        AbsoluteLayout caseCard = new AbsoluteLayout(ctx);
        GradientDrawable cbg = MuiUi.solid(0x3304101F, d(10));
        cbg.setStroke(Math.max(1, d(1)), 0xFF2F4A78);
        caseCard.setBackground(cbg);
        caseCard.setClickable(true);
        caseCard.setOnClickListener(v -> {
            UiSounds.click();
            openCasePicker();
        });
        if (def != null) {
            attachTextTooltip(caseCard, () -> caseTooltipLines(def));
            ImageView art = new ImageView(ctx);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ImageDrawable artDrawable = CasesTabView.caseArt(CaseCatalog.artFile(def));
            if (artDrawable != null) art.setImageDrawable(artDrawable);
            else ItemIcons.apply(art, CaseCatalog.icon(def));
            caseCard.addView(art, at(56F, 56F, 8F, 6F));
            TextView name = MuiUi.text(ctx, def.name == null ? def.id : def.name, fs(16F), WHITE, MuiUi.alumniBold());
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            caseCard.addView(name, at(360F, 24F, 72F, 12F));
            TextView meta = MuiUi.text(ctx, "id: " + def.id + " · " + CaseCatalog.gradeLabel(def.grade)
                    + " · наград: " + def.pool.size(), fs(11.5F), MUTED, MuiUi.alumni());
            meta.setSingleLine(true);
            caseCard.addView(meta, at(360F, 18F, 72F, 36F));
        } else {
            label(caseCard, "Нет кейсов", 15F, MUTED, MuiUi.alumni(), 16F, 20F, 420F, 24F);
        }
        TextView arrow = MuiUi.text(ctx, "▼", fs(16F), CYAN, MuiUi.alumniBold());
        arrow.setGravity(Gravity.CENTER);
        caseCard.addView(arrow, at(34F, 24F, 420F, 22F));
        panel.addView(caseCard, at(468F, 68F, 24F, 72F));

        // display name editor
        AbsoluteLayout nameCard = new AbsoluteLayout(ctx);
        GradientDrawable nbg = MuiUi.solid(0x2204101F, d(10));
        nbg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        nameCard.setBackground(nbg);
        label(nameCard, "ОТОБРАЖАЕМОЕ НАЗВАНИЕ", 11.5F, MUTED, MuiUi.alumniBold(), 16F, 7F, 400F, 16F);
        nameField = field(nameCard, "Название кейса", def == null || def.name == null ? "" : def.name,
                508F, 34F, 16F, 25F);
        nameField.addTextChangedListener(new SimpleWatcher(() -> {
            CaseDefinition cur = currentCase();
            if (cur != null) cur.name = text(nameField);
            markDirty();
        }));
        panel.addView(nameCard, at(540F, 68F, 508F, 72F));

        // stats + case grade button
        AbsoluteLayout info = new AbsoluteLayout(ctx);
        GradientDrawable ibg = MuiUi.solid(0x2204101F, d(10));
        ibg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        info.setBackground(ibg);
        int[] counts = poolCounts(def);
        label(info, "Наград: " + (def == null ? 0 : def.pool.size())
                        + "  ·  предметы " + counts[0] + " · косметика " + counts[1] + " · привилегии " + counts[2],
                11.5F, WHITE, MuiUi.alumni(), 14F, 7F, 384F, 18F);
        button(info, "РЕДКОСТЬ: " + (def == null ? "—" : CaseCatalog.gradeLabel(def.grade)) + "  ▼",
                258F, 28F, 14F, 30F, false, this::openCaseGradePicker);
        boolean guaranteeOn = def != null && def.guarantee;
        AbsoluteLayout guaranteeBtn = button(info,
                def == null ? "ГАРАНТ: —" : (guaranteeOn ? "ГАРАНТ: ВКЛ" : "ГАРАНТ: ВЫКЛ"),
                122F, 28F, 276F, 30F, false, this::toggleGuarantee);
        if (guaranteeBtn.getChildCount() > 0 && guaranteeBtn.getChildAt(0) instanceof TextView gtv) {
            gtv.setTextColor(def == null ? MUTED : (guaranteeOn ? 0xFF4ADE80 : MUTED));
        }
        panel.addView(info, at(412F, 68F, 1064F, 72F));
    }

    private int[] poolCounts(CaseDefinition def) {
        int items = 0, cosmetics = 0, privileges = 0;
        if (def != null && def.pool != null) {
            for (CaseDefinition.Reward r : def.pool) {
                if (r == null) continue;
                String k = CaseCatalog.rewardKind(r);
                if (CaseCatalog.KIND_COSMETIC.equals(k)) cosmetics++;
                else if (CaseCatalog.KIND_PRIVILEGE.equals(k)) privileges++;
                else items++;
            }
        }
        return new int[]{items, cosmetics, privileges};
    }

    private void buildRewardList(AbsoluteLayout panel) {
        CaseDefinition def = currentCase();
        int total = rewards().size();
        label(panel, "НАГРАДЫ КЕЙСА · " + total, 16F, GOLD, MuiUi.alumniBold(), 24F, 152F, 360F, 26F);
        int p = pages();
        button(panel, "‹", 36F, 28F, 528F, 150F, false, () -> flipPage(-1));
        TextView pgLbl = MuiUi.text(ctx, (rewardPage + 1) + " / " + p, fs(14F), WHITE, MuiUi.alumniBold());
        pgLbl.setGravity(Gravity.CENTER);
        panel.addView(pgLbl, at(70F, 28F, 568F, 150F));
        button(panel, "›", 36F, 28F, 642F, 150F, false, () -> flipPage(1));

        AbsoluteLayout box = new AbsoluteLayout(ctx);
        GradientDrawable bbg = MuiUi.solid(0x2204101F, d(10));
        bbg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        box.setBackground(bbg);
        panel.addView(box, at(700F, 516F, 24F, 184F));

        List<CaseDefinition.Reward> list = rewards();
        int start = rewardPage * REWARDS_PER_PAGE;
        if (list.isEmpty()) {
            TextView empty = MuiUi.text(ctx, "В пуле пока нет наград — нажми «ДОБАВИТЬ»", fs(15F), MUTED, MuiUi.alumni());
            empty.setGravity(Gravity.CENTER);
            box.addView(empty, at(680F, 80F, 10F, 200F));
        } else {
            for (int i = 0; i < REWARDS_PER_PAGE && start + i < list.size(); i++) {
                int index = start + i;
                CaseDefinition.Reward reward = list.get(index);
                boolean selected = index == selectedReward;
                AbsoluteLayout row = new AbsoluteLayout(ctx);
                int rowRarityColor = CaseCatalog.rewardColor(reward == null ? "common" : effectiveRarity(reward, def));
                GradientDrawable rbg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{
                                blend(rowRarityColor, 0xFF0C1830, selected ? 0.58F : 0.76F),
                                blend(rowRarityColor, 0xFF05090F, selected ? 0.78F : 0.90F)
                        });
                rbg.setCornerRadius(d(8));
                rbg.setStroke(Math.max(1, d(selected ? 3 : 2)),
                        selected ? rowRarityColor : withAlpha(rowRarityColor, 0xCC));
                row.setBackground(rbg);
                row.setClickable(true);
                attachRewardTooltip(row, reward);
                if (reward != null) {
                    ItemStack stack = CaseCatalog.stack(reward, 1);
                    if (!stack.isEmpty()) {
                        ImageView icon = new ImageView(ctx);
                        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        String cosmeticArt = cosmeticArtPath(stack);
                        if (cosmeticArt != null) {
                            ImageDrawable art = resourceImage(cosmeticArt);
                            if (art != null) icon.setImageDrawable(art);
                            else ItemIcons.apply(icon, stack);
                        } else {
                            ItemIcons.apply(icon, stack);
                        }
                        boolean rowPrivilege = CaseCatalog.KIND_PRIVILEGE.equals(CaseCatalog.rewardKind(reward));
                        float rowIcon = rowPrivilege ? 52F : 46F;
                        row.addView(icon, at(rowIcon, rowIcon,
                                33F - rowIcon / 2F, 38F - rowIcon / 2F));
                    }

                    String rarity = effectiveRarity(reward, def);
                    int rarityText = blend(rowRarityColor, 0xFFFFFFFF, 0.30F);
                    TextView idx = MuiUi.text(ctx, "#" + (index + 1), fs(13F), rarityText, MuiUi.alumniBold());
                    idx.setGravity(Gravity.CENTER);
                    row.addView(idx, at(38F, 20F, 62F, 8F));

                    TextView title = MuiUi.text(ctx, rewardDisplayName(reward), fs(14F), WHITE, MuiUi.alumniBold());
                    title.setSingleLine(true);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    row.addView(title, at(430F, 21F, 104F, 8F));

                    String sub = kindLabel(reward) + " · " + CaseCatalog.rewardLabel(rarity)
                            + " · вес " + reward.weight + " · " + amountLabel(reward);
                    TextView meta = MuiUi.text(ctx, sub, fs(11.5F), MUTED, MuiUi.alumni());
                    meta.setSingleLine(true);
                    row.addView(meta, at(430F, 18F, 104F, 32F));

                    TextView chance = MuiUi.text(ctx, chanceLabel(reward, def), fs(11.5F), rarityText, MuiUi.alumniBold());
                    chance.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                    row.addView(chance, at(110F, 20F, 552F, 30F));
                }
                row.setOnClickListener(v -> {
                    UiSounds.click();
                    hideTooltip();
                    syncFields();
                    commitFormSilent();
                    selectedReward = index;
                    loadRewardForm();
                    rebuild();
                });
                box.addView(row, at(680F, 76F, 10F, 10F + i * 82F));
            }
        }

        button(panel, "+ ДОБАВИТЬ", 212F, 38F, 24F, 716F, true, this::addReward);
        button(panel, "ДУБЛИРОВАТЬ", 206F, 38F, 248F, 716F, false, this::duplicateReward);
        button(panel, "УДАЛИТЬ", 206F, 38F, 466F, 716F, false, this::deleteReward);
    }

    private String effectiveRarity(CaseDefinition.Reward reward, CaseDefinition def) {
        if (reward == null) return "common";
        if (reward.rarity != null && !reward.rarity.isBlank()) return reward.rarity.trim().toLowerCase(Locale.ROOT);
        return CaseCatalog.rewardRarity(reward, def == null ? 0 : def.totalWeight());
    }

    private String kindLabel(CaseDefinition.Reward reward) {
        String kind = CaseCatalog.rewardKind(reward);
        if (CaseCatalog.KIND_COSMETIC.equals(kind)) return "косметика";
        if (CaseCatalog.KIND_PRIVILEGE.equals(kind)) return "привилегия";
        return "предмет";
    }

    private String rewardDisplayName(CaseDefinition.Reward reward) {
        if (reward == null) return "—";
        String kind = CaseCatalog.rewardKind(reward);
        if (CaseCatalog.KIND_PRIVILEGE.equals(kind)) {
            String label = CaseCatalog.privilegeLabel(reward.privilege);
            return "Привилегия «" + label + "» " + whenLabel(reward.days);
        }
        if (CaseCatalog.KIND_COSMETIC.equals(kind)) {
            ItemStack stack = CaseCatalog.stack(reward, 1);
            if (!stack.isEmpty()) return clean(CosmeticNames.of(stack.getItem()));
            return "Косметика";
        }
        ItemStack stack = CaseCatalog.stack(reward, 1);
        return stack.isEmpty() ? "не выбран предмет" : clean(stack.getHoverName().getString());
    }

    private String whenLabel(int days) {
        if (days <= 0) return "навсегда";
        if (days == 30) return "на месяц";
        return "на " + days + " дн.";
    }

    private String amountLabel(CaseDefinition.Reward reward) {
        if (reward == null) return "×1";
        String kind = CaseCatalog.rewardKind(reward);
        if (!CaseCatalog.KIND_ITEM.equals(kind)) return "×1";
        return reward.min == reward.max ? "×" + reward.min : "×" + reward.min + "–" + reward.max;
    }

    private String chanceLabel(CaseDefinition.Reward reward, CaseDefinition def) {
        if (reward == null || def == null) return "";
        int total = 0;
        for (CaseDefinition.Reward r : def.pool) if (r != null && r.weight > 0) total += r.weight;
        if (total <= 0 || reward.weight <= 0) return "";
        double pct = 100.0 * reward.weight / total;
        return String.format(Locale.ROOT, pct >= 10 ? "%.0f%%" : pct >= 1 ? "%.1f%%" : "%.2f%%", pct);
    }

    private static String percentInput(CaseDefinition.Reward reward, CaseDefinition def) {
        if (reward == null || def == null) return "";
        int total = 0;
        if (def.pool != null) {
            for (CaseDefinition.Reward r : def.pool) {
                if (r != null && r.weight > 0) total += r.weight;
            }
        }
        if (total <= 0 || reward.weight <= 0) return "";
        double pct = 100.0 * reward.weight / total;
        String s = String.format(Locale.ROOT, "%.4f", pct);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static double parsePercent(String value) {
        if (value == null) return -1D;
        String s = value.trim().replace(',', '.');
        if (s.endsWith("%")) s = s.substring(0, s.length() - 1).trim();
        try {
            double d = Double.parseDouble(s);
            return Double.isFinite(d) ? d : -1D;
        } catch (Throwable ignored) {
            return -1D;
        }
    }

    private static double rarityCap(CaseDefinition def, String rarity) {
        if (def == null) return -1D;
        if ("mystical".equals(rarity)) return safeCategoryCap(def.mysticalPct, CAP_MYSTICAL);
        if ("legendary".equals(rarity)) return safeCategoryCap(def.legendaryPct, CAP_LEGENDARY);
        return -1D;
    }

    private static double safeCategoryCap(double value, double fallback) {
        return Double.isFinite(value) && value > 0D && value < 100D ? value : fallback;
    }

    private static int[] distributeProportional(int total, List<Integer> weights) {
        int n = weights.size();
        int[] out = new int[n];
        if (n == 0) return out;
        if (total <= n) {
            for (int i = 0; i < n; i++) out[i] = 1;
            return out;
        }
        int extra = total - n;
        long sum = 0L;
        for (int w : weights) sum += Math.max(1, w);
        double[] frac = new double[n];
        int used = 0;
        for (int i = 0; i < n; i++) {
            out[i] = 1;
            double exact = sum <= 0L ? (double) extra / n
                    : (double) extra * Math.max(1, weights.get(i)) / sum;
            int add = (int) Math.floor(exact);
            out[i] += add;
            used += add;
            frac[i] = exact - add;
        }
        int rem = extra - used;
        if (rem > 0) {
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < n; i++) order.add(i);
            order.sort((a, b) -> {
                int cmp = Double.compare(frac[b], frac[a]);
                return cmp != 0 ? cmp : Integer.compare(a, b);
            });
            for (int k = 0; k < rem && k < n; k++) out[order.get(k)]++;
        }
        return out;
    }

    /**
     * Keeps rarity groups at the per-case category limits (defaults: mystical 1.5%,
     * legendary 8%; both are editable in the editor). Other rewards are the denominator;
     * each group weight is solved to hit its category limit exactly. With requestedPct >= 0
     * the edited reward keeps that share (clamped to the category limit and to leaving at
     * least weight 1 for every other reward in the group); otherwise existing group ratios
     * are preserved (used after duplicating a reward).
     */
    private boolean normalizeCappedGroup(CaseDefinition def, int selectedIndex,
                                         double requestedPct, boolean showErrors) {
        if (def == null || def.pool == null || def.pool.isEmpty()) return true;
        if (selectedIndex < 0 || selectedIndex >= def.pool.size()) return true;
        if (def.pool.get(selectedIndex) == null) return true;

        double mystCap = safeCategoryCap(def.mysticalPct, CAP_MYSTICAL);
        double legCap = safeCategoryCap(def.legendaryPct, CAP_LEGENDARY);
        List<Integer> mystIdx = new ArrayList<>();
        List<Integer> legIdx = new ArrayList<>();
        List<Integer> otherIdx = new ArrayList<>();
        for (int i = 0; i < def.pool.size(); i++) {
            CaseDefinition.Reward r = def.pool.get(i);
            if (r == null) continue;
            String rarity = effectiveRarity(r, def);
            if ("mystical".equals(rarity)) mystIdx.add(i);
            else if ("legendary".equals(rarity)) legIdx.add(i);
            else otherIdx.add(i);
        }
        boolean hasCaps = !mystIdx.isEmpty() || !legIdx.isEmpty();
        // Without non-capped rewards there is nothing to fill 100% around the limits.
        if (hasCaps && otherIdx.isEmpty()) return true;
        if (!hasCaps && otherIdx.size() <= 1) {
            if (!otherIdx.isEmpty()) def.pool.get(otherIdx.get(0)).weight = 10_000;
            return true;
        }

        long total = 10_000L;
        while (true) {
            long m = mystIdx.isEmpty() ? 0L : Math.max(1L,
                    Math.round(total * mystCap / 100.0D));
            long l = legIdx.isEmpty() ? 0L : Math.max(1L,
                    Math.round(total * legCap / 100.0D));
            if (m >= mystIdx.size() && l >= legIdx.size()
                    && total - m - l >= otherIdx.size()) break;
            total *= 2L;
            if (total > 5_000_000L) {
                return fail(showErrors, "Слишком много наград для расчёта процентов");
            }
        }
        int mystTarget = mystIdx.isEmpty() ? 0 : (int) Math.max(1L,
                Math.round(total * mystCap / 100.0D));
        int legTarget = legIdx.isEmpty() ? 0 : (int) Math.max(1L,
                Math.round(total * legCap / 100.0D));
        int otherTarget = (int) total - mystTarget - legTarget;
        if (!assignNormalizedGroup(def, mystIdx, mystTarget, selectedIndex, requestedPct,
                mystCap, total, showErrors)) return false;
        if (!assignNormalizedGroup(def, legIdx, legTarget, selectedIndex, requestedPct,
                legCap, total, showErrors)) return false;
        if (!assignNormalizedGroup(def, otherIdx, otherTarget, selectedIndex, requestedPct,
                0D, total, showErrors)) return false;
        return true;
    }

    private boolean assignNormalizedGroup(CaseDefinition def, List<Integer> idx, int target,
                                          int selectedIndex, double requestedPct, double cap,
                                          long total, boolean showErrors) {
        if (idx.isEmpty()) return true;
        int n = idx.size();
        if (target < n) {
            return fail(showErrors, "Слишком много лотов в категории для лимита "
                    + (cap > 0D ? capLabel(cap) + "%" : "шансов"));
        }
        if (n == 1) {
            def.pool.get(idx.get(0)).weight = target;
            return true;
        }
        int selectedPos = idx.indexOf(selectedIndex);
        if (selectedPos >= 0 && requestedPct >= 0D) {
            int maxSelected = target - (n - 1);
            double wanted = requestedPct;
            if (cap > 0D) wanted = Math.min(cap, wanted);
            wanted = Math.max(0.0001D, wanted);
            long desired = Math.round(total * wanted / 100.0D);
            if (desired < 1L) desired = 1L;
            if (desired > maxSelected) desired = maxSelected;
            if (desired > 1_000_000L) return fail(showErrors, "Слишком большой вес награды");
            def.pool.get(selectedIndex).weight = (int) desired;
            int remaining = target - (int) desired;
            List<Integer> others = new ArrayList<>();
            List<Integer> weights = new ArrayList<>();
            for (int i : idx) {
                if (i == selectedIndex) continue;
                others.add(i);
                CaseDefinition.Reward r = def.pool.get(i);
                weights.add(r == null ? 1 : Math.max(1, r.weight));
            }
            int[] ws = distributeProportional(remaining, weights);
            for (int k = 0; k < others.size(); k++) {
                CaseDefinition.Reward r = def.pool.get(others.get(k));
                if (r != null) r.weight = ws[k];
            }
        } else {
            List<Integer> weights = new ArrayList<>();
            for (int i : idx) {
                CaseDefinition.Reward r = def.pool.get(i);
                weights.add(r == null ? 1 : Math.max(1, r.weight));
            }
            int[] ws = distributeProportional(target, weights);
            for (int k = 0; k < idx.size(); k++) {
                CaseDefinition.Reward r = def.pool.get(idx.get(k));
                if (r != null) r.weight = ws[k];
            }
        }
        return true;
    }

    private static String capLabel(double cap) {
        return cap == Math.rint(cap) ? String.valueOf((int) cap) : String.valueOf(cap);
    }

    private void buildEditorPanel(AbsoluteLayout panel) {
        AbsoluteLayout ed = new AbsoluteLayout(ctx);
        GradientDrawable ebg = MuiUi.solid(0x3304101F, d(12));
        ebg.setStroke(Math.max(1, d(1)), 0xFF1B3466);
        ed.setBackground(ebg);
        panel.addView(ed, at(732F, 636F, 744F, 152F));

        CaseDefinition def = currentCase();
        CaseDefinition.Reward current = selectedRewardObj();
        int total = rewards().size();
        label(ed, current == null ? "НАГРАДА" : "НАГРАДА #" + (selectedReward + 1), 18F, WHITE, MuiUi.alumniBold(),
                18F, 12F, 320F, 26F);
        String pos = current == null ? ("всего: " + total) : ("#" + (selectedReward + 1) + " из " + total);
        TextView posView = MuiUi.text(ctx, pos, fs(12F), MUTED, MuiUi.alumni());
        posView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        ed.addView(posView, at(320F, 26F, 392F, 12F));

        if (current == null) {
            TextView none = MuiUi.text(ctx, "Выбери награду слева или добавь новую.\n"
                            + "Типы наград: предмет, косметика, привилегия (LuckPerms-группа).",
                    fs(15F), MUTED, MuiUi.alumni());
            none.setGravity(Gravity.CENTER);
            ed.addView(none, at(680F, 120F, 26F, 180F));
            return;
        }

        // preview
        AbsoluteLayout preview = new AbsoluteLayout(ctx);
        preview.setBackground(MuiUi.solid(0x2204101F, d(8)));
        attachRewardTooltip(preview, current);
        ed.addView(preview, at(696F, 74F, 18F, 88F));
        ItemStack previewStack = CaseCatalog.stack(current, 1);
        if (!previewStack.isEmpty()) {
            ImageView pIcon = new ImageView(ctx);
            pIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            String pArt = cosmeticArtPath(previewStack);
            ImageDrawable artDrawable = pArt == null ? null : resourceImage(pArt);
            if (artDrawable != null) pIcon.setImageDrawable(artDrawable);
            else ItemIcons.apply(pIcon, previewStack);
            boolean previewPrivilege = CaseCatalog.KIND_PRIVILEGE.equals(CaseCatalog.rewardKind(current));
            float previewIcon = previewPrivilege ? 62F : 54F;
            preview.addView(pIcon, at(previewIcon, previewIcon,
                    37F - previewIcon / 2F, 37F - previewIcon / 2F));
        } else {
            TextView dash = MuiUi.text(ctx, "—", fs(28F), MUTED, MuiUi.alumniBold());
            dash.setGravity(Gravity.CENTER);
            preview.addView(dash, at(54F, 54F, 10F, 10F));
        }
        TextView pTitle = MuiUi.text(ctx, rewardDisplayName(current), fs(15.5F), WHITE, MuiUi.alumniBold());
        pTitle.setSingleLine(true);
        pTitle.setEllipsize(TextUtils.TruncateAt.END);
        preview.addView(pTitle, at(590F, 22F, 76F, 8F));
        String rarity = effectiveRarity(current, def);
        TextView pMeta = MuiUi.text(ctx, kindLabel(current) + " · " + CaseCatalog.rewardLabel(rarity)
                        + " · вес " + current.weight + " · " + chanceLabel(current, def),
                fs(12.5F), CYAN, MuiUi.alumni());
        pMeta.setSingleLine(true);
        preview.addView(pMeta, at(590F, 18F, 76F, 32F));
        String extra = "id: " + (current.item == null || current.item.isBlank() ? "—" : current.item);
        if (CaseCatalog.KIND_PRIVILEGE.equals(CaseCatalog.rewardKind(current))) {
            extra = "группа LuckPerms: " + current.privilege + " · " + whenLabel(current.days);
        }
        TextView pExtra = MuiUi.text(ctx, extra, fs(11.5F), MUTED, MuiUi.alumni());
        pExtra.setSingleLine(true);
        pExtra.setEllipsize(TextUtils.TruncateAt.END);
        preview.addView(pExtra, at(590F, 16F, 76F, 52F));

        // type tabs
        String[] tabs = {"ПРЕДМЕТ", "КОСМЕТИКА", "ПРИВИЛЕГИЯ"};
        EditKind[] kinds = {EditKind.ITEM, EditKind.COSMETIC, EditKind.PRIVILEGE};
        for (int i = 0; i < 3; i++) {
            EditKind tabKind = kinds[i];
            boolean active = kind == tabKind;
            AbsoluteLayout b = new AbsoluteLayout(ctx);
            GradientDrawable bbg = MuiUi.solid(active ? 0x332168FF : 0x22000000, d(8));
            if (active) bbg.setStroke(Math.max(1, d(1)), CYAN);
            b.setBackground(bbg);
            TextView t = MuiUi.text(ctx, tabs[i], fs(12F), active ? WHITE : MUTED, MuiUi.alumniBold());
            t.setGravity(Gravity.CENTER);
            MuiUi.fitToWidth(t, d(212F));
            b.addView(t, at(220F, 32F, 0F, 0F));
            b.setClickable(true);
            b.setOnClickListener(v -> {
                UiSounds.click();
                switchKind(tabKind);
            });
            ed.addView(b, at(220F, 32F, 18F + i * 232F, 44F));
        }

        percentField = null;
        mysticalPctField = null;
        legendaryPctField = null;
        minField = null;
        maxField = null;
        daysField = null;
        if (kind == EditKind.ITEM) buildItemForm(ed);
        else if (kind == EditKind.COSMETIC) buildCosmeticForm(ed);
        else buildPrivilegeForm(ed);
        buildCategoryLimitFields(ed);

        button(ed, "ПРИМЕНИТЬ", 220F, 42F, 18F, 516F, true, () -> {
            syncFields();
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
        label(ed, "Изменения применяются к черновику кнопкой «Применить» или при сохранении.\n"
                        + "Шанс задаётся в процентах; лимиты категорий — вручную, вес пересчитывается автоматически.",
                11.5F, MUTED, MuiUi.alumni(), 18F, 570F, 696F, 50F);
    }

    private void buildCategoryLimitFields(AbsoluteLayout ed) {
        CaseDefinition def = currentCase();
        if (def == null) return;
        if (editMysticalPct == null || editMysticalPct.isBlank()) {
            editMysticalPct = formatPercentValue(def.mysticalPct);
        }
        if (editLegendaryPct == null || editLegendaryPct.isBlank()) {
            editLegendaryPct = formatPercentValue(def.legendaryPct);
        }
        label(ed, "ЛИМИТ МИФИК, %", 11.5F, MUTED, MuiUi.alumniBold(),
                18F, 430F, 120F, 16F);
        mysticalPctField = field(ed, "1.5", editMysticalPct, 90F, 34F, 18F, 448F);
        mysticalPctField.addTextChangedListener(new SimpleWatcher(() -> {
            editMysticalPct = text(mysticalPctField);
            markFormEdited();
        }));
        label(ed, "ЛИМИТ ЛЕГЕНД, %", 11.5F, MUTED, MuiUi.alumniBold(),
                122F, 430F, 140F, 16F);
        legendaryPctField = field(ed, "8", editLegendaryPct, 90F, 34F, 122F, 448F);
        legendaryPctField.addTextChangedListener(new SimpleWatcher(() -> {
            editLegendaryPct = text(legendaryPctField);
            markFormEdited();
        }));
        label(ed, "Ручной лимит категории: веса пересчитываются по «Применить» или «Сохранить»",
                11F, MUTED, MuiUi.alumni(), 226F, 448F, 510F, 34F);
    }

    private static String formatPercentValue(double value) {
        if (!Double.isFinite(value) || value <= 0D) return "0";
        String s = String.format(Locale.ROOT, "%.4f", value);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private void buildItemForm(AbsoluteLayout ed) {
        label(ed, "ПРЕДМЕТ", 12F, MUTED, MuiUi.alumniBold(), 18F, 174F, 300F, 16F);
        String name = editItem.isEmpty() ? "не выбран" : clean(editItem.getHoverName().getString());
        TextView itemName = label(ed, name, 14F, editItem.isEmpty() ? MUTED : WHITE, MuiUi.alumni(),
                18F, 192F, 696F, 28F);
        if (!editItem.isEmpty()) attachItemTooltip(itemName, editItem);
        button(ed, "ВЫБРАТЬ ПРЕДМЕТ (EMI)", 330F, 36F, 18F, 224F, false, this::openItemPicker);
        button(ed, "ИЗ РУКИ", 160F, 36F, 356F, 224F, false, this::pickHeldItem);
        label(ed, "NBT сохраняется", 11.5F, MUTED, MuiUi.alumni(), 528F, 224F, 184F, 36F);

        label(ed, "ШАНС, %", 12F, MUTED, MuiUi.alumniBold(), 18F, 284F, 110F, 16F);
        percentField = field(ed, "0.15", editPercent, 96F, 34F, 18F, 302F);
        percentField.addTextChangedListener(new SimpleWatcher(() -> { editPercent = text(percentField); markFormEdited(); }));
        label(ed, "MIN", 12F, MUTED, MuiUi.alumniBold(), 134F, 284F, 60F, 16F);
        minField = field(ed, "1", editMin, 82F, 34F, 134F, 302F);
        minField.addTextChangedListener(new SimpleWatcher(() -> { editMin = text(minField); markFormEdited(); }));
        label(ed, "MAX", 12F, MUTED, MuiUi.alumniBold(), 236F, 284F, 60F, 16F);
        maxField = field(ed, "1", editMax, 82F, 34F, 236F, 302F);
        maxField.addTextChangedListener(new SimpleWatcher(() -> { editMax = text(maxField); markFormEdited(); }));
        label(ed, "1–64", 12F, MUTED, MuiUi.alumni(), 330F, 302F, 100F, 34F);

        buildRarityRow(ed, 348F);
    }

    private void buildCosmeticForm(AbsoluteLayout ed) {
        label(ed, "КОСМЕТИКА", 12F, MUTED, MuiUi.alumniBold(), 18F, 174F, 300F, 16F);
        String name = editCosmetic.isEmpty() ? "не выбрана" : CosmeticNames.of(editCosmetic.getItem());
        TextView cosmeticName = label(ed, name, 14F, editCosmetic.isEmpty() ? MUTED : WHITE, MuiUi.alumni(),
                18F, 192F, 696F, 28F);
        if (!editCosmetic.isEmpty()) attachItemTooltip(cosmeticName, editCosmetic);
        button(ed, "ВЫБРАТЬ КОСМЕТИКУ", 360F, 38F, 18F, 224F, false, this::openCosmeticPicker);
        String id = "id: —";
        if (!editCosmetic.isEmpty()) {
            var key = ForgeRegistries.ITEMS.getKey(editCosmetic.getItem());
            id = "id: " + (key == null ? "?" : key.toString());
            if (editCosmetic.getItem() instanceof CosmeticItem ci) {
                id += " · слот: " + L10n.tr(ci.category().displayNameKey());
            }
        }
        label(ed, id, 12F, MUTED, MuiUi.alumni(), 18F, 272F, 696F, 20F);

        label(ed, "ШАНС, %", 12F, MUTED, MuiUi.alumniBold(), 18F, 300F, 110F, 16F);
        percentField = field(ed, "0.15", editPercent, 96F, 34F, 18F, 318F);
        percentField.addTextChangedListener(new SimpleWatcher(() -> { editPercent = text(percentField); markFormEdited(); }));
        label(ed, "Количество: 1 (разблокировка в меню косметики)", 12F, MUTED, MuiUi.alumni(),
                134F, 318F, 500F, 34F);
        buildRarityRow(ed, 366F);
    }

    private void buildPrivilegeForm(AbsoluteLayout ed) {
        label(ed, "ПРИВИЛЕГИЯ (LuckPerms-группа)", 12F, MUTED, MuiUi.alumniBold(), 18F, 174F, 500F, 16F);
        List<Privilege> options = new ArrayList<>();
        for (Privilege p : Privilege.values()) {
            if (p == Privilege.PLAYER || p == Privilege.PREMIUM) continue;
            options.add(p);
        }
        // Paid privilege tiers from Singularity down to Thorium (Premium is full battle-pass access).
        options.sort((a, b) -> Integer.compare(b.weight, a.weight));
        int cols = 4;
        float bw = 166F, bh = 32F, gap = 6F;
        for (int i = 0; i < options.size() && i < 12; i++) {
            Privilege p = options.get(i);
            String key = p.name().toLowerCase(Locale.ROOT);
            boolean active = key.equalsIgnoreCase(editPrivilege);
            int col = i % cols;
            int row = i / cols;
            AbsoluteLayout b = new AbsoluteLayout(ctx);
            GradientDrawable bbg = MuiUi.solid(active ? 0x332168FF : 0x22000000, d(7));
            if (active) bbg.setStroke(Math.max(1, d(1)), p.color | 0xFF000000);
            b.setBackground(bbg);
            TextView t = MuiUi.text(ctx, p.label, fs(12F), active ? WHITE : p.color, MuiUi.alumniBold());
            t.setGravity(Gravity.CENTER);
            MuiUi.fitToWidth(t, d(bw - 8F));
            b.addView(t, at(bw, bh, 0F, 0F));
            b.setClickable(true);
            attachTextTooltip(b, () -> List.of(
                    Component.literal(p.label).withStyle(ChatFormatting.GOLD),
                    Component.literal(privilegeDescription(key)).withStyle(ChatFormatting.WHITE),
                    Component.literal("Группа LuckPerms: group." + key).withStyle(ChatFormatting.GRAY)));
            b.setOnClickListener(v -> {
                UiSounds.click();
                syncFields();
                editPrivilege = key;
                formPending = true;
                applyForm(true);
                rebuild();
            });
            ed.addView(b, at(bw, bh, 18F + col * (bw + gap), 194F + row * (bh + gap)));
        }
        int rows = Math.max(1, (Math.min(options.size(), 12) + cols - 1) / cols);
        float y = 194F + rows * (bh + gap) + 4F;
        label(ed, "СРОК, ДНЕЙ (0 = навсегда)", 12F, MUTED, MuiUi.alumniBold(), 18F, y, 260F, 16F);
        daysField = field(ed, "30", editDays, 96F, 34F, 18F, y + 18F);
        daysField.addTextChangedListener(new SimpleWatcher(() -> { editDays = text(daysField); markFormEdited(); }));
        String preview = editPrivilege.isBlank() ? "выбери привилегию выше"
                : "«" + CaseCatalog.privilegeLabel(editPrivilege) + "» "
                + whenLabel(parseInt(editDays, 30));
        label(ed, preview, 13F, CYAN, MuiUi.alumni(), 130F, y + 18F, 580F, 34F);

        float rowY = y + 62F;
        label(ed, "ШАНС, %", 12F, MUTED, MuiUi.alumniBold(), 18F, rowY, 110F, 16F);
        percentField = field(ed, "0.15", editPercent, 96F, 34F, 18F, rowY + 18F);
        percentField.addTextChangedListener(new SimpleWatcher(() -> { editPercent = text(percentField); markFormEdited(); }));
        buildRarityRow(ed, rowY, 134F);
    }

    private static String privilegeDescription(String key) {
        return switch (key == null ? "" : key.toLowerCase(Locale.ROOT)) {
            case "thorium" -> "/feed /heal и дополнительный приват · от 159 кварков / мес";
            case "uranium" -> "/repair и дополнительная прогрузка чанков · от 445 кварков / мес";
            case "plutonium" -> "Сохранение инвентаря при смерти · от 990 кварков / мес";
            case "quantum" -> "Откаты команды выключены и доступен полёт · от 1 890 кварков / мес";
            case "fusion" -> "Бессмертие и настройка цвета сообщений в ЛК · от 2 990 кварков / мес";
            case "singularity" -> "//dset (креатив для декора), /vanish, /tpl и свой префикс · от 4 490 кварков / мес";
            default -> "";
        };
    }

    private void buildRarityRow(AbsoluteLayout ed, float y) {
        buildRarityRow(ed, y, 18F);
    }

    private void buildRarityRow(AbsoluteLayout ed, float y, float x) {
        label(ed, "РЕДКОСТЬ ЛУТА", 12F, MUTED, MuiUi.alumniBold(), x, y, 220F, 16F);
        String label = CaseCatalog.rewardLabel(editRarity) + "  ▼";
        button(ed, label, 270F, 36F, x, y + 18F, false, this::openRewardRarityPicker);
        float noteX = x + 282F;
        float noteW = Math.max(80F, 714F - noteX);
        label(ed, "редкость задаётся вручную и не зависит от веса", 11.5F, MUTED, MuiUi.alumni(),
                noteX, y + 18F, noteW, 36F);
    }

    /* -------------------------------------------------------------- form logic */

    private void switchKind(EditKind next) {
        if (next == kind) return;
        syncFields();
        commitFormSilent();
        kind = next;
        formPending = false;
        if (next == EditKind.PRIVILEGE && (editPrivilege == null || editPrivilege.isBlank())) {
            editPrivilege = "quantum";
        }
        if (next == EditKind.COSMETIC && editCosmetic == null) editCosmetic = ItemStack.EMPTY;
        if (next == EditKind.ITEM && editItem == null) editItem = ItemStack.EMPTY;
        rebuild();
    }

    private void loadRewardForm() {
        CaseDefinition.Reward r = selectedRewardObj();
        CaseDefinition def = currentCase();
        editItem = ItemStack.EMPTY;
        editCosmetic = ItemStack.EMPTY;
        editPrivilege = "";
        editDays = "30";
        editPercent = "1";
        editMysticalPct = formatPercentValue(def == null ? CAP_MYSTICAL
                : safeCategoryCap(def.mysticalPct, CAP_MYSTICAL));
        editLegendaryPct = formatPercentValue(def == null ? CAP_LEGENDARY
                : safeCategoryCap(def.legendaryPct, CAP_LEGENDARY));
        editMin = "1";
        editMax = "1";
        editRarity = "common";
        if (r == null) {
            kind = EditKind.ITEM;
        } else {
            String k = CaseCatalog.rewardKind(r);
            if (CaseCatalog.KIND_COSMETIC.equals(k)) kind = EditKind.COSMETIC;
            else if (CaseCatalog.KIND_PRIVILEGE.equals(k)) kind = EditKind.PRIVILEGE;
            else kind = EditKind.ITEM;
            if (kind == EditKind.ITEM) editItem = CaseCatalog.stack(r, 1).copy();
            else if (kind == EditKind.COSMETIC) editCosmetic = CaseCatalog.stack(r, 1).copyWithCount(1);
            else {
                editPrivilege = CaseCatalog.normalizePrivilegeKey(r.privilege);
                editDays = String.valueOf(r.days);
            }
            editPercent = percentInput(r, def);
            editMin = String.valueOf(Math.max(1, r.min));
            editMax = String.valueOf(Math.max(r.min, r.max));
            editRarity = effectiveRarity(r, def);
        }
        formPending = false;
    }

    private void syncFields() {
        if (nameField != null) {
            CaseDefinition def = currentCase();
            if (def != null) def.name = text(nameField);
        }
        if (percentField != null) editPercent = text(percentField);
        if (mysticalPctField != null) editMysticalPct = text(mysticalPctField);
        if (legendaryPctField != null) editLegendaryPct = text(legendaryPctField);
        if (minField != null) editMin = text(minField);
        if (maxField != null) editMax = text(maxField);
        if (daysField != null) editDays = text(daysField);
    }

    private void commitFormSilent() {
        syncFields();
        if (!formPending) return;
        if (applyForm(false)) formPending = false;
        else formPending = false;
    }

    private boolean applyForm(boolean showErrors) {
        syncFields();
        CaseDefinition def = currentCase();
        if (def == null) return fail(showErrors, "Нет выбранного кейса");
        CaseDefinition.Reward current = selectedRewardObj();
        if (current == null) return fail(showErrors, "Выбери награду слева");
        double mystPct = parsePercent(editMysticalPct);
        if (mystPct <= 0D || mystPct > 95D) {
            return fail(showErrors, "Лимит мифической категории: больше 0 и не больше 95%");
        }
        double legPct = parsePercent(editLegendaryPct);
        if (legPct <= 0D || legPct > 95D) {
            return fail(showErrors, "Лимит легендарной категории: больше 0 и не больше 95%");
        }
        if (mystPct + legPct >= 99.9D) {
            return fail(showErrors, "Сумма лимитов мифической и легендарной категорий должна быть меньше 100%");
        }
        def.mysticalPct = mystPct;
        def.legendaryPct = legPct;
        double pct = parsePercent(editPercent);
        if (pct <= 0D || pct > 100D) return fail(showErrors, "Шанс: число больше 0 и не больше 100");
        String rarity = editRarity == null ? "" : editRarity.trim().toLowerCase(Locale.ROOT);
        boolean rarityOk = false;
        for (String allowed : CaseCatalog.RARITIES) if (allowed.equals(rarity)) rarityOk = true;
        if (!rarityOk) return fail(showErrors, "Выбери редкость лута");
        boolean capped = rarityCap(def, rarity) > 0D;
        int weight = Math.max(1, current.weight);
        if (!capped) {
            int totalWeight = 0;
            for (CaseDefinition.Reward r : rewards()) if (r != null && r.weight > 0) totalWeight += r.weight;
            int oldWeight = Math.max(0, current.weight);
            int othersWeight = Math.max(0, totalWeight - oldWeight);
            if (othersWeight <= 0) {
                if (Math.abs(pct - 100D) > 0.0005D) {
                    return fail(showErrors, "В пуле одна награда — её шанс всегда 100%");
                }
                weight = Math.max(1, oldWeight);
            } else if (pct >= 100D) {
                return fail(showErrors, "Шанс должен быть меньше 100% — остальные награды тоже имеют вес");
            } else {
                double oldPct = 100.0 * oldWeight / totalWeight;
                if (Math.abs(pct - oldPct) < 0.00005D) {
                    weight = Math.max(1, oldWeight);
                } else {
                    long rounded = Math.round(othersWeight * pct / (100D - pct));
                    if (rounded < 1L) rounded = 1L;
                    if (rounded > 1_000_000L) {
                        return fail(showErrors, "Шанс слишком большой для текущих весов остальных наград");
                    }
                    weight = (int) rounded;
                }
            }
        }
        CaseDefinition.Reward next = current.copy();
        next.weight = weight;
        next.rarity = rarity;
        if (kind == EditKind.ITEM) {
            if (editItem == null || editItem.isEmpty()) return fail(showErrors, "Выбери предмет");
            int min = parseInt(editMin, -1);
            int max = parseInt(editMax, -1);
            if (min < 1 || max < min || max > 64) {
                return fail(showErrors, "Количество: 1..64 (min ≤ max)");
            }
            var id = ForgeRegistries.ITEMS.getKey(editItem.getItem());
            if (id == null) return fail(showErrors, "Неизвестный предмет");
            next.kind = CaseCatalog.KIND_ITEM;
            next.item = id.toString();
            next.nbt = editItem.getTag() == null ? "" : editItem.getTag().toString();
            next.min = min;
            next.max = max;
            next.privilege = "";
            next.days = 30;
        } else if (kind == EditKind.COSMETIC) {
            if (editCosmetic == null || editCosmetic.isEmpty()) return fail(showErrors, "Выбери косметику");
            var id = ForgeRegistries.ITEMS.getKey(editCosmetic.getItem());
            if (id == null || !"coint_cosmetics".equals(id.getNamespace())) {
                return fail(showErrors, "Выбери косметику из coint_cosmetics");
            }
            next.kind = CaseCatalog.KIND_COSMETIC;
            next.item = id.toString();
            next.nbt = "";
            next.min = 1;
            next.max = 1;
            next.privilege = "";
            next.days = 30;
        } else {
            String key = CaseCatalog.normalizePrivilegeKey(editPrivilege);
            if (key.isEmpty()) return fail(showErrors, "Выбери привилегию");
            int days = parseInt(editDays, -1);
            if (days < 0 || days > 3650) return fail(showErrors, "Срок привилегии: 0..3650 дней");
            next.kind = CaseCatalog.KIND_PRIVILEGE;
            next.privilege = key;
            next.days = days;
            next.item = CaseCatalog.PRIVILEGE_CARD_ID;
            next.nbt = CaseCatalog.privilegeDisplayNbt(key, days);
            next.min = 1;
            next.max = 1;
        }
        List<CaseDefinition.Reward> list = new ArrayList<>(rewards());
        list.set(selectedReward, next);
        List<CaseDefinition.Reward> oldPool = def.pool;
        def.pool = list;
        if (!normalizeCappedGroup(def, selectedReward, pct, showErrors)) {
            def.pool = oldPool;
            return false;
        }
        editPercent = percentInput(next, def);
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

    private void markFormEdited() {
        formPending = true;
        dirty = true;
        updateStatusUi();
    }

    private void markDirty() {
        dirty = true;
        updateStatusUi();
    }

    private void updateStatusUi() {
        if (statusView != null) {
            statusView.setText(status == null ? "" : status);
            statusView.setTextColor(statusColor);
        }
        if (saveLabel != null) saveLabel.setText(dirty ? "СОХРАНИТЬ *" : "СОХРАНИТЬ");
    }

    private void addReward() {
        UiSounds.click();
        syncFields();
        commitFormSilent();
        CaseDefinition def = currentCase();
        if (def == null) return;
        if (def.pool == null) def.pool = new ArrayList<>();
        CaseDefinition.Reward r = new CaseDefinition.Reward();
        r.kind = CaseCatalog.KIND_ITEM;
        r.item = "";
        r.weight = 1;
        r.min = 1;
        r.max = 1;
        r.rarity = "common";
        def.pool.add(r);
        selectedReward = def.pool.size() - 1;
        rewardPage = selectedReward / REWARDS_PER_PAGE;
        loadRewardForm();
        dirty = true;
        status = "Добавлена новая награда";
        statusColor = CYAN;
        rebuild();
    }

    private void duplicateReward() {
        UiSounds.click();
        syncFields();
        commitFormSilent();
        CaseDefinition.Reward cur = selectedRewardObj();
        if (cur == null) return;
        CaseDefinition def = currentCase();
        if (def == null) return;
        CaseDefinition.Reward copy = cur.copy();
        def.pool.add(selectedReward + 1, copy);
        selectedReward = selectedReward + 1;
        rewardPage = selectedReward / REWARDS_PER_PAGE;
        if (!normalizeCappedGroup(def, selectedReward, -1D, false)) {
            def.pool.remove(selectedReward);
            selectedReward = Math.max(0, selectedReward - 1);
            rewardPage = Math.max(0, Math.min(pages() - 1, rewardPage));
            loadRewardForm();
            status = "Недостаточно веса остальных наград для лимита категории";
            statusColor = RED;
            rebuild();
            return;
        }
        loadRewardForm();
        dirty = true;
        status = "Награда продублирована";
        statusColor = CYAN;
        rebuild();
    }

    private void deleteReward() {
        UiSounds.click();
        CaseDefinition.Reward cur = selectedRewardObj();
        if (cur == null) return;
        CaseDefinition def = currentCase();
        if (def == null) return;
        def.pool.remove(selectedReward);
        if (def.pool.isEmpty()) selectedReward = -1;
        else selectedReward = Math.min(selectedReward, def.pool.size() - 1);
        rewardPage = Math.max(0, Math.min(pages() - 1, rewardPage));
        loadRewardForm();
        dirty = true;
        status = "Награда удалена";
        statusColor = ORANGE;
        rebuild();
    }

    private void flipPage(int delta) {
        syncFields();
        commitFormSilent();
        int target = Math.max(0, Math.min(pages() - 1, rewardPage + delta));
        if (target == rewardPage) return;
        UiSounds.click();
        rewardPage = target;
        int newSel = rewardPage * REWARDS_PER_PAGE;
        if (newSel >= rewards().size()) newSel = rewards().size() - 1;
        selectedReward = Math.max(-1, newSel);
        loadRewardForm();
        rebuild();
    }

    private void save() {
        if (saving) return;
        syncFields();
        if (formPending) {
            if (!applyForm(true)) {
                status = status == null || status.isBlank() ? "Проверьте награду" : status;
                statusColor = RED;
                closeAfterSave = false;
                rebuild();
                return;
            }
        }
        if (cases.isEmpty()) {
            status = "Нет кейсов для сохранения";
            statusColor = RED;
            rebuild();
            return;
        }
        saving = true;
        status = "Сохранение...";
        statusColor = MUTED;
        updateStatusUi();
        CaseEditorNetwork.save(draftJson());
    }

    private String draftJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 2);
        root.add("cases", GSON.toJsonTree(cases));
        return GSON.toJson(root);
    }

    private void buildFooter(AbsoluteLayout panel) {
        statusView = MuiUi.text(ctx, status == null ? "" : status, fs(13.5F), statusColor, MuiUi.alumniBold());
        statusView.setSingleLine(true);
        panel.addView(statusView, at(1100F, 34F, 24F, 806F));
        button(panel, "ЗАКРЫТЬ", 150F, 38F, PANEL_W - 174F, 802F, false, this::requestClose);
    }

    /* --------------------------------------------------------------- pickers */

    private void openCreateCaseDialog() {
        syncFields();
        commitFormSilent();
        AbsoluteLayout p = openOverlay(640F, 380F);
        label(p, "СОЗДАТЬ НОВЫЙ КЕЙС", 21F, GOLD, MuiUi.alumniBold(), 24F, 14F, 560F, 30F);
        button(p, "X", 40F, 32F, 576F, 12F, false, this::removeActiveOverlay);
        label(p, "ID (латиница, цифры, _)", 12F, MUTED, MuiUi.alumniBold(), 24F, 70F, 300F, 16F);
        EditText idField = field(p, "new_case", "", 592F, 36F, 24F, 90F);
        label(p, "ОТОБРАЖАЕМОЕ НАЗВАНИЕ", 12F, MUTED, MuiUi.alumniBold(), 24F, 140F, 300F, 16F);
        EditText titleField = field(p, "Новый кейс", "", 592F, 36F, 24F, 160F);
        TextView error = MuiUi.text(ctx, "", fs(12.5F), RED, MuiUi.alumni());
        p.addView(error, at(592F, 22F, 24F, 214F));
        label(p, "После создания добавь награды и выбери редкость кейса. ID нельзя изменить.",
                11.5F, MUTED, MuiUi.alumni(), 24F, 244F, 592F, 36F);
        button(p, "СОЗДАТЬ", 200F, 42F, 220F, 310F, true, () -> {
            String id = text(idField).trim().toLowerCase(Locale.ROOT);
            String name = text(titleField).trim();
            if (!id.matches("[a-z0-9_]{1,32}")) {
                error.setText("ID: латиница, цифры и _ (до 32 символов)");
                UiSounds.notice();
                return;
            }
            if (findDraftCase(id) != null) {
                error.setText("Кейс с id «" + id + "» уже существует");
                UiSounds.notice();
                return;
            }
            if (name.isEmpty()) {
                error.setText("Введи отображаемое название");
                UiSounds.notice();
                return;
            }
            if (name.length() > 64) {
                error.setText("Название длиннее 64 символов");
                UiSounds.notice();
                return;
            }
            CaseDefinition created = new CaseDefinition();
            created.id = id;
            created.name = name;
            created.grade = "common";
            created.icon = "";
            created.image = "";
            created.hidden = false;
            created.order = -1;
            created.rolls = 1;
            created.guarantee = true;
            created.pool = new ArrayList<>();
            cases.add(created);
            selectedCaseId = id;
            selectedReward = -1;
            rewardPage = 0;
            loadRewardForm();
            dirty = true;
            removeActiveOverlay();
            status = "Кейс «" + name + "» создан — добавь награды и сохрани";
            statusColor = CYAN;
            rebuild();
        });
        button(p, "ОТМЕНА", 140F, 42F, 452F, 310F, false, this::removeActiveOverlay);
    }

    private void openCasePicker() {
        syncFields();
        commitFormSilent();
        final int[] pg = {0};
        final List<CaseDefinition>[] shown = new List[]{new ArrayList<>()};
        AbsoluteLayout p = openOverlay(640F, 680F);
        label(p, "ВЫБОР КАРТОЧКИ КЕЙСА", 21F, GOLD, MuiUi.alumniBold(), 24F, 14F, 560F, 30F);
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
        p.addView(list, at(592F, 452F, 24F, 100F));
        label(p, "Drop-down из карточек кейсов (CaseCatalog). Клик выбирает кейс для редактирования.",
                11.5F, MUTED, MuiUi.alumni(), 24F, 562F, 592F, 20F);
        button(p, "‹", 36F, 34F, 250F, 598F, false, () -> {
            if (pg[0] > 0) { pg[0]--; rebuildCaseList(list, shown[0], pg); }
        });
        TextView pageLbl = MuiUi.text(ctx, "", fs(14F), WHITE, MuiUi.alumniBold());
        pageLbl.setGravity(Gravity.CENTER);
        p.addView(pageLbl, at(80F, 34F, 296F, 598F));
        button(p, "›", 36F, 34F, 388F, 598F, false, () -> {
            int max = Math.max(0, (shown[0].size() + 7) / 8 - 1);
            if (pg[0] < max) { pg[0]++; rebuildCaseList(list, shown[0], pg); }
        });
        Runnable refresh = () -> {
            caseQuery = search.getText() == null ? "" : search.getText().toString();
            String q = caseQuery.trim().toLowerCase(Locale.ROOT);
            List<CaseDefinition> filtered = new ArrayList<>();
            for (CaseDefinition def : cases) {
                if (def == null) continue;
                if (q.isEmpty()
                        || (def.name != null && def.name.toLowerCase(Locale.ROOT).contains(q))
                        || (def.id != null && def.id.toLowerCase(Locale.ROOT).contains(q))
                        || (def.grade != null && def.grade.toLowerCase(Locale.ROOT).contains(q))) {
                    filtered.add(def);
                }
            }
            shown[0] = filtered;
            int max = Math.max(0, (filtered.size() + 7) / 8 - 1);
            pg[0] = Math.max(0, Math.min(max, pg[0]));
            rebuildCaseList(list, filtered, pg);
            pageLbl.setText((pg[0] + 1) + " / " + (max + 1));
        };
        search.addTextChangedListener(new SimpleWatcher(() -> { pg[0] = 0; refresh.run(); }));
        refresh.run();
    }

    private void rebuildCaseList(AbsoluteLayout list, List<CaseDefinition> items, int[] pg) {
        list.removeAllViews();
        int start = pg[0] * 8;
        for (int i = 0; i < 8 && start + i < items.size(); i++) {
            CaseDefinition def = items.get(start + i);
            boolean selected = def.id.equalsIgnoreCase(selectedCaseId);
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
            row.addView(icon, at(44F, 44F, 8F, 6F));
            TextView name = MuiUi.text(ctx, def.name == null ? def.id : def.name, fs(15F), WHITE, MuiUi.alumniBold());
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(name, at(480F, 20F, 60F, 6F));
            TextView meta = MuiUi.text(ctx, def.id + " · " + CaseCatalog.gradeLabel(def.grade)
                    + " · наград: " + (def.pool == null ? 0 : def.pool.size()), fs(11.5F), MUTED, MuiUi.alumni());
            meta.setSingleLine(true);
            row.addView(meta, at(480F, 18F, 60F, 28F));
            row.setOnClickListener(v -> {
                UiSounds.click();
                removeActiveOverlay();
                syncFields();
                commitFormSilent();
                selectedCaseId = def.id;
                selectedReward = (def.pool == null || def.pool.isEmpty()) ? -1 : 0;
                rewardPage = 0;
                loadRewardForm();
                rebuild();
            });
            list.addView(row, at(592F, 54F, 0F, i * 55F));
        }
        if (items.isEmpty()) {
            TextView empty = MuiUi.text(ctx, "Ничего не найдено", fs(15F), MUTED, MuiUi.alumni());
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, at(592F, 100F, 0F, 120F));
        }
    }

    private void toggleGuarantee() {
        syncFields();
        commitFormSilent();
        CaseDefinition def = currentCase();
        if (def == null) return;
        def.guarantee = !def.guarantee;
        dirty = true;
        status = def.guarantee
                ? "Гарант включён: каждое 10-е открытие гарантирует мифическую награду"
                : "Гарант выключен: шансы считаются по весам без принудительной выдачи";
        statusColor = CYAN;
        rebuild();
    }

    private void openCaseGradePicker() {
        syncFields();
        commitFormSilent();
        CaseDefinition def = currentCase();
        if (def == null) return;
        AbsoluteLayout p = openOverlay(460F, 430F);
        label(p, "РЕДКОСТЬ КАРТОЧКИ КЕЙСА", 19F, GOLD, MuiUi.alumniBold(), 22F, 14F, 400F, 28F);
        button(p, "X", 40F, 32F, 400F, 12F, false, this::removeActiveOverlay);
        String[] grades = CaseCatalog.RARITIES;
        for (int i = 0; i < grades.length; i++) {
            String grade = grades[i];
            boolean active = grade.equalsIgnoreCase(def.grade);
            AbsoluteLayout row = new AbsoluteLayout(ctx);
            GradientDrawable bg = MuiUi.solid(active ? 0x332168FF : 0x22000000, d(7));
            if (active) bg.setStroke(Math.max(1, d(1)), CYAN);
            row.setBackground(bg);
            TextView txt = MuiUi.text(ctx, CaseCatalog.gradeLabel(grade), fs(15F),
                    CaseCatalog.gradeColor(grade), MuiUi.alumniBold());
            txt.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(txt, at(390F, 34F, 12F, 0F));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                UiSounds.click();
                def.grade = grade;
                removeActiveOverlay();
                dirty = true;
                status = "Редкость кейса: " + CaseCatalog.gradeLabel(grade);
                statusColor = CYAN;
                rebuild();
            });
            p.addView(row, at(416F, 36F, 22F, 56F + i * 44F));
        }
    }

    private void openRewardRarityPicker() {
        syncFields();
        AbsoluteLayout p = openOverlay(460F, 430F);
        label(p, "РЕДКОСТЬ ЛУТА", 19F, GOLD, MuiUi.alumniBold(), 22F, 14F, 400F, 28F);
        button(p, "X", 40F, 32F, 400F, 12F, false, this::removeActiveOverlay);
        for (int i = 0; i < CaseCatalog.RARITIES.length; i++) {
            String rarity = CaseCatalog.RARITIES[i];
            boolean active = rarity.equalsIgnoreCase(editRarity);
            AbsoluteLayout row = new AbsoluteLayout(ctx);
            GradientDrawable bg = MuiUi.solid(active ? 0x332168FF : 0x22000000, d(7));
            if (active) bg.setStroke(Math.max(1, d(1)), CYAN);
            row.setBackground(bg);
            TextView txt = MuiUi.text(ctx, CaseCatalog.rewardLabel(rarity), fs(15F),
                    CaseCatalog.rewardColor(rarity), MuiUi.alumniBold());
            txt.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(txt, at(390F, 34F, 12F, 0F));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                UiSounds.click();
                syncFields();
                editRarity = rarity;
                formPending = true;
                applyForm(true);
                removeActiveOverlay();
                rebuild();
            });
            p.addView(row, at(416F, 36F, 22F, 56F + i * 44F));
        }
    }

    private void pickHeldItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (held.isEmpty()) held = mc.player.getOffhandItem();
        if (held.isEmpty()) {
            status = "Возьмите предмет в руку";
            statusColor = RED;
            updateStatusUi();
            return;
        }
        syncFields();
        commitFormSilent();
        kind = EditKind.ITEM;
        editItem = held.copyWithCount(1);
        formPending = true;
        if (applyForm(true)) {
            status = "Предмет из руки выбран (NBT сохранён)";
            statusColor = CYAN;
        }
        rebuild();
    }

    private void openItemPicker() {
        syncFields();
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
                11.5F, MUTED, MuiUi.alumni(), 24F, 654F, 960F, 20F);
        button(p, "‹", 36F, 34F, 510F, 684F, false, () -> {
            if (pg[0] > 0) { pg[0]--; itemPage = pg[0]; if (refreshRef[0] != null) refreshRef[0].run(); }
        });
        TextView pageLbl = MuiUi.text(ctx, "", fs(14F), WHITE, MuiUi.alumniBold());
        pageLbl.setGravity(Gravity.CENTER);
        p.addView(pageLbl, at(90F, 34F, 558F, 684F));
        button(p, "›", 36F, 34F, 650F, 684F, false, () -> {
            int perPage = tab[0] == 0 ? 40 : 45;
            int max = Math.max(0, (shown[0].size() + perPage - 1) / perPage - 1);
            if (pg[0] < max) { pg[0]++; itemPage = pg[0]; if (refreshRef[0] != null) refreshRef[0].run(); }
        });
        label(p, "NBT предмета из инвентаря сохраняется", 11F, MUTED, MuiUi.alumni(), 760F, 684F, 400F, 34F);

        Runnable paintTabs = () -> {
            tabSearchText.setTextColor(tab[0] == 0 ? CYAN : MUTED);
            tabInvText.setTextColor(tab[0] == 1 ? CYAN : MUTED);
        };
        Runnable refresh = () -> {
            String q = search.getText() == null ? "" : search.getText().toString();
            itemQuery = q;
            if (tab[0] == 0) shown[0] = filterItems(q);
            else shown[0] = inventoryStacks();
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
        search.addTextChangedListener(new SimpleWatcher(() -> { pg[0] = 0; refreshRef[0].run(); }));
        tabSearch.setOnClickListener(v -> {
            if (tab[0] == 0) return;
            tab[0] = 0; pg[0] = 0; search.setVisibility(View.VISIBLE); refreshRef[0].run();
        });
        tabInv.setOnClickListener(v -> {
            if (tab[0] == 1) return;
            tab[0] = 1; pg[0] = 0; search.setVisibility(View.GONE); refreshRef[0].run();
        });
        refresh.run();
    }

    private void refreshItemOverlay(AbsoluteLayout grid, List<ItemStack> stacks, int[] pg,
                                    int tab, TextView countLabel, View tabSearch, View tabInv) {
        grid.removeAllViews();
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
                int col = i % cols, row = i / cols;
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
                int col = i % cols, row = i / cols;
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
            TextView name = MuiUi.text(ctx, clean(stack.getHoverName().getString()), fs(11F), WHITE, MuiUi.alumni());
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(name, at(w - 12F, 34F, 6F, 52F));
        } else {
            cell.addView(icon, at(iconSize, iconSize, (w - iconSize) / 2F, 6F));
            if (stack.getCount() > 1) {
                TextView cnt = MuiUi.text(ctx, String.valueOf(stack.getCount()), fs(11F), WHITE, MuiUi.alumniBold());
                cnt.setGravity(Gravity.END | Gravity.BOTTOM);
                cell.addView(cnt, at(w - 8F, 16F, 4F, h - 20F));
            }
        }
        return cell;
    }

    private void pickStackIntoForm(ItemStack stack, boolean fromInventory) {
        syncFields();
        commitFormSilent();
        kind = EditKind.ITEM;
        editItem = stack.copyWithCount(1);
        int count = fromInventory ? Math.max(1, Math.min(64, stack.getCount())) : 1;
        editMin = String.valueOf(count);
        editMax = String.valueOf(count);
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

    private void openCosmeticPicker() {
        syncFields();
        commitFormSilent();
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
        TextView pageLbl = MuiUi.text(ctx, "", fs(14F), WHITE, MuiUi.alumniBold());
        pageLbl.setGravity(Gravity.CENTER);
        p.addView(pageLbl, at(90F, 34F, 494F, 682F));
        button(p, "‹", 36F, 34F, 430F, 682F, false, () -> {
            if (pg[0] > 0) { pg[0]--; cosmeticPage = pg[0]; }
            rebuildCosmeticGrid(grid, shown[0], pg, pageLbl);
        });
        button(p, "›", 36F, 34F, 650F, 682F, false, () -> {
            int max = Math.max(0, (shown[0].size() + 11) / 12 - 1);
            if (pg[0] < max) { pg[0]++; cosmeticPage = pg[0]; }
            rebuildCosmeticGrid(grid, shown[0], pg, pageLbl);
        });
        Runnable refresh = () -> {
            cosmeticQuery = search.getText() == null ? "" : search.getText().toString();
            shown[0] = filterCosmetics(all, cosmeticQuery);
            int max = Math.max(0, (shown[0].size() + 11) / 12 - 1);
            pg[0] = Math.max(0, Math.min(max, pg[0]));
            cosmeticPage = pg[0];
            rebuildCosmeticGrid(grid, shown[0], pg, pageLbl);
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

    private void rebuildCosmeticGrid(AbsoluteLayout grid, List<Item> items, int[] pg, TextView pageLbl) {
        grid.removeAllViews();
        int start = pg[0] * 12;
        float cw = 246F, ch = 176F, gap = 8F;
        for (int i = 0; i < 12 && start + i < items.size(); i++) {
            ItemStack stack = new ItemStack(items.get(start + i));
            int col = i % 4, row = i / 4;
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
                syncFields();
                kind = EditKind.COSMETIC;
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
        int max = Math.max(0, (items.size() + 11) / 12 - 1);
        pageLbl.setText((pg[0] + 1) + " / " + (max + 1));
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
        if (overlay != null && overlay.getParent() instanceof ViewGroup parent) parent.removeView(overlay);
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

    private void attachRewardTooltip(View view, CaseDefinition.Reward reward) {
        if (view == null || reward == null) return;
        String kind = CaseCatalog.rewardKind(reward);
        if (CaseCatalog.KIND_PRIVILEGE.equals(kind)) {
            final CaseDefinition.Reward r = reward.copy();
            attachTextTooltip(view, () -> List.of(
                    Component.literal("Привилегия «" + CaseCatalog.privilegeLabel(r.privilege) + "»")
                            .withStyle(ChatFormatting.GOLD),
                    Component.literal(privilegeDescription(r.privilege)).withStyle(ChatFormatting.WHITE),
                    Component.literal("Группа LuckPerms: group." + r.privilege).withStyle(ChatFormatting.GRAY),
                    Component.literal("Срок: " + whenLabel(r.days)).withStyle(ChatFormatting.GRAY),
                    Component.literal("Редкость: " + CaseCatalog.rewardLabel(r.rarity)).withStyle(ChatFormatting.DARK_GRAY)));
            return;
        }
        ItemStack stack = CaseCatalog.stack(reward, 1);
        if (!stack.isEmpty()) attachItemTooltip(view, stack);
    }

    private List<Component> caseTooltipLines(CaseDefinition def) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(def == null ? "Кейс" : def.name).withStyle(ChatFormatting.GOLD));
        if (def != null) {
            lines.add(Component.literal("id: " + def.id + " · редкость: " + CaseCatalog.gradeLabel(def.grade))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Наград в пуле: " + (def.pool == null ? 0 : def.pool.size()))
                    .withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.literal("Гарант: " + (def.guarantee ? "включён" : "выключен"))
                    .withStyle(def.guarantee ? ChatFormatting.GREEN : ChatFormatting.GRAY));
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
        try (InputStream in = CaseEditorFragment.class.getResourceAsStream(path)) {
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

    private String cosmeticArtPath(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || !"coint_cosmetics".equals(id.getNamespace())) return null;
        return "/assets/coint_cosmetics/textures/gui/cards/" + id.getPath() + ".png";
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
            if (primary) v.setBackground(in ? MuiUi.gradient(0xFF1F6BFF, 0xFF0B52BC, d(8)) : bg);
            else v.setBackground(in ? MuiUi.solid(0x332F6BD8, d(8)) : bg);
            return false;
        });
        button.setOnClickListener(v -> {
            UiSounds.click();
            click.run();
        });
        parent.addView(button, at(w, h, x, y));
        return button;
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
