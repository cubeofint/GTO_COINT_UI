package com.coint.blocks.crafting.client;

import com.coint.blocks.crafting.SynthesisShapedRecipe;
import com.coint.blocks.crafting.WorkbenchRecipeBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

/**
 * Visual editor for the Synthesis Horizon workbench recipes.
 *
 * <p>Left-click a cell with a palette item selected to paint it, right-click to
 * clear. Shift-click a palette stack to use it as the result. Saving writes a
 * JSON override into {@code config/coint_ui/recipes/} and hot-reloads the recipe
 * list (client + integrated server + EMI).</p>
 */
public final class RecipeEditorScreen extends Screen {
    private static final int CELL = 18;
    private static final int MAX = 13;
    private static final int PANEL_W = 470;
    private static final int PANEL_H = 486;

    private static final int BG = 0xFF0B1424;
    private static final int BG2 = 0xFF060A12;
    private static final int EDGE = 0xFF2F6BD8;
    private static final int ACCENT = 0xFF62D7FF;
    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int DANGER = 0xFFFF6B6B;
    private static final int OK = 0xFF6BFF9E;

    private final ItemStack[] cells = new ItemStack[MAX * MAX];
    private ItemStack result = ItemStack.EMPTY;
    private ItemStack brush = ItemStack.EMPTY;
    private int tier = 9;
    private int resultCount = 1;

    private int left;
    private int top;
    private int listPage;
    private List<ResourceLocation> ids = List.of();
    private EditBox idField;
    private String status = "";
    private int statusColor = MUTED;
    private final int initialTier;
    private boolean tierApplied;

    public RecipeEditorScreen() {
        this(9);
    }

    public RecipeEditorScreen(int tier) {
        super(Component.literal("COINT Recipe Editor"));
        this.initialTier = tier;
        java.util.Arrays.fill(this.cells, ItemStack.EMPTY);
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
        this.ids = WorkbenchRecipeBootstrap.ids();
        if (!tierApplied) {
            this.tier = switch (initialTier) {
                case 11 -> 11;
                case 13 -> 13;
                default -> 9;
            };
            tierApplied = true;
        }

        int fieldY = gridY() + tier * CELL + 6;
        this.idField = new EditBox(this.font, gridX(), fieldY, 220, 16,
                Component.literal("recipe id"));
        this.idField.setMaxLength(96);
        this.idField.setValue("crafting/new_recipe");
        addRenderableWidget(this.idField);
    }

    private int gridX() {
        return this.left + 10;
    }

    private int gridY() {
        return this.top + 34;
    }

    private int paletteY() {
        return gridY() + tier * CELL + 40;
    }

