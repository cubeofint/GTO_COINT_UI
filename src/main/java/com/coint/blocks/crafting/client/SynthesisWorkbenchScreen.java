package com.coint.blocks.crafting.client;

import com.coint.blocks.crafting.SynthesisWorkbenchMenu;
import com.coint.blocks.crafting.WorkbenchLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Adaptive workbench screen.
 *
 * <p>The menu is built with the full per-tier 18 px geometry because
 * {@code Slot.x/y} are final in 1.20.1. On small windows the whole panel is scaled
 * down uniformly (auto-compact), keeping every cell reachable and hit-testing
 * correct. At GUI scale 2 and 3 on 1080p the panel is drawn at 1:1.</p>
 */
public final class SynthesisWorkbenchScreen extends AbstractContainerScreen<SynthesisWorkbenchMenu> {
    private static final ResourceLocation SLOT =
            new ResourceLocation("coint_blocks", "textures/gui/crafting/slot.png");
    private static final ResourceLocation SLOT_RESULT =
            new ResourceLocation("coint_blocks", "textures/gui/crafting/slot_result.png");

    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int ACCENT = 0xFF62D7FF;
    private static final int EDGE = 0xFF2F6BD8;
    private static final int CARD_EDGE = 0xFF13264E;
    private static final int INNER = 0xFF04101F;
    private static final int GOLD = 0xFFFFD166;

    private final WorkbenchLayout layout;
    private float uiScale = 1.0F;

    public SynthesisWorkbenchScreen(SynthesisWorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.layout = WorkbenchLayout.forTier(menu.tier());
        this.imageWidth = this.layout.width();
        this.imageHeight = this.layout.height();
    }

    @Override
    protected void init() {
        this.imageWidth = this.layout.width();
        this.imageHeight = this.layout.height();
        super.init();

        float byWidth = (this.width - 8.0F) / this.imageWidth;
        float byHeight = (this.height - 8.0F) / this.imageHeight;
        this.uiScale = Math.max(0.5F, Math.min(1.0F, Math.min(byWidth, byHeight)));
    }

    private double inverseX(double mouseX) {
        if (this.uiScale >= 0.999F) return mouseX;
        return (mouseX - this.width / 2.0D) / this.uiScale + this.width / 2.0D;
    }

    private double inverseY(double mouseY) {
        if (this.uiScale >= 0.999F) return mouseY;
        return (mouseY - this.height / 2.0D) / this.uiScale + this.height / 2.0D;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean scaled = this.uiScale < 0.999F;
        if (scaled) {
            graphics.pose().pushPose();
            graphics.pose().translate(this.width / 2.0F, this.height / 2.0F, 0.0F);
            graphics.pose().scale(this.uiScale, this.uiScale, 1.0F);
            graphics.pose().translate(-this.width / 2.0F, -this.height / 2.0F, 0.0F);
        }
        super.render(graphics, (int) inverseX(mouseX), (int) inverseY(mouseY), partialTick);
        if (scaled) {
            graphics.pose().popPose();
        }

        // Draw the hovered slot tooltip ourselves: Forge's container tooltip hook
        // does not fire reliably for this screen, and EMI also needs the item-stack
        // tooltip call to know which stack R/U should act on.
        if (this.menu.getCarried().isEmpty()) {
            Slot hovered = slotUnderMouse(mouseX, mouseY);
            if (hovered != null) {
                graphics.renderTooltip(this.font, hovered.getItem(), mouseX, mouseY);
            } else if (isOverRecipesArrow(inverseX(mouseX), inverseY(mouseY))) {
                graphics.renderTooltip(this.font,
                        Component.translatable("coint_blocks.workbench.recipes"), mouseX, mouseY);
            }
        }
    }

    private int arrowBoxX() {
        return this.leftPos + this.layout.resultX() - 11;
    }

    private int arrowBoxY() {
        return this.topPos + this.layout.resultY() + 1;
    }

    private boolean isOverRecipesArrow(double mouseX, double mouseY) {
        return mouseX >= arrowBoxX() && mouseX < arrowBoxX() + 10
                && mouseY >= arrowBoxY() && mouseY < arrowBoxY() + 15;
    }

