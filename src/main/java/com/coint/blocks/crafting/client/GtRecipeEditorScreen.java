package com.coint.blocks.crafting.client;

import com.coint.recipes.CointMultiblockRecipes;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Visual editor for the COINT GT multiblock recipes (item/fluid inputs and
 * outputs, EU/t, duration). Writes {@code config/coint_ui/multiblock_recipes/<id>.json}
 * and hot-reloads the runtime recipe database.
 */
public final class GtRecipeEditorScreen extends Screen {
    private static final int CELL = 18;
    private static final int PANEL_W = 500;
    private static final int PANEL_H = 500;

    private static final int BG = 0xFF0B1424;
    private static final int BG2 = 0xFF060A12;
    private static final int EDGE = 0xFF2F6BD8;
    private static final int ACCENT = 0xFF62D7FF;
    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int DANGER = 0xFFFF6B6B;
    private static final int OK = 0xFF6BFF9E;

    private static final String[] TYPES = {
            "coint_recipes:photonic_weaving",
            "coint_recipes:spacetime_compression",
            "coint_recipes:stargate_assembly",
            "gtceu:assembler",
    };
    private static final String[] TYPE_LABELS = {"Loom", "Chamber", "Foundry", "Assembler"};

    private final ItemStack[] inItems = new ItemStack[9];
    private final int[] inCounts = new int[9];
    private final String[] inTags = new String[9];
    private final ItemStack[] outItems = new ItemStack[3];
    private final int[] outCounts = new int[3];

    private final String[] fluidInId = {"", ""};
    private final String[] fluidInAmount = {"1000", "1000"};
    private final String fluidOutId = "";
    private String fluidOutAmount = "1000";

    private String type = TYPES[0];
    private ItemStack brush = ItemStack.EMPTY;

    private int left;
    private int top;
    private int listPage;
    private List<ResourceLocation> ids = List.of();
    private EditBox idField;
    private EditBox eutField;
    private EditBox durationField;
    private EditBox tagField;
    private EditBox[] fluidFields = new EditBox[0];
    private String status = "";
    private int statusColor = MUTED;

    public GtRecipeEditorScreen() {
        super(Component.literal("COINT GT Recipe Editor"));
        java.util.Arrays.fill(inItems, ItemStack.EMPTY);
        java.util.Arrays.fill(outItems, ItemStack.EMPTY);
        java.util.Arrays.fill(inCounts, 1);
        java.util.Arrays.fill(outCounts, 1);
    }

    private int gridX() {
        return left + 10;
    }

    private int itemInY() {
        return top + 58;
    }

    private int fluidY() {
        return top + 138;
    }

    private int paletteY() {
        return top + 216;
    }

