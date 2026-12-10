package com.coint.ui.client.radio;

import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Small modal for adding a custom stream URL. */
public final class RadioAddScreen extends Screen {
    private static final int PANEL_W = 430;
    private static final int PANEL_H = 196;
    private static final int[] ACCENTS = {
            0xFF5AC8FA, 0xFF39D98A, 0xFF4DD0E1, 0xFF7E8CE0, 0xFF2F80ED, 0xFFFF6B6B,
            0xFFB06AB3, 0xFFF2994A, 0xFFFF3D71, 0xFF9B51E0, 0xFF27AE60, 0xFF56CCF2
    };

    private final Screen parent;
    private EditBox nameField;
    private EditBox urlField;
    private String error = "";

    public RadioAddScreen(Screen parent) {
        super(Component.literal("COINT Radio"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int x = (width - PANEL_W) / 2;
        int y = (height - PANEL_H) / 2;

        nameField = new EditBox(font, x + 24, y + 58, PANEL_W - 48, 20,
                Component.literal(L10n.tr("coint_ui.radio.add.name")));
        nameField.setMaxLength(48);
        nameField.setHint(Component.literal(L10n.tr("coint_ui.radio.add.name")));
        addRenderableWidget(nameField);

        urlField = new EditBox(font, x + 24, y + 102, PANEL_W - 48, 20,
                Component.literal(L10n.tr("coint_ui.radio.add.url")));
        urlField.setMaxLength(512);
        urlField.setHint(Component.literal("https://.../stream.aacp"));
        addRenderableWidget(urlField);

        addRenderableWidget(Button.builder(Component.literal(L10n.tr("coint_ui.radio.add.save")),
                b -> save(x, y)).bounds(x + 24, y + 148, (PANEL_W - 60) / 2, 24).build());
        addRenderableWidget(Button.builder(Component.literal(L10n.tr("coint_ui.radio.add.cancel")),
                b -> cancel()).bounds(x + 24 + (PANEL_W - 60) / 2 + 12, y + 148,
                (PANEL_W - 60) / 2, 24).build());
    }

    private void save(int x, int y) {
        String name = nameField.getValue() == null ? "" : nameField.getValue().trim();
        String url = urlField.getValue() == null ? "" : urlField.getValue().trim();
        if (!(url.startsWith("http://") || url.startsWith("https://")) || url.length() < 10) {
            error = L10n.tr("coint_ui.radio.add.invalid");
            return;
        }
        if (name.isEmpty()) name = L10n.tr("coint_ui.radio.custom");

        int hash = Math.abs(url.hashCode());
        String id = "custom_" + Integer.toHexString(hash) + "_"
                + Integer.toHexString((int) (System.currentTimeMillis() & 0xFFFF));
        ClientPrefs.addRadioCustomStation(new RadioCustomStation(
                id, name, url, ACCENTS[hash % ACCENTS.length]));
        ClientPrefs.setRadioStation(id);
        UiSounds.click();
        Minecraft.getInstance().setScreen(new RadioScreen());
    }

    private void cancel() {
        UiSounds.click();
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = (width - PANEL_W) / 2;
        int y = (height - PANEL_H) / 2;

        g.fill(0, 0, width, height, 0x99040A14);
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0xFF071021);
        g.fill(x, y, x + PANEL_W, y + 1, 0xFF2F6BD8);
        g.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, 0xFF2F6BD8);

        g.drawString(font, L10n.tr("coint_ui.radio.add.title"), x + 24, y + 16, 0xEAF6FF, false);
        g.drawString(font, L10n.tr("coint_ui.radio.add.name_label"), x + 24, y + 46, 0x8FA4C8, false);
        g.drawString(font, L10n.tr("coint_ui.radio.add.url_label"), x + 24, y + 90, 0x8FA4C8, false);
        if (!error.isEmpty()) {
            g.drawString(font, error, x + 24, y + 128, 0xFFFF5C6C, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cancel();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            save((width - PANEL_W) / 2, (height - PANEL_H) / 2);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
