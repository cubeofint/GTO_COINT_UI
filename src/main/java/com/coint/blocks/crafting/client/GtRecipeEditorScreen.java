package com.coint.blocks.crafting.client;

import com.coint.recipes.CointMultiblockRecipes;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Universal GT recipe editor.
 *
 * <p>Type picker covers every registered GT recipe type plus the three workbench
 * tiers (those switch to the 9x9 / 11x11 / 13x13 grid editor). Item grids are
 * 4x4, fluids 3x3 in / 3x3 out, with per-output chance cycling.</p>
 */
public final class GtRecipeEditorScreen extends Screen {
    private static final int CELL = 18;
    private static final int PANEL_W = 620;
    private static final int PANEL_H = 520;

    private static final int BG = 0xFF0B1424;
    private static final int CARD = 0xFF0E1B2E;
    private static final int EDGE = 0xFF2F6BD8;
    private static final int ACCENT = 0xFF62D7FF;
    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int DANGER = 0xFFFF6B6B;
    private static final int OK = 0xFF6BFF9E;

    private static final int[] CHANCES = {10000, 7500, 5000, 2500, 1000, 500, 100};

    private static final String[] BENCH_LABELS = {"Bench 9x9", "Bench 11x11", "Bench 13x13"};
    private static final int[] BENCH_TIERS = {9, 11, 13};

    private final ItemStack[] inItems = new ItemStack[16];
    private final int[] inCounts = new int[16];
    private final String[] inTags = new String[16];
    private final ItemStack[] outItems = new ItemStack[16];
    private final int[] outCounts = new int[16];
    private final int[] outChance = new int[16];

    private final String[] fluidInId = new String[9];
    private final int[] fluidInAmount = new int[9];
    private final String[] fluidOutId = new String[9];
    private final int[] fluidOutAmount = new int[9];

    private String type = "gtceu:assembler";
    private ItemStack brush = ItemStack.EMPTY;
    private JsonObject carried = new JsonObject();

    private int left;
    private int top;
    private List<String> allTypes = List.of();
    private List<String> shownTypes = List.of();
    private int typePage;
    private int listPage;
    private List<ResourceLocation> ids = List.of();

    private EditBox idField;
    private EditBox eutField;
    private EditBox durationField;
    private EditBox tagField;
    private EditBox typeFilter;
    private EditBox fluidField;

    private String status = "";
    private int statusColor = MUTED;

    public GtRecipeEditorScreen() {
        super(Component.literal("COINT GT Recipe Editor"));
        java.util.Arrays.fill(inItems, ItemStack.EMPTY);
        java.util.Arrays.fill(outItems, ItemStack.EMPTY);
        java.util.Arrays.fill(inCounts, 1);
        java.util.Arrays.fill(outCounts, 1);
        java.util.Arrays.fill(outChance, 10000);
        java.util.Arrays.fill(fluidInId, "");
        java.util.Arrays.fill(fluidOutId, "");
        java.util.Arrays.fill(fluidInAmount, 1000);
        java.util.Arrays.fill(fluidOutAmount, 1000);
    }

    // ------------------------------------------------------------------ layout

    private int[] typeCard() { return new int[]{left + 10, top + 74, 250, 214}; }
    private int[] inCard() { return new int[]{left + 268, top + 74, 82, 118}; }
    private int[] outCard() { return new int[]{left + 358, top + 74, 152, 118}; }
    private int[] fluidCard() { return new int[]{left + 518, top + 74, 92, 214}; }
    private int[] listCard() { return new int[]{left + 10, top + 296, 250, 172}; }
    private int paletteX() { return left + 268; }
    private int paletteY() { return top + 336; }
    private int buttonsY() { return top + 478; }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
        this.ids = new ArrayList<>(CointMultiblockRecipes.entries().keySet());

        List<String> types = new ArrayList<>();
        for (ResourceLocation id : GTRegistries.RECIPE_TYPES.keys()) {
            types.add(id.toString());
        }
        types.sort(String::compareTo);
        this.allTypes = types;
        this.shownTypes = filterTypes(typeFilter == null ? "" : typeFilter.getValue());

        idField = new EditBox(font, left + 32, top + 26, 300, 16, Component.literal("recipe id"));
        idField.setMaxLength(128);
        idField.setValue("coint_recipes:new_recipe");
        addRenderableWidget(idField);

