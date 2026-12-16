package com.coint.blocks.crafting.client;

import com.coint.blocks.crafting.CraftingRegistry;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingRecipe;

/**
 * EMI integration for the Synthesis Horizon workbenches.
 *
 * <p>EMI discovers this class through {@link EmiEntrypoint}; no mods.toml or
 * mod-entry change is needed. All recipes are loaded from the server recipe
 * manager, so datapack/KubeJS additions appear after a reload.</p>
 */
@EmiEntrypoint
public final class SynthesisEmiPlugin implements EmiPlugin {
    public static EmiRecipeCategory CATEGORY;

    @Override
    public void register(EmiRegistry registry) {
        if (CATEGORY == null) {
            CATEGORY = new EmiRecipeCategory(
                    new ResourceLocation("coint_blocks", "synthesis_crafting"),
                    EmiStack.of(CraftingRegistry.PHOTONIC_WORKBENCH_ITEM.get()));
        }
        registry.addCategory(CATEGORY);

        registry.addWorkstation(CATEGORY,
                EmiStack.of(CraftingRegistry.PHOTONIC_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CATEGORY,
                EmiStack.of(CraftingRegistry.SPACETIME_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CATEGORY,
                EmiStack.of(CraftingRegistry.CONTINUUM_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CATEGORY,
                EmiStack.of(CraftingRegistry.ME_PHOTONIC_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CATEGORY,
                EmiStack.of(CraftingRegistry.ME_SPACETIME_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CATEGORY,
                EmiStack.of(CraftingRegistry.ME_CONTINUUM_WORKBENCH_ITEM.get()));

        for (CraftingRecipe recipe : registry.getRecipeManager()
                .getAllRecipesFor(CraftingRegistry.craftingType())) {
            registry.addRecipe(new SynthesisEmiRecipe(recipe));
        }
    }
}
