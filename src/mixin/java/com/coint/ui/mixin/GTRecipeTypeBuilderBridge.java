package com.coint.ui.mixin;

import com.gregtechceu.gtceu.api.recipe.GTRecipeBuilder;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import org.spongepowered.asm.mixin.Mixin;

/**
 * CointCoreGTO's custom recipe loader looks for {@code builder(String, Object...)}
 * on the recipe type. GTCEu 26.7.3 names that method {@code recipeBuilder}, so
 * custom JSON recipes would fail with NoSuchMethodException. This bridge keeps
 * the CointCore loader working without touching CointCoreGTO itself.
 */
@Mixin(value = GTRecipeType.class, remap = false)
public abstract class GTRecipeTypeBuilderBridge {

    public GTRecipeBuilder builder(String id, Object... args) {
        return ((GTRecipeType) (Object) this).recipeBuilder(id, args);
    }
}