        eutField = new EditBox(font, left + 372, top + 26, 80, 16, Component.literal("EU/t"));
        eutField.setMaxLength(12);
        eutField.setValue("0");
        addRenderableWidget(eutField);

        durationField = new EditBox(font, left + 486, top + 26, 60, 16, Component.literal("ticks"));
        durationField.setMaxLength(8);
        durationField.setValue("200");
        addRenderableWidget(durationField);

        typeFilter = new EditBox(font, left + 78, top + 52, 168, 16, Component.literal("filter"));
        typeFilter.setMaxLength(64);
        typeFilter.setValue("");
        typeFilter.setResponder(value -> {
            shownTypes = filterTypes(value);
            typePage = 0;
        });
        addRenderableWidget(typeFilter);

        tagField = new EditBox(font, left + 300, top + 176, 42, 16, Component.literal("tag"));
        tagField.setMaxLength(96);
        tagField.setValue("gtceu:circuits/max");
        addRenderableWidget(tagField);

        fluidField = new EditBox(font, left + 10, top + 268, 250, 16, Component.literal("fluid"));
        fluidField.setMaxLength(96);
        fluidField.setValue("gtocore:spacetime");
        addRenderableWidget(fluidField);
    }

    private List<String> filterTypes(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase();
        List<String> result = new ArrayList<>();
        for (String type : allTypes) {
            if (needle.isEmpty() || type.toLowerCase().contains(needle)) result.add(type);
        }
        return result;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // custom panel only
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, BG);
        graphics.fillGradient(left + 1, top + 1, left + PANEL_W - 1, top + 18, 0xFF10203A, 0xFF060A12);
        graphics.renderOutline(left, top, PANEL_W, PANEL_H, EDGE);
        graphics.drawString(font, "COINT · GT Recipe Editor", left + 8, top + 6, TEXT, false);

        graphics.drawString(font, "ID", left + 10, top + 30, MUTED, false);
        graphics.drawString(font, "EU/t", left + 340, top + 30, MUTED, false);
        graphics.drawString(font, "Ticks", left + 456, top + 30, MUTED, false);
        graphics.drawString(font, "Type", left + 10, top + 56, MUTED, false);
        graphics.drawString(font, "\u00a7b" + type, left + 300, top + 56, ACCENT, false);

        drawTypeCard(graphics, mouseX, mouseY);
        drawItems(graphics, mouseX, mouseY);
        drawFluids(graphics, mouseX, mouseY);
        drawRecipes(graphics, mouseX, mouseY);
        drawPalette(graphics, mouseX, mouseY);

        int y = buttonsY();
        drawButton(graphics, "Save", left + 10, y, 70, 18, mouseX, mouseY, OK);
        drawButton(graphics, "Clear", left + 86, y, 70, 18, mouseX, mouseY, MUTED);
        drawButton(graphics, "Reload", left + 162, y, 70, 18, mouseX, mouseY, TEXT);
        drawButton(graphics, "Bench editor", left + 238, y, 100, 18, mouseX, mouseY, ACCENT);

        String hint = status.isEmpty()
                ? "LMB paint · RMB clear · wheel count/amount · RMB empty brush on output = chance"
                : status;
        graphics.drawString(font, hint, left + 10, top + PANEL_H - 14,
                status.isEmpty() ? MUTED : statusColor, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void card(GuiGraphics graphics, int[] box, String title) {
        graphics.fill(box[0], box[1], box[0] + box[2], box[1] + box[3], CARD);
        graphics.renderOutline(box[0], box[1], box[2], box[3], 0xFF1B3560);
        graphics.drawString(font, title, box[0] + 6, box[1] + 5, ACCENT, false);
    }

    private void drawTypeCard(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] box = typeCard();
        card(graphics, box, "Recipe type (all GT categories)");
        for (int b = 0; b < BENCH_LABELS.length; b++) {
            int bx = box[0] + 6 + b * 80;
            int by = box[1] + 22;
            boolean hovered = inside(mouseX, mouseY, bx, by, 78, 13);
            graphics.fill(bx, by, bx + 78, by + 13, hovered ? 0xFF16305A : 0xFF0A1526);
            graphics.drawString(font, BENCH_LABELS[b], bx + 4, by + 3, GOLD, false);
        }
        int perPage = 9;
        for (int i = 0; i < perPage; i++) {
            int index = typePage * perPage + i;
            if (index >= shownTypes.size()) break;
            String id = shownTypes.get(index);
            int y = box[1] + 35 + i * 13;
            boolean selected = id.equals(type);
            boolean hovered = inside(mouseX, mouseY, box[0] + 4, y, box[2] - 8, 12);
            if (hovered) graphics.fill(box[0] + 4, y, box[0] + box[2] - 4, y + 12, 0xFF16305A);
            String path = id;
            if (font.width(path) > box[2] - 14) path = font.plainSubstrByWidth(path, box[2] - 22) + "…";
            graphics.drawString(font, path, box[0] + 7, y + 2, selected ? ACCENT : TEXT, false);
        }
        int pages = Math.max(1, (shownTypes.size() + perPage - 1) / perPage);
        int bottom = box[1] + box[3] - 16;
        drawButton(graphics, "<", box[0] + 6, bottom, 16, 14, mouseX, mouseY, MUTED);
        drawButton(graphics, ">", box[0] + 26, bottom, 16, 14, mouseX, mouseY, MUTED);
        graphics.drawString(font, (typePage + 1) + "/" + pages, box[0] + 48, bottom + 3, MUTED, false);
    }

    private void drawItems(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] in = inCard();
        card(graphics, in, "Inputs 4x4");
        for (int i = 0; i < 16; i++) {
            int sx = in[0] + 3 + (i % 4) * CELL;
            int sy = in[1] + 20 + (i / 4) * CELL;
            drawCell(graphics, mouseX, mouseY, sx, sy, inItems[i], inTags[i], inCounts[i], -1);
        }

        int[] out = outCard();
        card(graphics, out, "Outputs 4x4");
        for (int i = 0; i < 16; i++) {
            int sx = out[0] + 3 + (i % 4) * CELL;
            int sy = out[1] + 20 + (i / 4) * CELL;
            drawCell(graphics, mouseX, mouseY, sx, sy, outItems[i], null, outCounts[i], outChance[i]);
        }
        graphics.drawString(font, "Tag", out[0] + 3, out[1] + 92, MUTED, false);
        drawButton(graphics, "Add", out[0] + 112, out[1] + 90, 34, 14, mouseX, mouseY, TEXT);
    }

    private void drawCell(GuiGraphics graphics, int mouseX, int mouseY, int sx, int sy,
                          ItemStack stack, String tag, int count, int chance) {
        boolean hovered = inside(mouseX, mouseY, sx, sy, 16, 16);
        graphics.fill(sx, sy, sx + 16, sy + 16, hovered ? 0xFF16305A : 0xFF0A1526);
        graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
        if (tag != null) {
            graphics.drawString(font, "T", sx + 5, sy + 4, ACCENT, false);
            if (hovered) graphics.renderTooltip(font, Component.literal("#" + tag), mouseX, mouseY);
            return;
        }
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, sx, sy);
            if (count > 1) {
                String text = String.valueOf(count);
                graphics.drawString(font, text, sx + 14 - font.width(text), sy + 9, 0xFFFFFFFF, true);
            }
            if (chance >= 0 && chance < 10000) {
                graphics.drawString(font, chance / 100 + "%", sx - 1, sy - 6, GOLD, false);
            }
        }
    }

    private void drawFluids(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] box = fluidCard();
        card(graphics, box, "Fluids");
        graphics.drawString(font, "In", box[0] + 4, box[1] + 20, MUTED, false);
        for (int i = 0; i < 9; i++) {
            int sx = box[0] + 4 + (i % 3) * CELL;
            int sy = box[1] + 32 + (i / 3) * CELL;
            drawFluidCell(graphics, mouseX, mouseY, sx, sy, fluidInId[i], fluidInAmount[i]);
        }
        graphics.drawString(font, "Out", box[0] + 4, box[1] + 106, MUTED, false);
        for (int i = 0; i < 9; i++) {
            int sx = box[0] + 4 + (i % 3) * CELL;
            int sy = box[1] + 118 + (i / 3) * CELL;
            drawFluidCell(graphics, mouseX, mouseY, sx, sy, fluidOutId[i], fluidOutAmount[i]);
        }
    }

    private void drawFluidCell(GuiGraphics graphics, int mouseX, int mouseY, int sx, int sy,
                               String fluid, int amount) {
        boolean hovered = inside(mouseX, mouseY, sx, sy, 16, 16);
        graphics.fill(sx, sy, sx + 16, sy + 16, hovered ? 0xFF16305A : 0xFF0A1526);
        graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
        if (fluid == null || fluid.isEmpty()) return;
        graphics.renderItem(new ItemStack(Items.BUCKET), sx, sy);
        if (hovered) {
            graphics.renderTooltip(font,
                    Component.literal(fluid + " · " + amount + " mB"), mouseX, mouseY);
        }
    }

    private void drawRecipes(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] box = listCard();
        card(graphics, box, "Loaded recipes (jar + config)");
        int rows = 9;
        for (int i = 0; i < rows; i++) {
            int index = listPage * rows + i;
            if (index >= ids.size()) break;
            ResourceLocation id = ids.get(index);
            int y = box[1] + 20 + i * 14;
            boolean hovered = inside(mouseX, mouseY, box[0] + 4, y, box[2] - 8, 13);
            if (hovered) graphics.fill(box[0] + 4, y, box[0] + box[2] - 4, y + 13, 0xFF16305A);
            String path = id.getPath();
            if (font.width(path) > box[2] - 14) path = font.plainSubstrByWidth(path, box[2] - 20) + "…";
            graphics.drawString(font, path, box[0] + 7, y + 3,
                    idField != null && idField.getValue().equals(id.toString()) ? ACCENT : TEXT, false);
        }
        int pages = Math.max(1, (ids.size() + rows - 1) / rows);
        int bottom = box[1] + box[3] - 16;
        drawButton(graphics, "<", box[0] + 6, bottom, 16, 14, mouseX, mouseY, MUTED);
        drawButton(graphics, ">", box[0] + 26, bottom, 16, 14, mouseX, mouseY, MUTED);
        graphics.drawString(font, (listPage + 1) + "/" + pages, box[0] + 48, bottom + 3, MUTED, false);
    }

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        int px = paletteX();
        int py = paletteY();
        graphics.drawString(font, "Inventory palette", px, py - 10, MUTED, false);
        var player = Minecraft.getInstance().player;
        for (int i = 0; i < 36; i++) {
            int sx = px + (i % 9) * CELL;
            int sy = py + (i / 9) * CELL;
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF0A1526);
            graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
            ItemStack stack = player == null ? ItemStack.EMPTY : player.getInventory().getItem(i);
            if (!stack.isEmpty()) graphics.renderItem(stack, sx, sy);
        }
        int bx = px + 9 * CELL + 16;
        graphics.drawString(font, "Brush", bx, py, MUTED, false);
        graphics.fill(bx, py + 12, bx + 22, py + 34, 0xFF0A1526);
        graphics.renderOutline(bx, py + 12, 22, 22, ACCENT);
        if (!brush.isEmpty()) graphics.renderItem(brush, bx + 3, py + 15);
    }

    private void drawButton(GuiGraphics graphics, String label, int x, int y, int w, int h,
                            int mouseX, int mouseY, int color) {
        boolean hovered = inside(mouseX, mouseY, x, y, w, h);
        graphics.fill(x, y, x + w, y + h, hovered ? 0xFF16305A : 0xFF0A1526);
        graphics.renderOutline(x, y, w, h, hovered ? ACCENT : 0xFF1B3560);
        graphics.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, color, false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------- interaction

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int[] box = typeCard();
        int perPage = 9;
        for (int b = 0; b < BENCH_LABELS.length; b++) {
            if (inside(mouseX, mouseY, box[0] + 6 + b * 80, box[1] + 22, 78, 13)) {
                Minecraft.getInstance().setScreen(new RecipeEditorScreen(BENCH_TIERS[b]));
                return true;
            }
        }
        for (int i = 0; i < perPage; i++) {
            int index = typePage * perPage + i;
            if (index >= shownTypes.size()) break;
            int y = box[1] + 35 + i * 13;
            if (inside(mouseX, mouseY, box[0] + 4, y, box[2] - 8, 12)) {
                type = shownTypes.get(index);
                return true;
            }
        }
        int typeBottom = box[1] + box[3] - 16;
        if (inside(mouseX, mouseY, box[0] + 6, typeBottom, 16, 14)) {
            typePage = Math.max(0, typePage - 1);
            return true;
        }
        if (inside(mouseX, mouseY, box[0] + 26, typeBottom, 16, 14)) {
            int pages = Math.max(1, (shownTypes.size() + perPage - 1) / perPage);
            typePage = Math.min(pages - 1, typePage + 1);
            return true;
        }

        int[] in = inCard();
        for (int i = 0; i < 16; i++) {
            int sx = in[0] + 3 + (i % 4) * CELL;
            int sy = in[1] + 20 + (i / 4) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            if (button == 1) {
                inItems[i] = ItemStack.EMPTY;
                inTags[i] = null;
            } else if (!brush.isEmpty()) {
                inItems[i] = brush.copyWithCount(1);
                inTags[i] = null;
                inCounts[i] = 1;
            } else if (!inItems[i].isEmpty()) {
                brush = inItems[i].copyWithCount(1);
            }
            return true;
        }

        int[] out = outCard();
        for (int i = 0; i < 16; i++) {
            int sx = out[0] + 3 + (i % 4) * CELL;
            int sy = out[1] + 20 + (i / 4) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            if (button == 1) {
                if (brush.isEmpty() && !outItems[i].isEmpty()) {
                    outChance[i] = nextChance(outChance[i]);
                } else {
                    outItems[i] = ItemStack.EMPTY;
                }
            } else if (!brush.isEmpty()) {
                outItems[i] = brush.copyWithCount(1);
                outCounts[i] = 1;
                outChance[i] = 10000;
            } else if (!outItems[i].isEmpty()) {
                brush = outItems[i].copyWithCount(1);
            }
            return true;
        }
        if (inside(mouseX, mouseY, out[0] + 112, out[1] + 90, 34, 14)) {
            addTag();
            return true;
        }

        int[] fl = fluidCard();
        for (int i = 0; i < 9; i++) {
            int sx = fl[0] + 4 + (i % 3) * CELL;
            int sy = fl[1] + 32 + (i / 3) * CELL;
            if (inside(mouseX, mouseY, sx, sy, 16, 16)) {
                if (button == 1) fluidInId[i] = "";
                else fluidInId[i] = fluidField.getValue().trim();
                return true;
            }
        }
        for (int i = 0; i < 9; i++) {
            int sx = fl[0] + 4 + (i % 3) * CELL;
            int sy = fl[1] + 118 + (i / 3) * CELL;
            if (inside(mouseX, mouseY, sx, sy, 16, 16)) {
                if (button == 1) fluidOutId[i] = "";
                else fluidOutId[i] = fluidField.getValue().trim();
                return true;
            }
        }

        var player = Minecraft.getInstance().player;
        for (int i = 0; i < 36 && player != null; i++) {
            int sx = paletteX() + (i % 9) * CELL;
            int sy = paletteY() + (i / 9) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) brush = stack.copyWithCount(1);
            return true;
        }

        int y = buttonsY();
        if (inside(mouseX, mouseY, left + 10, y, 70, 18)) {
            save();
            return true;
        }
        if (inside(mouseX, mouseY, left + 86, y, 70, 18)) {
            clearAll();
            return true;
        }
        if (inside(mouseX, mouseY, left + 162, y, 70, 18)) {
            reloadAll();
            return true;
        }
        if (inside(mouseX, mouseY, left + 238, y, 100, 18)) {
            Minecraft.getInstance().setScreen(new RecipeEditorScreen());
            return true;
        }

        int[] list = listCard();
        int listRows = 9;
        for (int i = 0; i < listRows; i++) {
            int index = listPage * listRows + i;
            if (index >= ids.size()) break;
            if (inside(mouseX, mouseY, list[0] + 4, list[1] + 20 + i * 14, list[2] - 8, 13)) {
                loadRecipe(ids.get(index));
                return true;
            }
        }
        int listBottom = list[1] + list[3] - 16;
        if (inside(mouseX, mouseY, list[0] + 6, listBottom, 16, 14)) {
            listPage = Math.max(0, listPage - 1);
            return true;
        }
        if (inside(mouseX, mouseY, list[0] + 26, listBottom, 16, 14)) {
            int pages = Math.max(1, (ids.size() + listRows - 1) / listRows);
            listPage = Math.min(pages - 1, listPage + 1);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int[] in = inCard();
        for (int i = 0; i < 16; i++) {
            int sx = in[0] + 3 + (i % 4) * CELL;
            int sy = in[1] + 20 + (i / 4) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            inCounts[i] = clamp(inCounts[i] + (delta > 0 ? (hasShiftDown() ? 64 : 1) : -1));
            return true;
        }
        int[] out = outCard();
        for (int i = 0; i < 16; i++) {
            int sx = out[0] + 3 + (i % 4) * CELL;
            int sy = out[1] + 20 + (i / 4) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            outCounts[i] = clamp(outCounts[i] + (delta > 0 ? 1 : -1));
            return true;
        }
        int[] fl = fluidCard();
        for (int i = 0; i < 9; i++) {
            int sx = fl[0] + 4 + (i % 3) * CELL;
            int sy = fl[1] + 32 + (i / 3) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            fluidInAmount[i] = Math.max(1, fluidInAmount[i] + (delta > 0 ? 100 : -100));
            return true;
        }
        for (int i = 0; i < 9; i++) {
            int sx = fl[0] + 4 + (i % 3) * CELL;
            int sy = fl[1] + 118 + (i / 3) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            fluidOutAmount[i] = Math.max(1, fluidOutAmount[i] + (delta > 0 ? 100 : -100));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private static int nextChance(int current) {
        for (int i = 0; i < CHANCES.length; i++) {
            if (CHANCES[i] == current) return CHANCES[(i + 1) % CHANCES.length];
        }
        return CHANCES[0];
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(64, value));
    }

    private void addTag() {
        String tag = tagField.getValue().trim();
        if (tag.isEmpty()) {
            setStatus("Tag id is empty", DANGER);
            return;
        }
        for (int i = 0; i < 16; i++) {
            if (inTags[i] == null && inItems[i].isEmpty()) {
                inTags[i] = tag;
                inCounts[i] = 1;
                setStatus("Tag added to slot " + (i + 1), OK);
                return;
            }
        }
        setStatus("No free input slot", DANGER);
    }

    private void clearAll() {
        java.util.Arrays.fill(inItems, ItemStack.EMPTY);
        java.util.Arrays.fill(inTags, null);
        java.util.Arrays.fill(outItems, ItemStack.EMPTY);
        java.util.Arrays.fill(inCounts, 1);
        java.util.Arrays.fill(outCounts, 1);
        java.util.Arrays.fill(outChance, 10000);
        java.util.Arrays.fill(fluidInId, "");
        java.util.Arrays.fill(fluidOutId, "");
        carried = new JsonObject();
        setStatus("Cleared", MUTED);
    }

    private void reloadAll() {
        CointMultiblockRecipes.reload();
        ids = new ArrayList<>(CointMultiblockRecipes.entries().keySet());
        listPage = 0;
        com.coint.ui.emi.EmiClientHooks.reloadAll();
        setStatus("Reloaded " + ids.size() + " recipes", OK);
    }

    private void loadRecipe(ResourceLocation id) {
        JsonObject json = CointMultiblockRecipes.entries().get(id);
        if (json == null) {
            setStatus("Recipe not found", DANGER);
            return;
        }
        clearAll();
        carried = json.deepCopy();
        carried.remove("id");

        type = json.has("type") ? json.get("type").getAsString() : type;
        idField.setValue(id.toString());
        eutField.setValue(String.valueOf(json.has("eut") ? json.get("eut").getAsLong() : 0L));
        durationField.setValue(String.valueOf(json.has("duration") ? json.get("duration").getAsInt() : 0));
        shownTypes = filterTypes(typeFilter.getValue());
        typePage = 0;

        int slot = 0;
        for (JsonObject input : objects(json, "item_inputs")) {
            if (slot >= 16) break;
            int count = input.has("count") ? input.get("count").getAsInt() : 1;
            if (input.has("tag")) {
                inTags[slot] = input.get("tag").getAsString();
            } else if (input.has("item")) {
                inItems[slot] = stackOf(input.get("item").getAsString(), 1);
            }
            inCounts[slot] = count;
            slot++;
        }
        slot = 0;
        for (JsonObject output : objects(json, "item_outputs")) {
            if (slot >= 16) break;
            if (output.has("item")) outItems[slot] = stackOf(output.get("item").getAsString(), 1);
            outCounts[slot] = output.has("count") ? output.get("count").getAsInt() : 1;
            outChance[slot] = output.has("chance") ? output.get("chance").getAsInt() : 10000;
            slot++;
        }
        slot = 0;
        for (JsonObject fluid : objects(json, "fluid_inputs")) {
            if (slot >= 9) break;
            fluidInId[slot] = fluid.has("fluid") ? fluid.get("fluid").getAsString() : "";
            fluidInAmount[slot] = fluid.has("amount") ? fluid.get("amount").getAsInt() : 1000;
            slot++;
        }
        slot = 0;
        for (JsonObject fluid : objects(json, "fluid_outputs")) {
            if (slot >= 9) break;
            fluidOutId[slot] = fluid.has("fluid") ? fluid.get("fluid").getAsString() : "";
            fluidOutAmount[slot] = fluid.has("amount") ? fluid.get("amount").getAsInt() : 1000;
            slot++;
        }
        setStatus("Loaded " + id, TEXT);
    }

    private void save() {
        String rawId = idField.getValue().trim();
        ResourceLocation id;
        try {
            id = new ResourceLocation(rawId);
        } catch (Throwable t) {
            setStatus("Bad id: " + rawId, DANGER);
            return;
        }

        JsonObject json = carried == null ? new JsonObject() : carried.deepCopy();
        json.addProperty("type", type);
        json.addProperty("duration", parseInt(durationField.getValue(), 0));
        json.addProperty("eut", parseLong(eutField.getValue(), 0L));

        JsonArray inputs = new JsonArray();
        for (int i = 0; i < 16; i++) {
            JsonObject input = new JsonObject();
            if (inTags[i] != null) input.addProperty("tag", inTags[i]);
            else if (!inItems[i].isEmpty()) input.addProperty("item", itemId(inItems[i]));
            else continue;
            input.addProperty("count", inCounts[i]);
            inputs.add(input);
        }
        json.add("item_inputs", inputs);

        JsonArray outputs = new JsonArray();
        for (int i = 0; i < 16; i++) {
            if (outItems[i].isEmpty()) continue;
            JsonObject output = new JsonObject();
            output.addProperty("item", itemId(outItems[i]));
            output.addProperty("count", outCounts[i]);
            if (outChance[i] < 10000) output.addProperty("chance", outChance[i]);
            outputs.add(output);
        }
        json.add("item_outputs", outputs);

        JsonArray fluidsIn = new JsonArray();
        for (int i = 0; i < 9; i++) {
            if (fluidInId[i] == null || fluidInId[i].isEmpty()) continue;
            JsonObject fluid = new JsonObject();
            fluid.addProperty("fluid", fluidInId[i]);
            fluid.addProperty("amount", fluidInAmount[i]);
            fluidsIn.add(fluid);
        }
        if (fluidsIn.size() > 0) json.add("fluid_inputs", fluidsIn);
        else json.remove("fluid_inputs");

        JsonArray fluidsOut = new JsonArray();
        for (int i = 0; i < 9; i++) {
            if (fluidOutId[i] == null || fluidOutId[i].isEmpty()) continue;
            JsonObject fluid = new JsonObject();
            fluid.addProperty("fluid", fluidOutId[i]);
            fluid.addProperty("amount", fluidOutAmount[i]);
            fluidsOut.add(fluid);
        }
        if (fluidsOut.size() > 0) json.add("fluid_outputs", fluidsOut);
        else json.remove("fluid_outputs");

        try {
            CointMultiblockRecipes.write(id, json);
            CointMultiblockRecipes.reload();
            CointMultiblockRecipes.refreshIndex();
            ids = new ArrayList<>(CointMultiblockRecipes.entries().keySet());
            com.coint.ui.emi.EmiClientHooks.reloadAll();
            applyOnServer();
            setStatus("Saved " + id, OK);
        } catch (Throwable t) {
            setStatus("Save failed: " + t.getMessage(), DANGER);
        }
    }

    private void applyOnServer() {
        var player = Minecraft.getInstance().player;
        if (player != null && player.connection != null) {
            player.connection.sendCommand("coint recipe reload");
        }
    }

    private void setStatus(String message, int color) {
        this.status = message;
        this.statusColor = color;
    }

    private static List<JsonObject> objects(JsonObject json, String key) {
        List<JsonObject> list = new ArrayList<>();
        if (!json.has(key)) return list;
        for (JsonElement element : json.getAsJsonArray(key)) {
            if (element.isJsonObject()) list.add(element.getAsJsonObject());
        }
        return list;
    }

    private static ItemStack stackOf(String id, int count) {
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item == null ? new ItemStack(Items.BARRIER, count) : new ItemStack(item, count);
    }

    private static String itemId(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? "minecraft:air" : id.toString();
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value.trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
