package com.coint.blocks.crafting;

/**
 * Per-tier geometry. Slot coordinates are fixed at menu construction because
 * {@code Slot.x/y} are final in 1.20.1; the screen scales the panel if needed.
 */
public record WorkbenchLayout(
        int pitch,
        int width,
        int height,
        int gridX,
        int gridY,
        int resultX,
        int resultY,
        int inventoryX,
        int inventoryY,
        int hotbarY) {

    public static final int INVENTORY_PITCH = 18;

    public static WorkbenchLayout forTier(int tier) {
        if (tier != 9 && tier != 11 && tier != 13) {
            throw new IllegalArgumentException("Unsupported workbench tier: " + tier);
        }
        int grid = tier * 18;
        int panelWidth = 9 + grid + 9 + 18 + 9;
        int resultX = 9 + grid + 9;
        int resultY = 18 + (grid - 18) / 2;
        int inventoryY = 18 + grid + 14;
        int hotbarY = inventoryY + 54 + 4;
        int panelHeight = hotbarY + 18 + 6;
        int inventoryX = (panelWidth - 9 * 18) / 2;
        return new WorkbenchLayout(18, panelWidth, panelHeight, 9, 18,
                resultX, resultY, inventoryX, inventoryY, hotbarY);
    }

    public int slotX(int column) {
        return gridX + column * pitch;
    }

    public int slotY(int row) {
        return gridY + row * pitch;
    }
}
