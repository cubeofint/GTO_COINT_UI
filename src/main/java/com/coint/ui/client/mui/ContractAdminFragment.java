package com.coint.ui.client.mui;

import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.npc.ContractDef;
import com.coint.ui.npc.ContractStore;
import com.coint.ui.network.NpcNetwork;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.Editable;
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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Admin editor for the whole contract pool. Edits are stored in
 * {@code config/coint_ui/contracts.json} and re-dealt to every online player on save.
 */
public final class ContractAdminFragment extends Fragment {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final float PANEL_W = 1400F;
    private static final float PANEL_H = 760F;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int ORANGE = 0xFFFF8A3D;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;
    private static final int CYAN = 0xFF62D7FF;

    private static ContractAdminFragment CURRENT;

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private List<ContractDef> contracts = new ArrayList<>();
    private String npc = "Engineer";
    private int selected = -1;
    private int page;
    private String status = "";

    private AbsoluteLayout editor;
    private EditText titleField, descField, eraField, xpField, gField;
    private final List<EditText> reqAmounts = new ArrayList<>();
    private final List<EditText> rewardFields = new ArrayList<>();

    public ContractAdminFragment(String json) {
        applyJson(json);
    }

    public static void open(String json) {
        MuiDashboard.openContractAdmin(json);
    }

    public static void result(List<String> errors, String json) {
        ContractAdminFragment current = CURRENT;
        if (current == null) return;
        if (errors == null || errors.isEmpty()) {
            current.applyJson(json);
            current.status = "Сохранено";
            current.rebuild();
        } else {
            current.status = errors.get(0);
            current.rebuild();
        }
    }

    private void applyJson(String json) {
        try {
            ContractStore.Payload payload = GSON.fromJson(json, ContractStore.Payload.class);
            contracts = payload == null || payload.contracts == null
                    ? new ArrayList<>() : payload.contracts;
        } catch (Throwable ignored) {
            contracts = new ArrayList<>();
        }
        if (selected >= contracts.size()) selected = contracts.isEmpty() ? -1 : 0;
    }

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

        root.setBackground(MuiUi.solid(0x8C03070C, 0F));
        root.setOnClickListener(v -> close());

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        panel.setClickable(true);
        panel.setBackground(MuiUi.card(d(16), d(1)));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        params.gravity = Gravity.CENTER;
        root.addView(panel, params);

        label(panel, "КОНТРАКТЫ — АДМИН", 24F, GOLD, MuiUi.alumniBold(), 24F, 14F, 700F, 30F);
        TextView close = MuiUi.text(ctx, "X", fs(20F), MUTED, MuiUi.alumniBold());
        close.setGravity(Gravity.CENTER);
        close.setClickable(true);
        close.setOnClickListener(v -> close());
        panel.addView(close, at(40F, 40F, PANEL_W - 58F, 10F));

        buildLeft(panel);

        editor = new AbsoluteLayout(ctx);
        editor.setBackground(MuiUi.solid(0x3304101F, d(12)));
        panel.addView(editor, at(930F, 620F, 430F, 62F));
        rebuildEditor();
        buildFooter(panel);

