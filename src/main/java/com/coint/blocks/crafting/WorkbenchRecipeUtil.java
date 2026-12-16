package com.coint.blocks.crafting;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shared lookup helpers for the Synthesis Horizon workbench recipe family. */
public final class WorkbenchRecipeUtil {
    private WorkbenchRecipeUtil() {}

    public static int minSize(CraftingRecipe recipe) {
        if (recipe instanceof SynthesisShapedRecipe shaped) return shaped.minSize();
        if (recipe instanceof SynthesisShapelessRecipe shapeless) return shapeless.minSize();
        return 0;
    }

    public static @Nullable CraftingRecipe find(@Nullable Level level, ResourceLocation id) {
        if (level != null) {
            var opt = level.getRecipeManager().byKey(id);
            if (opt.isPresent() && opt.get() instanceof CraftingRecipe crafting
                    && crafting.getType() == CraftingRegistry.craftingType()) {
                return crafting;
            }
        }
        for (CraftingRecipe recipe : WorkbenchRecipeBootstrap.all()) {
            if (recipe.getId().equals(id)) return recipe;
        }
        return null;
    }

    /** Every workbench recipe currently known on this side (recipe manager + config/jar). */
    public static List<CraftingRecipe> all(@Nullable Level level) {
        Map<ResourceLocation, CraftingRecipe> recipes = new LinkedHashMap<>();
        if (level != null) {
            for (CraftingRecipe recipe : level.getRecipeManager()
                    .getAllRecipesFor(CraftingRegistry.craftingType())) {
                recipes.put(recipe.getId(), recipe);
            }
        }
        for (CraftingRecipe recipe : WorkbenchRecipeBootstrap.all()) {
            recipes.putIfAbsent(recipe.getId(), recipe);
        }
        return new ArrayList<>(recipes.values());
    }

    /** Finds the workbench recipe whose result matches the sample stack. */
    public static @Nullable CraftingRecipe findByOutput(@Nullable Level level, ItemStack sample) {
        if (sample == null || sample.isEmpty()) return null;
        for (CraftingRecipe recipe : all(level)) {
            if (minSize(recipe) != 9 && minSize(recipe) != 11 && minSize(recipe) != 13) continue;
            ItemStack output = recipe.getResultItem(RegistryAccess.EMPTY);
            if (!output.isEmpty() && ItemStack.isSameItemSameTags(sample, output)) {
                return recipe;
            }
        }
        return null;
    }
}