    private Slot slotUnderMouse(int mouseX, int mouseY) {
        double mx = inverseX(mouseX);
        double my = inverseY(mouseY);
        for (Slot slot : this.menu.slots) {
            if (!slot.isActive() || !slot.hasItem()) continue;
            int sx = this.leftPos + slot.x;
            int sy = this.topPos + slot.y;
            if (mx >= sx && mx < sx + 16 && my >= sy && my < sy + 16) {
                return slot;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = inverseX(mouseX);
        double my = inverseY(mouseY);
        if (button == 0 && isOverRecipesArrow(mx, my)) {
            com.coint.ui.emi.EmiClientHooks.openWorkbenchRecipes(this.menu.tier());
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(inverseX(mouseX), inverseY(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        return super.mouseDragged(inverseX(mouseX), inverseY(mouseY), button,
                dragX / this.uiScale, dragY / this.uiScale);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // ContainerScreenSkin sets a blue tint before calling renderBg; neutralise it
        // so the palette is drawn exactly as designed.
        graphics.setColor(1F, 1F, 1F, 1F);

        int x = this.leftPos;
        int y = this.topPos;
        graphics.fillGradient(x, y, x + this.imageWidth, y + this.imageHeight,
                0xFF0B1424, 0xFF060A12);
        graphics.renderOutline(x, y, this.imageWidth, this.imageHeight, EDGE);
        graphics.fill(x + 2, y, x + this.imageWidth - 2, y + 2, ACCENT);
        graphics.fill(x + 2, y + 16, x + this.imageWidth - 2, y + 17, CARD_EDGE);

        int gridWidth = this.menu.gridSize() * this.layout.pitch();
        int gridHeight = this.menu.gridSize() * this.layout.pitch();
        int wellX = x + this.layout.gridX() - 3;
        int wellY = y + this.layout.gridY() - 3;
        graphics.fill(wellX, wellY, wellX + gridWidth + 6, wellY + gridHeight + 6, INNER);
        graphics.renderOutline(wellX, wellY, gridWidth + 6, gridHeight + 6, CARD_EDGE);

        for (Slot slot : this.menu.slots) {
            boolean result = slot.index == SynthesisWorkbenchMenu.RESULT_SLOT;
            ResourceLocation texture = result ? SLOT_RESULT : SLOT;
            graphics.blit(texture, x + slot.x - 1, y + slot.y - 1,
                    0.0F, 0.0F, 18, 18, 18, 18);
        }

        boolean overArrow = isOverRecipesArrow(mouseX, mouseY);
        if (overArrow) {
            graphics.fill(arrowBoxX(), arrowBoxY(), arrowBoxX() + 10, arrowBoxY() + 15, 0x3362D7FF);
            graphics.renderOutline(arrowBoxX(), arrowBoxY(), 10, 15, EDGE);
        }
        int arrowColor = overArrow ? 0xFFFFFFFF : ACCENT;
        int arrowX = x + this.layout.resultX() - 9;
        int arrowY = y + this.layout.resultY() + 4;
        graphics.fill(arrowX, arrowY + 4, arrowX + 6, arrowY + 6, arrowColor);
        graphics.fill(arrowX + 6, arrowY + 3, arrowX + 7, arrowY + 7, arrowColor);
        graphics.fill(arrowX + 7, arrowY + 4, arrowX + 8, arrowY + 6, arrowColor);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 8, 6, TEXT, false);

        String tier = this.menu.gridSize() + "x" + this.menu.gridSize();
        int badgeWidth = this.font.width(tier) + 8;
        int badgeX = this.imageWidth - badgeWidth - 8;
        graphics.fill(badgeX, 4, badgeX + badgeWidth, 15, 0xFF102A4E);
        graphics.renderOutline(badgeX, 4, badgeWidth, 11, EDGE);
        graphics.drawString(this.font, tier, badgeX + 4, 6, ACCENT, false);

        graphics.drawString(this.font, Component.translatable("container.inventory"),
                this.layout.inventoryX(), this.layout.inventoryY() - 10, MUTED, false);
        graphics.drawString(this.font, ">", this.layout.resultX() - 9,
                this.layout.resultY() + 5,
                isOverRecipesArrow(mouseX, mouseY) ? 0xFFFFFFFF : GOLD, false);
    }
}
