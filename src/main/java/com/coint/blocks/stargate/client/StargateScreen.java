package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateControllerBlock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;

/**
 * Stargate controller screen.
 *
 * <p>Mirrors the GT multiblock panel layout (title bar, status lines, slot grid) without needing a
 * GT machine definition, which cannot be registered after GTCEu freezes its machine registry.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class StargateScreen extends Screen {
    private static final int PANEL_W = 300;
    private static final int PANEL_H = 190;
    private static final int BG = 0xFF10161F;
    private static final int BG_INNER = 0xFF161E29;
    private static final int BORDER = 0xFF3C4A5E;
    private static final int TITLE = 0xFFE8F0FF;
    private static final int TEXT = 0xFFB8C6DA;
    private static final int MUTED = 0xFF7C8BA0;
    private static final int GREEN = 0xFF5BD98A;
    private static final int RED = 0xFFE06C6C;

    private final BlockPos pos;
    private final boolean formed;
    private final boolean singleplayer;

    private StargateScreen(BlockPos pos, boolean formed) {
        super(Component.translatable("block.coint_recipes.stargate"));
        this.pos = pos;
        this.formed = formed;
        this.singleplayer = Minecraft.getInstance().hasSingleplayerServer();
    }

    public static void open(BlockPos pos, BlockState state) {
        boolean formed = state.hasProperty(StargateControllerBlock.FORMED)
                && state.getValue(StargateControllerBlock.FORMED);
        Minecraft.getInstance().setScreen(new StargateScreen(pos, formed));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int x = (width - PANEL_W) / 2;
        int y = (height - PANEL_H) / 2;

        graphics.fill(x - 2, y - 2, x + PANEL_W + 2, y + PANEL_H + 2, 0xFF05080C);
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, BG);
        graphics.fill(x + 1, y + 1, x + PANEL_W - 1, y + PANEL_H - 1, BG_INNER);
        graphics.fill(x, y, x + PANEL_W, y + 1, BORDER);
        graphics.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, BORDER);
        graphics.fill(x, y, x + 1, y + PANEL_H, BORDER);
        graphics.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, BORDER);

        int cx = x + 14;
        int cy = y + 12;
        graphics.drawString(font, Component.translatable("block.coint_recipes.stargate"), cx, cy, TITLE, false);
        graphics.fill(cx, cy + 14, x + PANEL_W - 14, cy + 15, BORDER);

        graphics.drawString(font, statusText(), cx, cy + 26, formed ? GREEN : RED, false);
        graphics.drawString(font, Component.literal("Контроллер: " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()),
                cx, cy + 42, MUTED, false);
        graphics.drawString(font, Component.literal(formed
                        ? "Кольцо собрано, врата готовы к активации."
                        : "Соберите кольцо 7×7 из корпуса звёздных врат."),
                cx, cy + 56, TEXT, false);

        // Slot grid placeholder, styled after the GT multiblock panel.
        int gridY = y + 96;
        int cell = 18;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int sx = cx + col * cell;
                int sy = gridY + row * cell;
                graphics.fill(sx, sy, sx + cell - 2, sy + cell - 2, 0xFF0C1118);
                graphics.fill(sx, sy, sx + cell - 2, sy + 1, 0xFF2B3644);
            }
        }

        graphics.drawString(font, Component.literal("Выбор пункта назначения появится позже."),
                cx, y + PANEL_H - 20, MUTED, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private Component statusText() {
        return formed
                ? Component.literal("Структура: собрана")
                : Component.literal("Структура: не собрана");
    }

    @Override
    public boolean isPauseScreen() {
        return singleplayer;
    }
}