    private int listX() {
        return left + 320;
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
        this.ids = new ArrayList<>(CointMultiblockRecipes.entries().keySet());

        idField = new EditBox(font, gridX(), top + 24, 244, 16, Component.literal("recipe id"));
        idField.setMaxLength(128);
        idField.setValue("coint_recipes:new_recipe");
        addRenderableWidget(idField);

        eutField = new EditBox(font, gridX() + 250, top + 24, 90, 16, Component.literal("EU/t"));
        eutField.setMaxLength(12);
        eutField.setValue("2147483647");
        addRenderableWidget(eutField);

        durationField = new EditBox(font, gridX() + 346, top + 24, 60, 16, Component.literal("ticks"));
        durationField.setMaxLength(8);
        durationField.setValue("1200");
        addRenderableWidget(durationField);

        tagField = new EditBox(font, gridX() + 120, fluidY() + 54, 140, 16, Component.literal("tag"));
        tagField.setMaxLength(96);
        tagField.setValue("gtceu:circuits/max");
        addRenderableWidget(tagField);

        fluidFields = new EditBox[4];
        fluidFields[0] = new EditBox(font, gridX(), fluidY() + 12, 150, 16, Component.literal("fluid"));
        fluidFields[1] = new EditBox(font, gridX() + 154, fluidY() + 12, 54, 16, Component.literal("mB"));
        fluidFields[2] = new EditBox(font, gridX(), fluidY() + 32, 150, 16, Component.literal("fluid"));
        fluidFields[3] = new EditBox(font, gridX() + 154, fluidY() + 32, 54, 16, Component.literal("mB"));
        fluidFields[0].setValue(fluidInId[0]);
        fluidFields[1].setValue(fluidInAmount[0]);
        fluidFields[2].setValue(fluidInId[1]);
        fluidFields[3].setValue(fluidInAmount[1]);
        for (EditBox field : fluidFields) {
            field.setMaxLength(96);
            addRenderableWidget(field);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // custom panel only
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, BG);
        graphics.fillGradient(left + 1, top + 1, left + PANEL_W - 1, top + 18, 0xFF10203A, BG2);
        graphics.renderOutline(left, top, PANEL_W, PANEL_H, EDGE);
        graphics.drawString(font, "COINT · GT Recipe Editor", left + 8, top + 6, TEXT, false);

        drawTypeButtons(graphics, mouseX, mouseY);
        drawItems(graphics, mouseX, mouseY);
        drawFluids(graphics, mouseX, mouseY);
        drawPalette(graphics, mouseX, mouseY);
        drawList(graphics, mouseX, mouseY);

        drawButton(graphics, "Save", gridX(), top + 430, 50, 18, mouseX, mouseY, OK);
        drawButton(graphics, "Delete", gridX() + 56, top + 430, 54, 18, mouseX, mouseY, DANGER);
        drawButton(graphics, "Reload", gridX() + 116, top + 430, 54, 18, mouseX, mouseY, TEXT);
        drawButton(graphics, "Bench editor", gridX() + 176, top + 430, 90, 18, mouseX, mouseY, ACCENT);

        String hint = status.isEmpty()
                ? "LMB paint · RMB clear · scroll = count · Shift+LMB palette = brush"
                : status;
        graphics.drawString(font, hint, left + 10, top + PANEL_H - 14,
                status.isEmpty() ? MUTED : statusColor, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawTypeButtons(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = gridX();
        for (int i = 0; i < TYPES.length; i++) {
            boolean active = TYPES[i].equals(type);
            boolean hovered = inside(mouseX, mouseY, x, top + 44, 62, 12);
            graphics.fill(x, top + 44, x + 62, top + 56, active ? 0xFF102A4E : 0xFF0A1526);
            graphics.renderOutline(x, top + 44, 62, 12, hovered ? ACCENT : 0xFF1B3560);
            graphics.drawString(font, TYPE_LABELS[i], x + 4, top + 46, active ? ACCENT : MUTED, false);
            x += 66;
        }
    }

    private void drawItems(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, "Inputs", gridX(), itemInY() - 10, MUTED, false);
        for (int i = 0; i < 9; i++) {
            int sx = gridX() + (i % 3) * CELL;
            int sy = itemInY() + (i / 3) * CELL;
            drawCell(graphics, mouseX, mouseY, sx, sy, inItems[i], inTags[i], inCounts[i]);
        }

        int ox = gridX() + 120;
        graphics.drawString(font, "Outputs", ox, itemInY() - 10, MUTED, false);
        for (int i = 0; i < 3; i++) {
            int sx = ox + i * CELL;
            int sy = itemInY();
            drawCell(graphics, mouseX, mouseY, sx, sy, outItems[i], null, outCounts[i]);
        }

        graphics.drawString(font, "Tag:", ox - 40, fluidY() + 58, MUTED, false);
        drawButton(graphics, "Add", ox + 90, fluidY() + 54, 34, 16, mouseX, mouseY, TEXT);
    }

    private void drawCell(GuiGraphics graphics, int mouseX, int mouseY, int sx, int sy,
                          ItemStack stack, String tag, int count) {
        boolean hovered = inside(mouseX, mouseY, sx, sy, 16, 16);
        graphics.fill(sx, sy, sx + 16, sy + 16, hovered ? 0xFF16305A : 0xFF0A1526);
        graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
        if (tag != null) {
            graphics.drawString(font, "T", sx + 5, sy + 4, ACCENT, false);
            if (hovered) {
                graphics.renderTooltip(font, Component.literal("#" + tag), mouseX, mouseY);
            }
            return;
        }
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, sx, sy);
            if (count > 1) {
                graphics.drawString(font, String.valueOf(count), sx + 14 - font.width(String.valueOf(count)),
                        sy + 9, 0xFFFFFFFF, true);
            }
        }
    }

    private void drawFluids(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, "Fluid inputs (id + mB)", gridX(), fluidY(), MUTED, false);
        graphics.drawString(font, "Out", gridX() + 220, fluidY() + 18, MUTED, false);
    }

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        int px = gridX();
        int py = paletteY();
        graphics.drawString(font, "Palette", px, py - 10, MUTED, false);
        var player = Minecraft.getInstance().player;
        for (int i = 0; i < 36; i++) {
            int sx = px + (i % 9) * CELL;
            int sy = py + (i / 9) * CELL;
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF0A1526);
            graphics.renderOutline(sx, sy, 16, 16, 0xFF1B3560);
            ItemStack stack = player == null ? ItemStack.EMPTY : player.getInventory().getItem(i);
            if (!stack.isEmpty()) graphics.renderItem(stack, sx, sy);
        }
        int bx = px + 9 * CELL + 12;
        graphics.drawString(font, "Brush", bx, py, MUTED, false);
        graphics.fill(bx, py + 12, bx + 22, py + 34, 0xFF0A1526);
        graphics.renderOutline(bx, py + 12, 22, 22, ACCENT);
        if (!brush.isEmpty()) graphics.renderItem(brush, bx + 3, py + 15);
    }

    private void drawList(GuiGraphics graphics, int mouseX, int mouseY) {
        int lx = listX();
        int ly = top + 58;
        graphics.drawString(font, "Multiblock recipes", lx, ly - 10, MUTED, false);
        int rows = 14;
        for (int i = 0; i < rows; i++) {
            int index = listPage * rows + i;
            if (index >= ids.size()) break;
            ResourceLocation id = ids.get(index);
            int y = ly + i * 15;
            boolean hovered = inside(mouseX, mouseY, lx, y, 160, 14);
            if (hovered) graphics.fill(lx, y, lx + 160, y + 14, 0xFF16305A);
            String path = id.getPath();
            if (font.width(path) > 156) path = font.plainSubstrByWidth(path, 152) + "…";
            graphics.drawString(font, path, lx + 3, y + 3,
                    idField != null && idField.getValue().equals(id.toString()) ? ACCENT : TEXT, false);
        }
        int pages = Math.max(1, (ids.size() + rows - 1) / rows);
        drawButton(graphics, "<", lx, ly + rows * 15 + 4, 16, 14, mouseX, mouseY, MUTED);
        drawButton(graphics, ">", lx + 20, ly + rows * 15 + 4, 16, 14, mouseX, mouseY, MUTED);
        graphics.drawString(font, (listPage + 1) + "/" + pages, lx + 42, ly + rows * 15 + 7, MUTED, false);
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

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < TYPES.length; i++) {
            if (inside(mouseX, mouseY, gridX() + i * 66, top + 44, 62, 12)) {
                type = TYPES[i];
                return true;
            }
        }

        for (int i = 0; i < 9; i++) {
            int sx = gridX() + (i % 3) * CELL;
            int sy = itemInY() + (i / 3) * CELL;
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

        int ox = gridX() + 120;
        for (int i = 0; i < 3; i++) {
            int sx = ox + i * CELL;
            if (!inside(mouseX, mouseY, sx, itemInY(), 16, 16)) continue;
            if (button == 1) {
                outItems[i] = ItemStack.EMPTY;
            } else if (!brush.isEmpty()) {
                outItems[i] = brush.copyWithCount(1);
                outCounts[i] = 1;
            } else if (!outItems[i].isEmpty()) {
                brush = outItems[i].copyWithCount(1);
            }
            return true;
        }

        if (inside(mouseX, mouseY, ox + 90, fluidY() + 54, 34, 16)) {
            addTag();
            return true;
        }

        int py = paletteY();
        var player = Minecraft.getInstance().player;
        for (int i = 0; i < 36 && player != null; i++) {
            int sx = gridX() + (i % 9) * CELL;
            int sy = py + (i / 9) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) brush = stack.copyWithCount(1);
            return true;
        }

        if (inside(mouseX, mouseY, gridX(), top + 430, 50, 18)) {
            save();
            return true;
        }
        if (inside(mouseX, mouseY, gridX() + 56, top + 430, 54, 18)) {
            delete();
            return true;
        }
        if (inside(mouseX, mouseY, gridX() + 116, top + 430, 54, 18)) {
            reloadAll();
            return true;
        }
        if (inside(mouseX, mouseY, gridX() + 176, top + 430, 90, 18)) {
            Minecraft.getInstance().setScreen(new RecipeEditorScreen());
            return true;
        }

        int lx = listX();
        int ly = top + 58;
        int rows = 14;
        for (int i = 0; i < rows; i++) {
            int index = listPage * rows + i;
            if (index >= ids.size()) break;
            if (inside(mouseX, mouseY, lx, ly + i * 15, 160, 14)) {
                loadRecipe(ids.get(index));
                return true;
            }
        }
        int bottom = ly + rows * 15 + 4;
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

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        for (int i = 0; i < 9; i++) {
            int sx = gridX() + (i % 3) * CELL;
            int sy = itemInY() + (i / 3) * CELL;
            if (!inside(mouseX, mouseY, sx, sy, 16, 16)) continue;
            inCounts[i] = clamp(inCounts[i] + (delta > 0 ? (hasShiftDown() ? 10 : 1) : -1));
            return true;
        }
        int ox = gridX() + 120;
        for (int i = 0; i < 3; i++) {
            int sx = ox + i * CELL;
            if (!inside(mouseX, mouseY, sx, itemInY(), 16, 16)) continue;
            outCounts[i] = clamp(outCounts[i] + (delta > 0 ? 1 : -1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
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
        for (int i = 0; i < 9; i++) {
            if (inTags[i] == null && inItems[i].isEmpty()) {
                inTags[i] = tag;
                inCounts[i] = 1;
                setStatus("Tag added to slot " + (i + 1), OK);
                return;
            }
        }
        setStatus("No free input slot", DANGER);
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
        java.util.Arrays.fill(inItems, ItemStack.EMPTY);
        java.util.Arrays.fill(inTags, null);
        java.util.Arrays.fill(outItems, ItemStack.EMPTY);
        java.util.Arrays.fill(inCounts, 1);
        java.util.Arrays.fill(outCounts, 1);
        fluidInId[0] = "";
        fluidInId[1] = "";
        fluidInAmount[0] = "1000";
        fluidInAmount[1] = "1000";

        type = json.has("type") ? json.get("type").getAsString() : TYPES[0];
        idField.setValue(id.toString());
        eutField.setValue(String.valueOf(json.has("eut") ? json.get("eut").getAsLong() : 0L));
        durationField.setValue(String.valueOf(json.has("duration") ? json.get("duration").getAsInt() : 100));

        int inputSlot = 0;
        for (JsonObject input : objects(json, "item_inputs")) {
            if (inputSlot >= 9) break;
            int count = input.has("count") ? input.get("count").getAsInt() : 1;
            if (input.has("tag")) {
                inTags[inputSlot] = input.get("tag").getAsString();
            } else if (input.has("item")) {
                inItems[inputSlot] = stackOf(input.get("item").getAsString(), 1);
            }
            inCounts[inputSlot] = count;
            inputSlot++;
        }
        int outputSlot = 0;
        for (JsonObject output : objects(json, "item_outputs")) {
            if (outputSlot >= 3) break;
            if (output.has("item")) {
                outItems[outputSlot] = stackOf(output.get("item").getAsString(), 1);
            }
            outCounts[outputSlot] = output.has("count") ? output.get("count").getAsInt() : 1;
            outputSlot++;
        }
        int fluidSlot = 0;
        for (JsonObject fluid : objects(json, "fluid_inputs")) {
            if (fluidSlot >= 2) break;
            fluidInId[fluidSlot] = fluid.has("fluid") ? fluid.get("fluid").getAsString() : "";
            fluidInAmount[fluidSlot] = String.valueOf(fluid.has("amount") ? fluid.get("amount").getAsInt() : 1000);
            fluidSlot++;
        }
        fluidFields[0].setValue(fluidInId[0]);
        fluidFields[1].setValue(fluidInAmount[0]);
        fluidFields[2].setValue(fluidInId[1]);
        fluidFields[3].setValue(fluidInAmount[1]);
        setStatus("Loaded " + id, TEXT);
    }

    private void save() {
        String rawId = idField.getValue().trim();
        if (rawId.isEmpty()) {
            setStatus("Recipe id is empty", DANGER);
            return;
        }
        ResourceLocation id;
        try {
            id = new ResourceLocation(rawId);
        } catch (Throwable t) {
            setStatus("Bad id: " + rawId, DANGER);
            return;
        }

        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        json.addProperty("duration", parseInt(durationField.getValue(), 100));
        json.addProperty("eut", parseLong(eutField.getValue(), 0L));

        JsonArray inputs = new JsonArray();
        for (int i = 0; i < 9; i++) {
            JsonObject input = new JsonObject();
            if (inTags[i] != null) {
                input.addProperty("tag", inTags[i]);
            } else if (!inItems[i].isEmpty()) {
                input.addProperty("item", itemId(inItems[i]));
            } else {
                continue;
            }
            input.addProperty("count", inCounts[i]);
            inputs.add(input);
        }
        json.add("item_inputs", inputs);

        JsonArray outputs = new JsonArray();
        for (int i = 0; i < 3; i++) {
            if (outItems[i].isEmpty()) continue;
            JsonObject output = new JsonObject();
            output.addProperty("item", itemId(outItems[i]));
            output.addProperty("count", outCounts[i]);
            outputs.add(output);
        }
        json.add("item_outputs", outputs);

        JsonArray fluidsIn = new JsonArray();
        for (int i = 0; i < 2; i++) {
            String fluid = fluidFields[i * 2].getValue().trim();
            if (fluid.isEmpty()) continue;
            JsonObject input = new JsonObject();
            input.addProperty("fluid", fluid);
            input.addProperty("amount", parseInt(fluidFields[i * 2 + 1].getValue(), 1000));
            fluidsIn.add(input);
        }
        if (fluidsIn.size() > 0) json.add("fluid_inputs", fluidsIn);

        try {
            CointMultiblockRecipes.write(id, json);
            CointMultiblockRecipes.reload();
            ids = new ArrayList<>(CointMultiblockRecipes.entries().keySet());
            com.coint.ui.emi.EmiClientHooks.reloadAll();
            applyOnServer();
            setStatus("Saved " + id, OK);
        } catch (Throwable t) {
            setStatus("Save failed: " + t.getMessage(), DANGER);
        }
    }

    private void delete() {
        String rawId = idField.getValue().trim();
        try {
            CointMultiblockRecipes.delete(new ResourceLocation(rawId));
            CointMultiblockRecipes.reload();
            ids = new ArrayList<>(CointMultiblockRecipes.entries().keySet());
            com.coint.ui.emi.EmiClientHooks.reloadAll();
            applyOnServer();
            setStatus("Deleted override " + rawId, OK);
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
