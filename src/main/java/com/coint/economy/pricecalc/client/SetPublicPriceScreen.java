package com.coint.economy.pricecalc.client;

import com.coint.economy.pricecalc.PriceCalcNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Small prompt opened by the {@code O} (RU: {@code Щ}) key: set the public minimum price
 * for the hovered/held item. Enter saves, Esc cancels.
 */
public final class SetPublicPriceScreen extends Screen {
    private final Screen parent;
    private final String itemId;
    private final String displayName;
    private final boolean fluid;
    private final double initial;
    private EditBox field;
    private Component error;

    public SetPublicPriceScreen(Screen parent, String itemId, String displayName,
                                boolean fluid, double initial) {
        super(Component.literal("Минимальная цена"));
        this.parent = parent;
        this.itemId = itemId;
        this.displayName = displayName;
        this.fluid = fluid;
        this.initial = initial;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        field = new EditBox(this.font, cx - 100, cy - 10, 200, 20, Component.literal("G"));
        field.setMaxLength(24);
        field.setValue(initial > 0D ? PriceCalcClient.formatPrice(initial) : "");
        field.setFilter(value -> value.isEmpty() || value.matches("[0-9., ]*"));
        addRenderableWidget(field);
        setInitialFocus(field);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int cx = this.width / 2;
        int cy = this.height / 2;
        graphics.drawCenteredString(this.font, this.title, cx, cy - 76, 0xFFFFFF);
        graphics.drawCenteredString(this.font, displayName, cx, cy - 56, 0xFFD166);
        graphics.drawCenteredString(this.font, "Цена за 1 шт, в G", cx, cy - 36, 0xA9BEE2);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, "Enter — сохранить · Esc — отмена",
                cx, cy + 22, 0x8FA4C8);
        if (error != null) {
            graphics.drawCenteredString(this.font, error, cx, cy + 40, 0xFF6B6B);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            submit();
            return true;
        }
        if (keyCode == 256) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void submit() {
        String raw = field == null ? "" : field.getValue().trim()
                .replace(" ", "").replace(',', '.');
        if (raw.isEmpty()) {
            error = Component.literal("Введи цену");
            return;
        }
        try {
            double price = Double.parseDouble(raw);
            if (!Double.isFinite(price) || price <= 0D) throw new NumberFormatException();
            PriceCalcNetwork.setPublicPrice(itemId, fluid, price);
            onClose();
        } catch (NumberFormatException exception) {
            error = Component.literal("Некорректная цена");
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
