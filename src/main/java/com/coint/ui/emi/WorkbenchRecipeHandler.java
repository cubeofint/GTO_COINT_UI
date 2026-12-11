package com.coint.ui.emi;

import com.coint.blocks.crafting.SynthesisWorkbenchMenu;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI recipe transfer for the Synthesis Horizon benches.
 *
 * <p>Slot order in the menu is: result (0), crafting grid (1..n*n, row major),
 * then the player inventory and hotbar. The grid is the destination, the player
 * slots are the source.</p>
 */
public final class WorkbenchRecipeHandler implements StandardRecipeHandler<SynthesisWorkbenchMenu> {

    @Override
    public List<Slot> getInputSources(SynthesisWorkbenchMenu menu) {
        int grid = menu.gridSize();
        List<Slot> slots = new ArrayList<>();
        for (int i = 1 + grid * grid; i < menu.slots.size(); i++) {
            slots.add(menu.slots.get(i));
        }
        return slots;
    }

    @Override
    public List<Slot> getCraftingSlots(SynthesisWorkbenchMenu menu) {
        int grid = menu.gridSize();
        List<Slot> slots = new ArrayList<>(grid * grid);
        for (int i = 1; i <= grid * grid; i++) {
            slots.add(menu.slots.get(i));
        }
        return slots;
    }

    @Override
    public Slot getOutputSlot(SynthesisWorkbenchMenu menu) {
        return menu.slots.get(SynthesisWorkbenchMenu.RESULT_SLOT);
    }

    @Override
    public boolean supportsRecipe(EmiRecipe recipe) {
        return WorkbenchEmiPlugin.isWorkbenchRecipe(recipe);
    }
}