    private int listX() {
        return this.left + 300;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // custom panel only
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(this.left, this.top, this.left + PANEL_W, this.top + PANEL_H, BG);
        graphics.fillGradient(this.left + 1, this.top + 1, this.left + PANEL_W - 1,
                this.top + 18, 0xFF10203A, BG2);
        graphics.renderOutline(this.left, this.top, PANEL_W, PANEL_H, EDGE);
        graphics.drawString(this.font, "COINT · Recipe Editor", this.left + 8, this.top + 6, TEXT, false);
        String tierLabel = tier + "x" + tier;
        graphics.drawString(this.font, tierLabel, this.left + PANEL_W - 8 - this.font.width(tierLabel),
                this.top + 6, ACCENT, false);

        drawTierButtons(graphics, mouseX, mouseY);
        drawGrid(graphics, mouseX, mouseY);
        drawOutput(graphics, mouseX, mouseY);
        drawPalette(graphics, mouseX, mouseY);
        drawList(graphics, mouseX, mouseY);

        int fieldY = gridY() + tier * CELL + 6;
        drawButton(graphics, "Save", gridX() + 226, fieldY - 1, 44, 18, mouseX, mouseY, OK);
        drawButton(graphics, "Delete", gridX() + 274, fieldY - 1, 52, 18, mouseX, mouseY, DANGER);

        String hint = status.isEmpty()
                ? "LMB paint · RMB clear · Shift+LMB palette = result"
                : status;
        graphics.drawString(this.font, hint, this.left + 10, this.top + PANEL_H - 14,
                status.isEmpty() ? MUTED : statusColor, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawTierButtons(GuiGraphics graphics, int mouseX, int mouseY) {
        int[] tiers = {9, 11, 13};
        int x = gridX();
        for (int value : tiers) {
            boolean hovered = inside(mouseX, mouseY, x, top + 20, 34, 14);
            int color = value == tier ? ACCENT : MUTED;
            graphics.fill(x, top + 20, x + 34, top + 34, value == tier ? 0xFF102A4E : 0xFF0A1526);
            graphics.renderOutline(x, top + 20, 34, 14, hovered ? ACCENT : 0xFF1B3560);
            graphics.drawString(this.font, value + "x" + value, x + 3, top + 23, color, false);
            x += 38;
        }
        drawButton(graphics, "New", gridX() + 122, top + 20, 34, 14, mouseX, mouseY, TEXT);
        drawButton(graphics, "Reload", gridX() + 160, top + 20, 44, 14, mouseX, mouseY, TEXT);
    }

    private void drawGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        int gx = gridX();
        int gy = gridY();
        graphics.fill(gx - 2, gy - 2, gx + tier * CELL + 2, gy + tier * CELL + 2, 0xFF04101F);
        graphics.renderOutline(gx - 2, gy - 2, tier * CELL + 4, tier * CELL + 4, 0xFF13264E);
        for (int y = 0; y < tier; y++) {
            for (int x = 0; x < tier; x++) {
                int sx = gx + x * CELL;
                int sy = gy + y * CELL;
                boolean hovered = inside(mouseX, mouseY, sx, sy, 16, 16);
                graphics.fill(sx, sy, sx + 16, sy + 16, hovered ? 0xFF16305A : 0xFF0A1526);
                graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
                ItemStack stack = cells[y * MAX + x];
                if (!stack.isEmpty()) graphics.renderItem(stack, sx, sy);
            }
        }
    }

    private void drawOutput(GuiGraphics graphics, int mouseX, int mouseY) {
        int ox = gridX() + tier * CELL + 14;
        int oy = gridY() + tier * CELL / 2 - 9;
        graphics.drawString(this.font, "→", ox - 2, oy + 4, ACCENT, false);
        ox += 12;
        graphics.fill(ox, oy, ox + 22, oy + 22, 0xFF0A1526);
        graphics.renderOutline(ox, oy, 22, 22, GOLD);
        if (!result.isEmpty()) {
            graphics.renderItem(result.copyWithCount(1), ox + 3, oy + 3);
            graphics.drawString(this.font, "x" + resultCount, ox + 24, oy + 14, TEXT, false);
        }
        drawButton(graphics, "-", ox - 18, oy - 14, 14, 12, mouseX, mouseY, MUTED);
        drawButton(graphics, "+", ox + 15, oy - 14, 14, 12, mouseX, mouseY, MUTED);
    }

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        int px = gridX();
        int py = paletteY();
        graphics.drawString(this.font, "Palette (your inventory)", px, py - 10, MUTED, false);
        var player = Minecraft.getInstance().player;
        for (int i = 0; i < 36; i++) {
            int sx = px + (i % 9) * CELL;
            int sy = py + (i / 9) * CELL;
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF0A1526);
            graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
            ItemStack stack = player == null ? ItemStack.EMPTY : player.getInventory().getItem(i);
            if (!stack.isEmpty()) graphics.renderItem(stack, sx, sy);
        }
        if (!brush.isEmpty()) {
            int bx = px + 9 * CELL + 12;
            graphics.drawString(this.font, "Brush:", bx, py, MUTED, false);
            graphics.fill(bx, py + 12, bx + 22, py + 34, 0xFF0A1526);
            graphics.renderOutline(bx, py + 12, 22, 22, ACCENT);
            graphics.renderItem(brush, bx + 3, py + 15);
        }
    }

    private void drawList(GuiGraphics graphics, int mouseX, int mouseY) {
        int lx = listX();
        int ly = gridY();
        graphics.drawString(this.font, "Recipes", lx, ly - 10, MUTED, false);
        int rows = 14;
        int start = listPage * rows;
        for (int i = 0; i < rows; i++) {
            int index = start + i;
            if (index >= ids.size()) break;
            ResourceLocation id = ids.get(index);
            int y = ly + i * 15;
            boolean hovered = inside(mouseX, mouseY, lx, y, 168, 14);
            if (hovered) graphics.fill(lx, y, lx + 168, y + 14, 0xFF16305A);
            String path = id.getPath();
            if (this.font.width(path) > 164) path = this.font.plainSubstrByWidth(path, 160) + "…";
            graphics.drawString(this.font, path, lx + 3, y + 3,
                    idField != null && idField.getValue().equals(id.getPath()) ? ACCENT : TEXT, false);
        }
        int pages = Math.max(1, (ids.size() + rows - 1) / rows);
        drawButton(graphics, "<", lx, ly + rows * 15 + 4, 16, 14, mouseX, mouseY, MUTED);
        drawButton(graphics, ">", lx + 20, ly + rows * 15 + 4, 16, 14, mouseX, mouseY, MUTED);
        graphics.drawString(this.font, (listPage + 1) + "/" + pages, lx + 42,
                ly + rows * 15 + 7, MUTED, false);
    }

    private void drawButton(GuiGraphics graphics, String label, int x, int y, int w, int h,
                            int mouseX, int mouseY, int color) {
        boolean hovered = inside(mouseX, mouseY, x, y, w, h);
        graphics.fill(x, y, x + w, y + h, hovered ? 0xFF16305A : 0xFF0A1526);
        graphics.renderOutline(x, y, w, h, hovered ? ACCENT : 0xFF1B3560);
        graphics.drawString(this.font, label, x + (w - this.font.width(label)) / 2,
                y + (h - 8) / 2, color, false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int gx = gridX();
        int gy = gridY();

        for (int i = 0; i < 3; i++) {
            int value = 9 + i * 2;
            if (inside(mouseX, mouseY, gx + i * 38, top + 20, 34, 14)) {
                changeTier(value);
                return true;
            }
        }
        if (inside(mouseX, mouseY, gx + 122, top + 20, 34, 14)) {
            newRecipe();
            return true;
        }
        if (inside(mouseX, mouseY, gx + 160, top + 20, 44, 14)) {
            reloadAll();
            return true;
        }

        if (mouseX >= gx && mouseX < gx + tier * CELL && mouseY >= gy && mouseY < gy + tier * CELL) {
            int x = (int) ((mouseX - gx) / CELL);
            int y = (int) ((mouseY - gy) / CELL);
            int index = y * MAX + x;
            if (button == 1) {
                cells[index] = ItemStack.EMPTY;
                return true;
            }
            if (!brush.isEmpty()) {
                cells[index] = brush.copyWithCount(1);
            } else if (!cells[index].isEmpty()) {
                brush = cells[index].copyWithCount(1);
            }
            return true;
        }

        int ox = gx + tier * CELL + 26;
        int oy = gy + tier * CELL / 2 - 9;
        if (inside(mouseX, mouseY, ox - 18, oy - 14, 14, 12)) {
            resultCount = Math.max(1, resultCount - 1);
            return true;
        }
        if (inside(mouseX, mouseY, ox + 15, oy - 14, 14, 12)) {
            resultCount = Math.min(64, resultCount + 1);
            return true;
        }

        int py = paletteY();
        var player = Minecraft.getInstance().player;
        for (int i = 0; i < 36 && player != null; i++) {
            int sx = gx + (i % 9) * CELL;
            int sy = py + (i / 9) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) return true;
            if (hasShiftDown()) {
                result = stack.copyWithCount(1);
                resultCount = 1;
            } else {
                brush = stack.copyWithCount(1);
            }
            return true;
        }

        int fieldY = gy + tier * CELL + 6;
        if (inside(mouseX, mouseY, gx + 226, fieldY - 1, 44, 18)) {
            save();
            return true;
        }
        if (inside(mouseX, mouseY, gx + 274, fieldY - 1, 52, 18)) {
            deleteOverride();
            return true;
        }

        int lx = listX();
        int rows = 14;
        for (int i = 0; i < rows; i++) {
            int index = listPage * rows + i;
            if (index >= ids.size()) break;
            int y = gy + i * 15;
            if (inside(mouseX, mouseY, lx, y, 168, 14)) {
                loadRecipe(ids.get(index));
                return true;
            }
        }
        int bottom = gy + rows * 15 + 4;
        if (inside(mouseX, mouseY, lx, bottom, 16, 14)) {
            listPage = Math.max(0, listPage - 1);
            return true;
        }
        if (inside(mouseX, mouseY, lx + 20, bottom, 16, 14)) {
            int pages = Math.max(1, (ids.size() + rows - 1) / rows);
            listPage = Math.min(pages - 1, listPage + 1);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void changeTier(int value) {
        if (value == tier) return;
        String keepId = idField != null ? idField.getValue() : null;
        ItemStack[] old = cells.clone();
        java.util.Arrays.fill(cells, ItemStack.EMPTY);
        int copy = Math.min(tier, value);
        for (int y = 0; y < copy; y++) {
            System.arraycopy(old, y * MAX, cells, y * MAX, copy);
        }
        tier = value;
        clearWidgets();
        init();
        if (keepId != null && idField != null) idField.setValue(keepId);
    }

    private void newRecipe() {
        java.util.Arrays.fill(cells, ItemStack.EMPTY);
        result = ItemStack.EMPTY;
        resultCount = 1;
        brush = ItemStack.EMPTY;
        if (idField != null) idField.setValue("crafting/new_recipe");
        setStatus("New recipe", MUTED);
    }

    private void reloadAll() {
        WorkbenchRecipeBootstrap.reload();
        ids = WorkbenchRecipeBootstrap.ids();
        listPage = 0;
        com.coint.ui.emi.EmiClientHooks.reloadAll();
        setStatus("Reloaded " + ids.size() + " recipes", OK);
    }

    private void loadRecipe(ResourceLocation id) {
        CraftingRecipe recipe = null;
        for (CraftingRecipe candidate : WorkbenchRecipeBootstrap.all()) {
            if (candidate.getId().equals(id)) {
                recipe = candidate;
                break;
            }
        }
        if (recipe == null) {
            setStatus("Recipe not found: " + id, DANGER);
            return;
        }
        java.util.Arrays.fill(cells, ItemStack.EMPTY);
        if (recipe instanceof ShapedRecipe shaped) {
            int width = shaped.getWidth();
            int height = shaped.getHeight();
            int offsetX = Math.max(0, (tier - width) / 2);
            int offsetY = Math.max(0, (tier - height) / 2);
            List<Ingredient> ingredients = shaped.getIngredients();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    Ingredient ingredient = ingredients.get(x + y * width);
                    if (ingredient.isEmpty()) continue;
                    ItemStack[] items = ingredient.getItems();
                    if (items.length == 0) continue;
                    int gx = offsetX + x;
                    int gy = offsetY + y;
                    if (gx >= tier || gy >= tier) continue;
                    cells[gy * MAX + gx] = items[0].copyWithCount(1);
                }
            }
        }
        result = recipe.getResultItem(RegistryAccess.EMPTY).copy();
        resultCount = Math.max(1, result.getCount());
        if (idField != null) idField.setValue(id.getPath());
        setStatus("Loaded " + id.getPath(), TEXT);
    }

    private void save() {
        if (idField == null) return;
        String id = idField.getValue().trim().replace('.', '_');
        if (id.isEmpty()) {
            setStatus("Recipe id is empty", DANGER);
            return;
        }
        if (result.isEmpty()) {
            setStatus("Set a result: Shift+click a palette stack", DANGER);
            return;
        }
        List<ItemStack> grid = new ArrayList<>(tier * tier);
        for (int y = 0; y < tier; y++) {
            for (int x = 0; x < tier; x++) {
                grid.add(cells[y * MAX + x]);
            }
        }
        try {
            WorkbenchRecipeBootstrap.save(id, grid, tier, result, resultCount);
            ids = WorkbenchRecipeBootstrap.ids();
            com.coint.ui.emi.EmiClientHooks.reloadAll();
            applyOnServer();
            setStatus("Saved coint_ui:" + id, OK);
        } catch (Throwable t) {
            setStatus("Save failed: " + t.getMessage(), DANGER);
        }
    }

    private void deleteOverride() {
        if (idField == null) return;
        String id = idField.getValue().trim();
        try {
            boolean removed = WorkbenchRecipeBootstrap.delete(id);
            ids = WorkbenchRecipeBootstrap.ids();
            com.coint.ui.emi.EmiClientHooks.reloadAll();
            applyOnServer();
            setStatus(removed ? "Deleted override " + id : "No override for " + id,
                    removed ? OK : MUTED);
        } catch (Throwable t) {
            setStatus("Delete failed: " + t.getMessage(), DANGER);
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

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
