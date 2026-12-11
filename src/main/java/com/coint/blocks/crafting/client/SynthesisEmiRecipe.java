package com.coint.blocks.crafting.client;

import com.coint.blocks.crafting.SynthesisShapedRecipe;
import com.coint.blocks.crafting.SynthesisShapelessRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.DrawableWidget;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.TooltipWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI view of one Synthesis Horizon recipe.
 *
 * <p>13x13 is drawn as a compact mini-grid (10 px per cell) with one tooltip per
 * occupied cell. The result stays a normal 18 px slot so it remains interactive.</p>
 */
public final class SynthesisEmiRecipe implements EmiRecipe {
    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int ACCENT = 0xFF62D7FF;
    private static final int INNER = 0xFF04101F;
    private static final int EDGE = 0xFF13264E;

    private final CraftingRecipe recipe;
    private final int minSize;
    private final int cell;

    public SynthesisEmiRecipe(CraftingRecipe recipe) {
        this.recipe = recipe;
        this.minSize = minSize(recipe);
        this.cell = switch (minSize) {
            case 9 -> 12;
            case 11 -> 11;
            default -> 10;
        };
    }

    private static int minSize(CraftingRecipe recipe) {
        if (recipe instanceof SynthesisShapedRecipe shaped) {
            return shaped.minSize();
        }
        if (recipe instanceof SynthesisShapelessRecipe shapeless) {
            return shapeless.minSize();
        }
        if (recipe instanceof ShapedRecipe shaped) {
            return Math.max(shaped.getWidth(), shaped.getHeight());
        }
        return 9;
    }

    private int gridPixels() {
        return minSize * cell;
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return SynthesisEmiPlugin.CATEGORY;
    }

    @Override
    public ResourceLocation getId() {
        return recipe.getId();
    }

    @Override
    public List<EmiIngredient> getInputs() {
        List<EmiIngredient> inputs = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (!ingredient.isEmpty()) {
                inputs.add(EmiIngredient.of(ingredient));
            }
        }
        return inputs;
    }

    @Override
    public List<EmiStack> getOutputs() {
        ItemStack result = recipe.getResultItem(RegistryAccess.EMPTY);
        return result.isEmpty() ? List.of() : List.of(EmiStack.of(result));
    }

    @Override
    public int getDisplayWidth() {
        return gridPixels() + 52;
    }

    @Override
    public int getDisplayHeight() {
        return gridPixels() + 22;
    }

    @Override
    public boolean supportsRecipeTree() {
        return true;
    }

    @Override
    public CraftingRecipe getBackingRecipe() {
        return recipe;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        int size = gridPixels();
        int originX = 4;
        int originY = 4;

        // Pattern coordinates: shaped recipes are centred in the min-size grid;
        // shapeless recipes fill the grid row-major.
        int patternWidth;
        int patternHeight;
        int patternX;
        int patternY;
        if (recipe instanceof ShapedRecipe shaped) {
            patternWidth = shaped.getWidth();
            patternHeight = shaped.getHeight();
            patternX = (minSize - patternWidth) / 2;
            patternY = (minSize - patternHeight) / 2;
        } else {
            patternWidth = minSize;
            patternHeight = minSize;
            patternX = 0;
            patternY = 0;
        }

        List<Ingredient> ingredients = recipe.getIngredients();
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < minSize * minSize; i++) {
            stacks.add(ItemStack.EMPTY);
        }
        for (int row = 0; row < patternHeight; row++) {
            for (int column = 0; column < patternWidth; column++) {
                int index = column + row * patternWidth;
                if (index >= ingredients.size()) continue;
                Ingredient ingredient = ingredients.get(index);
                if (ingredient.isEmpty()) continue;
                int x = patternX + column;
                int y = patternY + row;
                if (x < 0 || y < 0 || x >= minSize || y >= minSize) continue;
                ItemStack[] matching = ingredient.getItems();
                if (matching.length > 0) {
                    stacks.set(x + y * minSize, matching[0]);
                }
            }
        }

        widgets.add(new DrawableWidget(originX, originY, size, size,
                (GuiGraphics graphics, int mouseX, int mouseY, float delta) -> {
                    for (int row = 0; row < minSize; row++) {
                        for (int column = 0; column < minSize; column++) {
                            int x = column * cell;
                            int y = row * cell;
                            graphics.fill(x, y, x + cell, y + cell, INNER);
                            graphics.renderOutline(x, y, cell, cell, EDGE);

                            ItemStack stack = stacks.get(column + row * minSize);
                            if (stack.isEmpty()) continue;

                            graphics.pose().pushPose();
                            graphics.pose().translate(x, y, 0.0F);
                            graphics.pose().scale(cell / 16.0F, cell / 16.0F, 1.0F);
                            EmiStack.of(stack).render(graphics, 0, 0, delta,
                                    EmiIngredient.RENDER_ICON);
                            graphics.pose().popPose();
                        }
                    }
                }));

        for (int row = 0; row < minSize; row++) {
            for (int column = 0; column < minSize; column++) {
                ItemStack stack = stacks.get(column + row * minSize);
                if (stack.isEmpty()) continue;
                int x = originX + column * cell;
                int y = originY + row * cell;
                widgets.add(new TooltipWidget(
                        (mouseX, mouseY) -> EmiStack.of(stack).getTooltip(),
                        x, y, cell, cell));
            }
        }

        int resultX = originX + size + 14;
        int resultY = originY + size / 2 - 9;
        widgets.add(new SlotWidget(EmiStack.of(recipe.getResultItem(RegistryAccess.EMPTY)),
                resultX, resultY));
        widgets.addText(Component.literal(">"), originX + size + 2, resultY + 5, ACCENT, false);
        widgets.addText(Component.literal("Synthesis Horizon " + minSize + "x" + minSize),
                originX, originY + size + 5, MUTED, false);
    }
}
