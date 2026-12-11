package com.coint.blocks.crafting;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Container menu for all three Synthesis Horizon workbenches.
 *
 * <p>Slot order: result (0), grid (1 .. n*n), player main inventory, hotbar.
 * The grid is transient, exactly like a vanilla crafting table; closing the menu
 * returns its contents to the player.</p>
 */
public final class SynthesisWorkbenchMenu extends AbstractContainerMenu {
    public static final int RESULT_SLOT = 0;

    private final int tier;
    private final int gridSize;
    private final Player player;
    private final BlockPos pos;
    private final TransientCraftingContainer craftSlots;
    private final ResultContainer resultSlots = new ResultContainer();

    public SynthesisWorkbenchMenu(int windowId, Inventory inventory, int tier, BlockPos pos) {
        super(CraftingRegistry.WORKBENCH_MENU.get(), windowId);
        if (tier != 9 && tier != 11 && tier != 13) {
            throw new IllegalArgumentException("Unsupported workbench tier: " + tier);
        }
        this.tier = tier;
        this.gridSize = tier;
        this.player = inventory.player;
        this.pos = pos;
        this.craftSlots = new TransientCraftingContainer(this, gridSize, gridSize);

        WorkbenchLayout layout = WorkbenchLayout.forTier(tier);
        this.addSlot(new SynthesisResultSlot(player, craftSlots, resultSlots, 0,
                layout.resultX(), layout.resultY()));

        for (int row = 0; row < gridSize; row++) {
            for (int column = 0; column < gridSize; column++) {
                this.addSlot(new Slot(craftSlots, column + row * gridSize,
                        layout.slotX(column), layout.slotY(row)));
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, column + row * 9 + 9,
                        layout.inventoryX() + column * WorkbenchLayout.INVENTORY_PITCH,
                        layout.inventoryY() + row * WorkbenchLayout.INVENTORY_PITCH));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column,
                    layout.inventoryX() + column * WorkbenchLayout.INVENTORY_PITCH,
                    layout.hotbarY()));
        }
    }

    @Override
    public void slotsChanged(Container container) {
        if (this.player.level().isClientSide) {
            return;
        }
        updateResult();
    }

    private void updateResult() {
        Level level = this.player.level();
        CraftingRecipe best = null;
        int bestMin = -1;

        java.util.LinkedHashMap<ResourceLocation, CraftingRecipe> candidates =
                new java.util.LinkedHashMap<>();
        for (CraftingRecipe recipe : level.getRecipeManager()
                .getAllRecipesFor(CraftingRegistry.craftingType())) {
            candidates.put(recipe.getId(), recipe);
        }
        for (CraftingRecipe recipe : WorkbenchRecipeBootstrap.all()) {
            candidates.putIfAbsent(recipe.getId(), recipe);
        }

        for (CraftingRecipe recipe : candidates.values()) {
            if (recipe.matches(this.craftSlots, level)) {
                int min = minSize(recipe);
                if (min > bestMin) {
                    best = recipe;
                    bestMin = min;
                }
            }
        }

        ItemStack result = ItemStack.EMPTY;
        if (best != null) {
            result = best.assemble(this.craftSlots, level.registryAccess());
            if (!result.isItemEnabled(level.enabledFeatures())) {
                result = ItemStack.EMPTY;
            }
        }

        this.resultSlots.setRecipeUsed(best);
        this.resultSlots.setItem(0, result);
        this.setRemoteSlot(RESULT_SLOT, result);

        if (this.player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                    this.containerId, this.incrementStateId(), RESULT_SLOT, result));
        }
    }

    private static int minSize(CraftingRecipe recipe) {
        if (recipe instanceof SynthesisShapedRecipe shaped) {
            return shaped.minSize();
        }
        if (recipe instanceof SynthesisShapelessRecipe shapeless) {
            return shapeless.minSize();
        }
        return 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int gridStart = gridStart();
        int gridEnd = gridEnd();
        int inventoryStart = inventoryStart();
        int inventoryEnd = inventoryStart + 27;
        int hotbarEnd = inventoryEnd + 9;

        if (index == RESULT_SLOT) {
            if (!this.moveItemStackTo(stack, inventoryStart, hotbarEnd, true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, original);
        } else if (index >= inventoryStart && index < hotbarEnd) {
            if (!this.moveItemStackTo(stack, gridStart, gridEnd, false)) {
                if (index < inventoryEnd) {
                    if (!this.moveItemStackTo(stack, inventoryEnd, hotbarEnd, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, inventoryStart, inventoryEnd, false)) {
                    return ItemStack.EMPTY;
                }
            }
        } else if (!this.moveItemStackTo(stack, inventoryStart, hotbarEnd, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);
        if (index == RESULT_SLOT) {
            player.drop(stack, false);
        }
        return original;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != this.resultSlots && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, this.craftSlots);
    }

    @Override
    public boolean stillValid(Player player) {
        BlockState state = player.level().getBlockState(this.pos);
        return state.getBlock() instanceof SynthesisWorkbenchBlock block
                && block.tier() == this.tier
                && player.distanceToSqr(this.pos.getX() + 0.5D,
                this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D) <= 64.0D;
    }

    public int tier() {
        return tier;
    }

    public int gridSize() {
        return gridSize;
    }

    public int gridStart() {
        return 1;
    }

    public int gridEnd() {
        return 1 + gridSize * gridSize;
    }

    public int inventoryStart() {
        return gridEnd();
    }

    public boolean isGridSlot(int index) {
        return index >= gridStart() && index < gridEnd();
    }
}
