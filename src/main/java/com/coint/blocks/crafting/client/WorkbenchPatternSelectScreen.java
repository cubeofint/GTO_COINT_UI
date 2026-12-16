package com.coint.blocks.crafting.client;

import com.coint.blocks.crafting.WorkbenchPatternNetwork;
import com.coint.blocks.crafting.WorkbenchPatternNetwork.PatternOption;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Searchable recipe picker opened by Shift-right-clicking a Workbench Pattern. */
public final class WorkbenchPatternSelectScreen extends Screen {
    private static final int ROW_HEIGHT = 24;
    private static final int PANEL_MAX_WIDTH = 440;

    private final List<PatternOption> options;
    private final String currentRecipeId;
    private final List<PatternOption> filtered = new ArrayList<>();

    private EditBox searchBox;
    private String query = "";
    private int scroll;

    private int panelLeft;
    private int panelWidth;
    private int searchY;
    private int listTop;
    private int listHeight;

    public WorkbenchPatternSelectScreen(List<PatternOption> options, String currentRecipeId) {
        super(Component.translatable("coint_blocks.workbench_pattern.select_title"));
        this.options = options == null ? List.of() : List.copyOf(options);
        this.currentRecipeId = currentRecipeId == null ? "" : currentRecipeId;
    }

    public static void open(List<PatternOption> options, String currentRecipeId) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> minecraft.setScreen(
                new WorkbenchPatternSelectScreen(options, currentRecipeId)));
    }

    @Override
    protected void init() {
        this.panelWidth = Math.min(PANEL_MAX_WIDTH, Math.max(220, this.width - 20));
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.searchY = 42;
        this.searchBox = new EditBox(this.font, this.panelLeft + 8, this.searchY,
                this.panelWidth - 16, 18,
                Component.translatable("coint_blocks.workbench_pattern.search"));
        this.searchBox.setMaxLength(80);
        this.searchBox.setResponder(this::setQuery);
        this.searchBox.setValue(this.query);
        this.addRenderableWidget(this.searchBox);
        this.listTop = this.searchY + 24;
        this.listHeight = Math.max(ROWS_MIN_HEIGHT, this.height - this.listTop - 24);
        this.rebuildFiltered();
    }

    private static final int ROWS_MIN_HEIGHT = 48;

    private void setQuery(String value) {
        String next = value == null ? "" : value;
        if (!next.equals(this.query)) {
            this.query = next;
            this.scroll = 0;
            this.rebuildFiltered();
        }
    }

    private void rebuildFiltered() {
        String normalized = this.query.trim().toLowerCase(Locale.ROOT);
        this.filtered.clear();
        for (PatternOption option : this.options) {
            if (normalized.isEmpty() || matches(option, normalized)) {
                this.filtered.add(option);
            }
        }
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, this.filtered.size() - visibleRows()));
    }

    private static boolean matches(PatternOption option, String query) {
        String tier = option.minSize() + "\u00d7" + option.minSize();
        StringBuilder haystack = new StringBuilder();
        haystack.append(option.recipeId()).append(' ');
        haystack.append(tier).append(' ');
        ItemStack stack = option.result();
        if (!stack.isEmpty()) {
            haystack.append(stack.getHoverName().getString()).append(' ');
            ResourceLocation itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                    stack.getItem());
            if (itemId != null) haystack.append(itemId).append(' ');
        }
        return haystack.toString().toLowerCase(Locale.ROOT).contains(query);
    }

    private int visibleRows() {
        return Math.max(1, (this.listHeight - 4) / ROW_HEIGHT);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.searchBox != null) this.searchBox.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);

        int titleY = 16;
        graphics.drawCenteredString(this.font, this.title, this.width / 2, titleY, 0xFFEAF6FF);

        int left = this.panelLeft;
        int right = this.panelLeft + this.panelWidth;
        int top = this.listTop;
        int bottom = this.listTop + this.listHeight;

        graphics.fill(left - 2, top - 2, right + 2, bottom + 2, 0xC00B111C);
        graphics.fill(left - 2, top - 2, right + 2, top - 1, 0xFF3C8FB0);
        graphics.fill(left - 2, bottom + 1, right + 2, bottom + 2, 0xFF3C8FB0);
        graphics.fill(left - 2, top - 2, left - 1, bottom + 2, 0xFF3C8FB0);
        graphics.fill(right + 1, top - 2, right + 2, bottom + 2, 0xFF3C8FB0);

        int rows = visibleRows();
        if (this.filtered.isEmpty()) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("coint_blocks.workbench_pattern.not_found"),
                    this.width / 2, top + this.listHeight / 2 - 4, 0xFF8FA6BC);
        } else {
            int maxScroll = Math.max(0, this.filtered.size() - rows);
            this.scroll = Mth.clamp(this.scroll, 0, maxScroll);
            graphics.enableScissor(left, top, right, bottom);
            for (int row = 0; row < rows; row++) {
                int index = this.scroll + row;
                if (index >= this.filtered.size()) break;
                PatternOption option = this.filtered.get(index);
                int y = top + row * ROW_HEIGHT;
                boolean hovered = mouseX >= left && mouseX < right
                        && mouseY >= y && mouseY < y + ROW_HEIGHT;
                boolean selected = !this.currentRecipeId.isEmpty()
                        && this.currentRecipeId.equals(option.recipeId());
                if (hovered) {
                    graphics.fill(left, y, right, y + ROW_HEIGHT - 1, 0x553A6C86);
                }
                if (selected) {
                    graphics.fill(left, y, left + 2, y + ROW_HEIGHT - 1, 0xFF5FD8FF);
                    graphics.fill(left, y, right, y + ROW_HEIGHT - 1, 0x223C8FB0);
                }
                int tierColor = switch (option.minSize()) {
                    case 9 -> 0xFF6CD7FF;
                    case 11 -> 0xFFDD8EFF;
                    default -> 0xFFFFD166;
                };
                String tierText = option.minSize() + "\u00d7" + option.minSize();
                graphics.drawString(this.font, tierText, left + 8, y + 8, tierColor, false);

                int iconX = left + 48;
                graphics.renderItem(option.result(), iconX, y + 4);
                graphics.renderItemDecorations(this.font, option.result(), iconX, y + 4);

                int nameX = iconX + 22;
                int maxTextWidth = Math.max(24, right - nameX - 22);
                String name = this.font.plainSubstrByWidth(
                        option.result().getHoverName().getString(), maxTextWidth);
                graphics.drawString(this.font, name, nameX, y + 3, 0xFFF2F8FF, false);
                graphics.drawString(this.font,
                        this.font.plainSubstrByWidth(option.recipeId(), maxTextWidth),
                        nameX, y + 13, 0xFF7F93A8, false);
                if (selected) {
                    graphics.drawString(this.font, "\u2713", right - 13, y + 8,
                            0xFF6CFF9A, false);
                }
            }
            graphics.disableScissor();

            if (this.filtered.size() > rows) {
                int trackX = right - 5;
                int trackH = this.listHeight - 4;
                int thumbH = Math.max(18, trackH * rows / this.filtered.size());
                int thumbY = top + 2 + (trackH - thumbH) * this.scroll / maxScroll;
                graphics.fill(trackX, top + 2, trackX + 3, bottom - 2, 0x66304458);
                graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xFF6CC8E8);
            }
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        int left = this.panelLeft;
        int right = left + this.panelWidth;
        int top = this.listTop;
        int bottom = top + this.listHeight;
        if (mouseX < left || mouseX >= right || mouseY < top || mouseY >= bottom) {
            return false;
        }
        int row = (int) ((mouseY - top) / ROW_HEIGHT);
        if (row < 0 || row >= visibleRows()) return false;
        int index = this.scroll + row;
        if (index < 0 || index >= this.filtered.size()) return false;
        PatternOption option = this.filtered.get(index);
        WorkbenchPatternNetwork.selectRecipe(option.recipeId());
        this.onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int maxScroll = Math.max(0, this.filtered.size() - visibleRows());
        if (maxScroll > 0 && delta != 0.0D) {
            int step = (delta > 0.0D ? -1 : 1) * 2;
            this.scroll = Mth.clamp(this.scroll + step, 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
