package com.coint.blocks.crafting;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/** Vanilla shapeless recipe with the same {@code min_size} rule as the shaped variant. */
public class SynthesisShapelessRecipe extends ShapelessRecipe {
    private final int minSize;

    public SynthesisShapelessRecipe(ResourceLocation id, String group, CraftingBookCategory category,
                                    ItemStack result, NonNullList<Ingredient> ingredients,
                                    int minSize) {
        super(id, group, category, result, ingredients);
        this.minSize = minSize;
    }

    public int minSize() {
        return minSize;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CraftingRegistry.EXTREME_SHAPELESS_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return CraftingRegistry.craftingType();
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return grid.getWidth() >= minSize
                && grid.getHeight() >= minSize
                && super.matches(grid, level);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= minSize && height >= minSize
                && super.canCraftInDimensions(width, height);
    }

    public static final class Serializer implements RecipeSerializer<SynthesisShapelessRecipe> {
        private static final ShapelessRecipe.Serializer VANILLA = new ShapelessRecipe.Serializer();

        @Override
        public SynthesisShapelessRecipe fromJson(ResourceLocation id, JsonObject json) {
            ShapelessRecipe base = VANILLA.fromJson(id, json);
            int minSize = Math.max(1, Math.min(13,
                    GsonHelper.getAsInt(json, "min_size", 1)));
            return wrap(base, minSize);
        }

        @Override
        public SynthesisShapelessRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            ShapelessRecipe base = VANILLA.fromNetwork(id, buffer);
            int minSize = buffer.readVarInt();
            return wrap(base, minSize);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, SynthesisShapelessRecipe recipe) {
            VANILLA.toNetwork(buffer, recipe);
            buffer.writeVarInt(recipe.minSize());
        }

        private static SynthesisShapelessRecipe wrap(ShapelessRecipe base, int minSize) {
            return new SynthesisShapelessRecipe(
                    base.getId(),
                    base.getGroup(),
                    base.category(),
                    base.getResultItem(RegistryAccess.EMPTY),
                    base.getIngredients(),
                    minSize);
        }
    }
}