        if (!status.isBlank()) {
            label(panel, status, 14F, status.equals("Сохранено") ? GREEN : RED,
                    MuiUi.alumniBold(), 430F, 684F, 930F, 16F);
        }
    }

    private void buildLeft(AbsoluteLayout panel) {
        String[] npcs = {"Engineer", "Chemist", "Geologist", "Witch"};
        String[] titles = {"ИНЖЕНЕР", "ХИМИК", "ГЕОЛОГ", "ВЕДЬМА"};
        for (int i = 0; i < npcs.length; i++) {
            final String id = npcs[i];
            AbsChip chip = chip(titles[i], 24F + i * 94F, 54F, 88F, 26F, npc.equals(id));
            chip.view.setOnClickListener(v -> {
                commit();
                npc = id;
                page = 0;
                selected = -1;
                rebuild();
            });
            panel.addView(chip.view, chip.params);
        }

        AbsoluteLayout list = new AbsoluteLayout(ctx);
        list.setBackground(MuiUi.solid(0x3304101F, d(10)));
        panel.addView(list, at(380F, 588F, 24F, 92F));

        List<ContractDef> filtered = filtered();
        int perPage = 8;
        int pages = Math.max(1, (filtered.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));
        int start = page * perPage;

        for (int i = 0; i < perPage && start + i < filtered.size(); i++) {
            ContractDef def = filtered.get(start + i);
            int index = contracts.indexOf(def);
            AbsoluteLayout row = new AbsoluteLayout(ctx);
            row.setBackground(MuiUi.solid(index == selected ? 0x332168FF : 0x22000000, d(7)));
            row.setClickable(true);
            TextView name = MuiUi.text(ctx, (def.enabled ? "" : "✖ ") + displayName(def), fs(15F),
                    def.enabled ? WHITE : MUTED, MuiUi.alumniBold());
            name.setSingleLine(true);
            MuiUi.fitToWidth(name, d(280F));
            row.addView(name, at(280F, 20F, 8F, 2F));
            TextView meta = MuiUi.text(ctx, def.minEra + " · " + def.requirements.size()
                    + " усл. · " + def.xp + " XP", fs(12F), MUTED, MuiUi.alumni());
            row.addView(meta, at(340F, 16F, 8F, 22F));
            boolean system = def.isSystem();
            TextView tag = MuiUi.text(ctx, system ? "SYSTEM" : "CUSTOM", fs(10F),
                    system ? CYAN : ORANGE, MuiUi.alumniBold());
            tag.setGravity(Gravity.CENTER);
            tag.setBackground(MuiUi.solid(system ? 0x2262D7FF : 0x22FF8A3D, d(5)));
            row.addView(tag, at(62F, 16F, 286F, 2F));
            row.setOnClickListener(v -> {
                commit();
                selected = index;
                rebuild();
            });
            list.addView(row, at(356F, 42F, 12F, 8F + i * 46F));
        }

        if (filtered.isEmpty()) {
            label(list, "Пусто", 16F, MUTED, MuiUi.alumni(), 12F, 12F, 300F, 24F);
        }
    }

    private void buildFooter(AbsoluteLayout panel) {
        AbsoluteLayout footer = new AbsoluteLayout(ctx);
        footer.setBackground(MuiUi.solid(0x3304101F, d(10)));
        panel.addView(footer, at(PANEL_W - 48F, 48F, 24F, PANEL_H - 58F));

        List<ContractDef> filtered = filtered();
        int perPage = 8;
        int pages = Math.max(1, (filtered.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));

        button(footer, "‹", 12F, 10F, 44F, 28F, false, () -> {
            if (page > 0) {
                page--;
                rebuild();
            }
        });
        TextView pageLabel = MuiUi.text(ctx, (page + 1) + " / " + pages, fs(15F),
                MUTED, MuiUi.alumniBold());
        pageLabel.setGravity(Gravity.CENTER);
        footer.addView(pageLabel, at(96F, 28F, 62F, 10F));
        button(footer, "›", 164F, 10F, 44F, 28F, false, () -> {
            if ((page + 1) * perPage < filtered.size()) {
                page++;
                rebuild();
            }
        });
        button(footer, "+ НОВЫЙ", 220F, 10F, 160F, 28F, true, () -> {
            commit();
            ContractDef def = new ContractDef();
            def.id = "custom_" + System.currentTimeMillis();
            def.npc = npc;
            def.kind = "custom";
            def.origin = "CUSTOM";
            def.title = "Новый контракт";
            def.description = "";
            def.minEra = "LV";
            def.xp = 100;
            def.gluons = 50;
            contracts.add(def);
            selected = contracts.indexOf(def);
            rebuild();
        });

        float footerW = PANEL_W - 48F;
        button(footer, "СОХРАНИТЬ", footerW - 320F, 10F, 150F, 28F, true, () -> {
            commit();
            NpcNetwork.saveAdmin(GSON.toJson(payload()));
        });
        button(footer, "УДАЛИТЬ", footerW - 160F, 10F, 140F, 28F, false, () -> {
            if (selected >= 0 && selected < contracts.size()) {
                contracts.remove(selected);
                selected = contracts.isEmpty() ? -1 : Math.min(selected, contracts.size() - 1);
                NpcNetwork.saveAdmin(GSON.toJson(payload()));
                rebuild();
            }
        });
    }

    private void rebuildEditor() {
        if (editor == null) return;
        editor.removeAllViews();
        ContractDef def = selectedDef();
        if (def == null) {
            label(editor, "Выбери контракт слева или создай новый.", 18F, MUTED,
                    MuiUi.alumni(), 20F, 20F, 800F, 30F);
            return;
        }
        reqAmounts.clear();
        rewardFields.clear();

        String title = def.title == null || def.title.isBlank() ? defaultTitle(def) : def.title;
        String desc = def.description == null || def.description.isBlank()
                ? defaultDesc(def) : def.description;

        float y = 14F;
        smallLabel(editor, "НАЗВАНИЕ", 18F, y, 200F);
        y += 16F;
        titleField = field(editor, "Название контракта", title, 620F, 18F, y);
        originBadge(editor, def, 690F, y + 4F);
        y += 48F;

        smallLabel(editor, "ОПИСАНИЕ", 18F, y, 200F);
        y += 16F;
        descField = field(editor, "Что нужно сделать", desc, 620F, 18F, y);
        y += 48F;

        smallLabel(editor, "ЭПОХА", 18F, y, 100F);
        smallLabel(editor, "XP", 170F, y, 100F);
        smallLabel(editor, "ГЛЮОНЫ", 322F, y, 140F);
        y += 16F;
        eraField = field(editor, "LV", def.minEra, 140F, 18F, y);
        xpField = field(editor, "", String.valueOf(def.xp), 140F, 170F, y);
        gField = field(editor, "", String.valueOf(def.gluons), 140F, 322F, y);
        button(editor, def.enabled ? "ВКЛЮЧЁН" : "ВЫКЛЮЧЕН", 760F, y, 150F, 30F,
                def.enabled, () -> {
                    commit();
                    def.enabled = !def.enabled;
                    rebuildEditor();
                });
        y += 48F;

        label(editor, "УСЛОВИЯ", 16F, ORANGE, MuiUi.alumniBold(), 18F, y, 300F, 20F);
        y += 22F;
        int rows = Math.min(6, def.requirements.size());
        for (int i = 0; i < rows; i++) {
            buildRequirement(def, def.requirements.get(i), i, y);
            y += 32F;
        }
        if (def.requirements.size() < 6) {
            button(editor, "+ ПРЕДМЕТ", 18F, y, 140F, 26F, false,
                    () -> pickItem(stack -> {
                        commit();
                        ContractDef.Requirement req = new ContractDef.Requirement();
                        req.stack = ContractStore.snbt(stack.copy());
                        req.amount = Math.max(1, stack.getCount());
                        def.requirements.add(req);
                        rebuildEditor();
                    }));
            button(editor, "+ ЖИДКОСТЬ", 168F, y, 140F, 26F, false,
                    () -> pickFluid(fluid -> {
                        commit();
                        ContractDef.Requirement req = new ContractDef.Requirement();
                        req.fluid = fluid;
                        req.amount = 1000;
                        def.requirements.add(req);
                        rebuildEditor();
                    }));
            y += 34F;
        }

        y += 4F;
        label(editor, "НАГРАДЫ-ПРЕДМЕТЫ", 16F, ORANGE, MuiUi.alumniBold(), 18F, y, 400F, 20F);
        y += 22F;
        int rewardRows = Math.min(4, def.rewardItems.size());
        for (int i = 0; i < rewardRows; i++) {
            buildReward(def, def.rewardItems.get(i), i, y);
            y += 28F;
        }
        if (def.rewardItems.size() < 4) {
            button(editor, "+ ПРЕДМЕТ", 18F, y, 140F, 26F, false,
                    () -> pickItem(stack -> {
                        commit();
                        def.rewardItems.add(ContractStore.snbt(stack.copy()));
                        rebuildEditor();
                    }));
            y += 32F;
        }
    }

    private void buildRequirement(ContractDef def, ContractDef.Requirement req, int index, float y) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        row.setBackground(MuiUi.solid(0x22000000, d(6)));
        ItemStack stack = ContractStore.parseStack(req.stack);
        String name;
        if (req.fluid != null && !req.fluid.isBlank()) {
            var fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(req.fluid));
            name = fluid == null ? req.fluid
                    : clean(new FluidStack(fluid, 1).getDisplayName().getString());
        } else {
            name = stack.isEmpty() ? "—" : clean(stack.getHoverName().getString());
        }
        if (!stack.isEmpty()) {
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemIcons.apply(icon, stack);
            row.addView(icon, at(20F, 20F, 6F, 4F));
        }
        TextView label = MuiUi.text(ctx, name, fs(15F), WHITE, MuiUi.alumniBold());
        label.setSingleLine(true);
        MuiUi.fitToWidth(label, d(360F));
        row.addView(label, at(370F, 24F, 32F, 2F));

        EditText amount = new EditText(ctx);
        amount.setText(String.valueOf(req.amount));
        amount.setTextColor(WHITE);
        MuiUi.textSizePx(amount, 15F * s);
        amount.setSingleLine(true);
        amount.setBackground(MuiUi.solid(0x3304101F, d(5)));
        row.addView(amount, at(90F, 26F, 412F, 0F));
        reqAmounts.add(amount);

        TextView remove = MuiUi.text(ctx, "X", fs(16F), RED, MuiUi.alumniBold());
        remove.setGravity(Gravity.CENTER);
        remove.setClickable(true);
        remove.setOnClickListener(v -> {
            commit();
            def.requirements.remove(req);
            rebuildEditor();
        });
        row.addView(remove, at(30F, 26F, 510F, 0F));
        editor.addView(row, at(890F, 26F, 18F, y));
        // keep row index for save read; amounts are read in contract order
        row.setTag(index);
    }

    private void buildReward(ContractDef def, String snbt, int index, float y) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        row.setBackground(MuiUi.solid(0x22000000, d(6)));
        ItemStack stack = ContractStore.parseStack(snbt);
        if (!stack.isEmpty()) {
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemIcons.apply(icon, stack);
            row.addView(icon, at(20F, 20F, 6F, 4F));
        }
        TextView label = MuiUi.text(ctx, stack.isEmpty() ? snbt : clean(stack.getHoverName().getString()),
                fs(15F), WHITE, MuiUi.alumniBold());
        label.setSingleLine(true);
        MuiUi.fitToWidth(label, d(360F));
        row.addView(label, at(370F, 24F, 32F, 2F));

        EditText amount = new EditText(ctx);
        amount.setText(String.valueOf(Math.max(1, stack.getCount())));
        amount.setTextColor(WHITE);
        MuiUi.textSizePx(amount, 15F * s);
        amount.setSingleLine(true);
        amount.setBackground(MuiUi.solid(0x3304101F, d(5)));
        row.addView(amount, at(90F, 26F, 412F, 0F));
        rewardFields.add(amount);

        TextView remove = MuiUi.text(ctx, "X", fs(16F), RED, MuiUi.alumniBold());
        remove.setGravity(Gravity.CENTER);
        remove.setClickable(true);
        remove.setOnClickListener(v -> {
            commit();
            def.rewardItems.remove(snbt);
            rebuildEditor();
        });
        row.addView(remove, at(30F, 26F, 510F, 0F));
        editor.addView(row, at(890F, 26F, 18F, y));
        row.setTag(index);
    }

    /* ------------------------------------------------------------ pickers */

    private interface ItemPick { void accept(ItemStack stack); }
    private interface FluidPick { void accept(String fluid); }

    private void pickItem(ItemPick callback) {
        AbsoluteLayout overlay = new AbsoluteLayout(ctx);
        overlay.setBackground(MuiUi.solid(0xE603070C, d(12)));
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.setClickable(true);

        label(overlay, "ВЫБЕРИ ПРЕДМЕТ ИЗ ИНВЕНТАРЯ", 20F, GOLD,
                MuiUi.alumniBold(), 40F, 30F, 700F, 28F);
        button(overlay, "ОТМЕНА", 40F, 70F, 120F, 28F, false, () -> root.removeView(overlay));

        Inventory inv = Minecraft.getInstance().player == null
                ? null : Minecraft.getInstance().player.getInventory();
        List<ItemStack> stacks = new ArrayList<>();
        if (inv != null) {
            for (int i = 0; i < 36; i++) stacks.add(inv.getItem(i));
            for (ItemStack off : inv.offhand) stacks.add(off);
        }
        int col = 0;
        int row = 0;
        for (ItemStack stack : stacks) {
            int x = 40 + col * 52;
            int y = 110 + row * 52;
            AbsoluteLayout cell = new AbsoluteLayout(ctx);
            cell.setBackground(MuiUi.solid(0x3304101F, d(6)));
            if (!stack.isEmpty()) {
                ImageView icon = new ImageView(ctx);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                ItemIcons.apply(icon, stack);
                cell.addView(icon, at(34F, 34F, 5F, 5F));
                cell.setOnClickListener(v -> {
                    callback.accept(stack.copy());
                    root.removeView(overlay);
                });
            }
            overlay.addView(cell, at(44F, 44F, x, y));
            col++;
            if (col >= 9) {
                col = 0;
                row++;
            }
        }
    }

    private void pickFluid(FluidPick callback) {
        AbsoluteLayout overlay = new AbsoluteLayout(ctx);
        overlay.setBackground(MuiUi.solid(0xE603070C, d(12)));
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        label(overlay, "ВЫБЕРИ ЖИДКОСТЬ", 20F, GOLD, MuiUi.alumniBold(), 40F, 30F, 500F, 28F);
        button(overlay, "ОТМЕНА", 40F, 70F, 120F, 28F, false, () -> root.removeView(overlay));

        EditText search = new EditText(ctx);
        search.setHint("поиск по id…");
        search.setTextColor(WHITE);
        search.setHintTextColor(MUTED);
        MuiUi.textSizePx(search, 15F * s);
        search.setSingleLine(true);
        search.setBackground(MuiUi.solid(0x3304101F, d(6)));
        overlay.addView(search, at(300F, 30F, 180F, 70F));

        AbsoluteLayout list = new AbsoluteLayout(ctx);
        overlay.addView(list, at(700F, 520F, 180F, 110F));

        Runnable refresh = () -> {
            list.removeAllViews();
            String query = search.getText() == null ? "" : search.getText().toString()
                    .trim().toLowerCase(Locale.ROOT);
            int shown = 0;
            for (ResourceLocation id : ForgeRegistries.FLUIDS.getKeys()) {
                if (!query.isEmpty() && !id.toString().contains(query)) continue;
                if (shown >= 12) break;
                var fluid = ForgeRegistries.FLUIDS.getValue(id);
                if (fluid == null) continue;
                String name = clean(new FluidStack(fluid, 1).getDisplayName().getString());
                TextView row = MuiUi.text(ctx, name + "  (" + id + ")", fs(15F), WHITE,
                        MuiUi.alumni());
                row.setSingleLine(true);
                row.setClickable(true);
                row.setBackground(MuiUi.solid(0x22000000, d(5)));
                row.setOnClickListener(v -> {
                    callback.accept(id.toString());
                    root.removeView(overlay);
                });
                list.addView(row, at(680F, 30F, 0F, shown * 34F));
                shown++;
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        refresh.run();
    }

    /* -------------------------------------------------------------- data */

    private List<ContractDef> filtered() {
        List<ContractDef> out = new ArrayList<>();
        for (ContractDef def : contracts) {
            if (def != null && npc.equalsIgnoreCase(def.npc)) out.add(def);
        }
        return out;
    }

    private ContractDef selectedDef() {
        return selected >= 0 && selected < contracts.size() ? contracts.get(selected) : null;
    }

    private String displayName(ContractDef def) {
        if (def.title != null && !def.title.isBlank()) return def.title;
        return defaultTitle(def);
    }

    private void commit() {
        ContractDef def = selectedDef();
        if (def == null) return;
        def.title = text(titleField, def.title);
        def.description = text(descField, def.description);
        def.minEra = text(eraField, def.minEra).toUpperCase(Locale.ROOT);
        def.xp = number(xpField, def.xp);
        def.gluons = number(gField, def.gluons);
        if (def.origin == null || def.origin.isBlank()) {
            def.origin = def.isSystem() ? "SYSTEM" : "CUSTOM";
        }
        for (int i = 0; i < reqAmounts.size() && i < def.requirements.size(); i++) {
            def.requirements.get(i).amount = Math.max(1, number(reqAmounts.get(i), 1));
        }
        for (int i = 0; i < rewardFields.size() && i < def.rewardItems.size(); i++) {
            int count = Math.min(127, Math.max(1, number(rewardFields.get(i), 1)));
            ItemStack stack = ContractStore.parseStack(def.rewardItems.get(i));
            if (!stack.isEmpty()) {
                stack.setCount(count);
                def.rewardItems.set(i, ContractStore.snbt(stack));
            }
        }
    }

    private ContractStore.Payload payload() {
        ContractStore.Payload payload = new ContractStore.Payload();
        payload.contracts = contracts;
        return payload;
    }

    private static String text(EditText field, String fallback) {        if (field == null || field.getText() == null) return fallback;
        String value = field.getText().toString().trim();
        return value.isEmpty() ? fallback : value;
    }

    private static int number(EditText field, int fallback) {
        try {
            return Integer.parseInt(field.getText().toString().trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("(?i)\u00a7[0-9a-fk-orx]", "");
    }

    private void originBadge(AbsoluteLayout parent, ContractDef def, float x, float y) {
        boolean system = def.isSystem();
        TextView badge = MuiUi.text(ctx, system ? "SYSTEM" : "CUSTOM", fs(12F),
                system ? CYAN : ORANGE, MuiUi.alumniBold());
        badge.setGravity(Gravity.CENTER);
        GradientDrawable bg = MuiUi.solid(system ? 0x2262D7FF : 0x22FF8A3D, d(6));
        bg.setStroke(Math.max(1, d(1)), system ? 0x5562D7FF : 0x55FF8A3D);
        badge.setBackground(bg);
        parent.addView(badge, at(100F, 24F, x, y));
    }

    /* ------------------------------------------------------------ widgets */

    private EditText field(AbsoluteLayout parent, String hint, String value,
                           float w, float x, float y) {
        EditText field = new EditText(ctx);
        field.setHint(hint);
        field.setText(value == null ? "" : value);
        field.setHintTextColor(MUTED);
        field.setTextColor(WHITE);
        MuiUi.textSizePx(field, 16F * s);
        field.setSingleLine(true);
        field.setBackground(MuiUi.solid(0x3304101F, d(6)));
        parent.addView(field, at(w, 32F, x, y));
        return field;
    }

    private void smallLabel(AbsoluteLayout parent, String text, float x, float y, float w) {
        label(parent, text, 12F, MUTED, MuiUi.alumniBold(), x, y, w, 16F);
    }

    private static String defaultTitle(ContractDef def) {
        String kind = def.kind == null || def.kind.isBlank() ? "custom" : def.kind;
        String key = "coint_ui.npc.quest." + kind + ".title";
        String value = L10n.tr(key, def.minEra == null ? "LV" : def.minEra);
        return value.equals(key) ? "Контракт" : value;
    }

    private static String defaultDesc(ContractDef def) {
        String kind = def.kind == null || def.kind.isBlank() ? "custom" : def.kind;
        String key = "coint_ui.npc.quest." + kind + ".desc";
        String value = L10n.tr(key, def.minEra == null ? "LV" : def.minEra);
        return value.equals(key) ? "" : value;
    }

    private void button(AbsoluteLayout parent, String text, float x, float y,
                        float w, float h, boolean primary, Runnable click) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        button.setBackground(primary
                ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(8))
                : MuiUi.solid(0x3304101F, d(8)));
        TextView label = MuiUi.text(ctx, text, fs(14F), primary ? WHITE : MUTED,
                MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        MuiUi.fitToWidth(label, d(w - 12F));
        button.addView(label, at(w, h, 0F, 0F));
        button.setClickable(true);
        button.setOnClickListener(v -> {
            UiSounds.click();
            click.run();
        });
        parent.addView(button, at(w, h, x, y));
    }

    private void label(AbsoluteLayout parent, String text, float size, int color,
                       icyllis.modernui.text.Typeface face, float x, float y, float w, float h) {
        TextView view = MuiUi.text(ctx, text, fs(size), color, face);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(view, d(w));
        parent.addView(view, at(w, h, x, y));
    }

    private record AbsChip(View view, AbsoluteLayout.LayoutParams params) {}

    private AbsChip chip(String text, float x, float y, float w, float h, boolean active) {
        AbsoluteLayout chip = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(active ? 0x332168FF : 0x22000000, d(8));
        if (active) bg.setStroke(Math.max(1, d(1)), 0xFF62D7FF);
        chip.setBackground(bg);
        TextView label = MuiUi.text(ctx, text, fs(14F), active ? WHITE : MUTED, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        chip.addView(label, at(w, h, 0F, 0F));
        chip.setClickable(true);
        return new AbsChip(chip, at(w, h, x, y));
    }

    private void close() {
        UiSounds.click();
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.screen instanceof icyllis.modernui.mc.MuiScreen mui) {
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) { }
        mc.setScreen(null);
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
