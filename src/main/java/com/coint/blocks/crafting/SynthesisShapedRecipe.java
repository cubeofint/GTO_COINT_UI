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
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * A vanilla shaped recipe with a minimum table size.
 *
 * <p>Matching, tags, NBT and vanilla's mirrored shaped matching are inherited from
 * {@link ShapedRecipe}. The only extra rule is {@code min_size}: a recipe intended
 * for the 13x13 bench will not match in a 9x9 grid.</p>
 */
public class SynthesisShapedRecipe extends ShapedRecipe {
    private final int minSize;

    public SynthesisShapedRecipe(ResourceLocation id, String group, CraftingBookCategory category,
                                 int width, int height, NonNullList<Ingredient> ingredients,
                                 ItemStack result, boolean showNotification, int minSize) {
        super(id, group, category, width, height, ingredients, result, showNotification);
        this.minSize = minSize;
    }

    public int minSize() {
        return minSize;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CraftingRegistry.EXTREME_SHAPED_SERIALIZER.get();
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

    public static final class Serializer implements RecipeSerializer<SynthesisShapedRecipe> {
        private static final ShapedRecipe.Serializer VANILLA = new ShapedRecipe.Serializer();

        @Override
        public SynthesisShapedRecipe fromJson(ResourceLocation id, JsonObject json) {
            ShapedRecipe base = VANILLA.fromJson(id, json);
            int defaultMin = Math.max(base.getWidth(), base.getHeight());
            int minSize = Math.max(1, Math.min(13,
                    GsonHelper.getAsInt(json, "min_size", defaultMin)));
            return wrap(base, minSize);
        }

        @Override
        public SynthesisShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            ShapedRecipe base = VANILLA.fromNetwork(id, buffer);
            int minSize = buffer.readVarInt();
            return wrap(base, minSize);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, SynthesisShapedRecipe recipe) {
            VANILLA.toNetwork(buffer, recipe);
            buffer.writeVarInt(recipe.minSize());
        }

        private static SynthesisShapedRecipe wrap(ShapedRecipe base, int minSize) {
            return new SynthesisShapedRecipe(
                    base.getId(),
                    base.getGroup(),
                    base.category(),
                    base.getWidth(),
                    base.getHeight(),
                    base.getIngredients(),
                    base.getResultItem(RegistryAccess.EMPTY),
                    base.showNotification(),
                    minSize);
        }
    }
}
