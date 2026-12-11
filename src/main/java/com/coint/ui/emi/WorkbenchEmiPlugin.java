package com.coint.ui.emi;

import com.coint.blocks.crafting.CraftingRegistry;
import com.coint.blocks.crafting.SynthesisShapedRecipe;
import com.coint.blocks.crafting.SynthesisShapelessRecipe;
import com.coint.blocks.crafting.WorkbenchRecipeBootstrap;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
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
 * EMI pages for the three Synthesis Horizon workbenches.
 *
 * <p>The recipes use {@code coint_blocks:extreme_crafting}, which EMI does not
 * know by default. Each table size gets its own category and workstation, so
 * the 9x9 casing, 11x11 controller and 13x13 key show up on the right bench.</p>
 */
@EmiEntrypoint
public final class WorkbenchEmiPlugin implements EmiPlugin {
    static {
        com.coint.ui.CointUiMod.LOGGER.info("[COINT] WorkbenchEmiPlugin loaded");
    }

    private static final ResourceLocation PHOTONIC_ID =
            new ResourceLocation(CraftingRegistry.MOD_ID, "photonic_workbench");
    private static final ResourceLocation SPACETIME_ID =
            new ResourceLocation(CraftingRegistry.MOD_ID, "spacetime_workbench");
    private static final ResourceLocation CONTINUUM_ID =
            new ResourceLocation(CraftingRegistry.MOD_ID, "continuum_workbench");

    private static final EmiRecipeCategory PHOTONIC = new EmiRecipeCategory(
            PHOTONIC_ID, EmiStack.of(CraftingRegistry.PHOTONIC_WORKBENCH_ITEM.get()));
    private static final EmiRecipeCategory SPACETIME = new EmiRecipeCategory(
            SPACETIME_ID, EmiStack.of(CraftingRegistry.SPACETIME_WORKBENCH_ITEM.get()));
    private static final EmiRecipeCategory CONTINUUM = new EmiRecipeCategory(
            CONTINUUM_ID, EmiStack.of(CraftingRegistry.CONTINUUM_WORKBENCH_ITEM.get()));

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(PHOTONIC);
        registry.addCategory(SPACETIME);
        registry.addCategory(CONTINUUM);
        registry.addWorkstation(PHOTONIC, EmiStack.of(CraftingRegistry.PHOTONIC_WORKBENCH_ITEM.get()));
        registry.addWorkstation(SPACETIME, EmiStack.of(CraftingRegistry.SPACETIME_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CONTINUUM, EmiStack.of(CraftingRegistry.CONTINUUM_WORKBENCH_ITEM.get()));
        registry.addRecipeHandler(CraftingRegistry.WORKBENCH_MENU.get(), new WorkbenchRecipeHandler());

        var manager = registry.getRecipeManager();
        var type = CraftingRegistry.craftingType();
        java.util.LinkedHashMap<ResourceLocation, CraftingRecipe> collected = new java.util.LinkedHashMap<>();
        for (CraftingRecipe recipe : manager.getAllRecipesFor(type)) {
            collected.put(recipe.getId(), recipe);
        }
        for (CraftingRecipe recipe : WorkbenchRecipeBootstrap.all()) {
            collected.putIfAbsent(recipe.getId(), recipe);
        }
        var recipes = new ArrayList<>(collected.values());
        long named = manager.getRecipes().stream()
                .filter(r -> "coint_ui".equals(r.getId().getNamespace())).count();
        boolean workbenchRecipe = manager.byKey(
                new ResourceLocation("coint_ui", "photonic_workbench")).isPresent();
        int serverCount = -1;
        var server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            serverCount = server.getRecipeManager().getAllRecipesFor(type).size();
        }
        com.coint.ui.CointUiMod.LOGGER.info(
                "[COINT] workbench recipes type={} id={} count={} serverCount={} cointUi={} workbenchRecipe={} allRecipes={}",
                type, CraftingRegistry.EXTREME_CRAFTING.getId(), recipes.size(),
                serverCount, named, workbenchRecipe, manager.getRecipes().size());
        for (CraftingRecipe recipe : recipes) {
            int min = minSize(recipe);
            EmiRecipeCategory category = switch (min) {
                case 9 -> PHOTONIC;
                case 11 -> SPACETIME;
                case 13 -> CONTINUUM;
                default -> null;
            };
            if (category != null) {
                registry.addRecipe(new WorkbenchEmiRecipe(recipe, category, min));
            }
        }
    }

    /** True when the page belongs to one of the three Synthesis Horizon benches. */
    public static boolean isWorkbenchRecipe(EmiRecipe recipe) {
        ResourceLocation id = recipe.getCategory().getId();
        return id.equals(PHOTONIC_ID) || id.equals(SPACETIME_ID) || id.equals(CONTINUUM_ID);
    }

    private static int minSize(CraftingRecipe recipe) {        if (recipe instanceof SynthesisShapedRecipe shaped) return shaped.minSize();
        if (recipe instanceof SynthesisShapelessRecipe shapeless) return shapeless.minSize();
        return -1;
    }

    private static final class WorkbenchEmiRecipe implements EmiRecipe {
        private final CraftingRecipe recipe;
        private final EmiRecipeCategory category;
        private final int minSize;
        private final List<EmiIngredient> inputs = new ArrayList<>();
        private final List<EmiIngredient> transfer;
        private final List<Slot> slots = new ArrayList<>();
        private final EmiStack output;
        private final int gridW;
        private final int gridH;
        private final int displayW;
        private final int displayH;

        private WorkbenchEmiRecipe(CraftingRecipe recipe, EmiRecipeCategory category, int minSize) {
            this.recipe = recipe;
            this.category = category;
            this.minSize = minSize;
            ItemStack result = recipe.getResultItem(RegistryAccess.EMPTY);
            this.output = EmiStack.of(result);

            int cols = 0;
            int rows = 0;
            if (recipe instanceof ShapedRecipe shaped) {
                int width = shaped.getWidth();
                int height = shaped.getHeight();
                List<Ingredient> ingredients = shaped.getIngredients();
                int minX = width;
                int minY = height;
                int maxX = -1;
                int maxY = -1;
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        if (!ingredients.get(x + y * width).isEmpty()) {
                            minX = Math.min(minX, x);
                            minY = Math.min(minY, y);
                            maxX = Math.max(maxX, x);
                            maxY = Math.max(maxY, y);
                        }
                    }
                }
                if (maxX < 0) {
                    minX = 0;
                    minY = 0;
                    maxX = 0;
                    maxY = 0;
                }
                cols = maxX - minX + 1;
                rows = maxY - minY + 1;
                // Full bench grid in row-major order: EMI's "fill recipe" maps
                // getInputs() 1:1 onto the crafting slots.
                this.transfer = new ArrayList<>(java.util.Collections.nCopies(
                        Math.max(1, minSize * minSize), EmiStack.EMPTY));
                for (int y = minY; y <= maxY; y++) {
                    for (int x = minX; x <= maxX; x++) {
                        Ingredient ingredient = ingredients.get(x + y * width);
                        if (!ingredient.isEmpty()) {
                            EmiIngredient emi = EmiIngredient.of(ingredient);
                            inputs.add(emi);
                            int dx = x - minX;
                            int dy = y - minY;
                            slots.add(new Slot(emi, dx, dy));
                            int gridIndex = dy * minSize + dx;
                            if (gridIndex >= 0 && gridIndex < transfer.size()) {
                                transfer.set(gridIndex, emi);
                            }
                        }
                    }
                }
            } else {
                this.transfer = new ArrayList<>(java.util.Collections.nCopies(
                        Math.max(1, minSize * minSize), EmiStack.EMPTY));
                int index = 0;
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (!ingredient.isEmpty()) {
                        EmiIngredient emi = EmiIngredient.of(ingredient);
                        inputs.add(emi);
                        slots.add(new Slot(emi, index % 5, index / 5));
                        if (index < transfer.size()) transfer.set(index, emi);
                        index++;
                    }
                }
                cols = Math.min(5, Math.max(1, slots.size()));
                rows = Math.max(1, (slots.size() + 4) / 5);
            }

            this.gridW = Math.max(1, cols);
            this.gridH = Math.max(1, rows);
            this.displayW = 30 + gridW * 18 + 28 + 18;
            this.displayH = 14 + gridH * 18 + 4;
        }

        @Override
        public EmiRecipeCategory getCategory() {
            return category;
        }

        @Override
        public ResourceLocation getId() {
            return recipe.getId();
        }

        @Override
        public List<EmiIngredient> getInputs() {
            return transfer;
        }

        @Override
        public List<EmiStack> getOutputs() {
            return List.of(output);
        }

        @Override
        public int getDisplayWidth() {
            return displayW;
        }

        @Override
        public int getDisplayHeight() {
            return displayH;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addText(Component.literal(minSize + "x" + minSize), 0, 0, 0xFFFFFF, false);
            int x0 = 2;
            int y0 = 14;
            for (Slot slot : slots) {
                widgets.addSlot(slot.ingredient, x0 + slot.x * 18, y0 + slot.y * 18)
                        .recipeContext(this);
            }
            int arrowX = x0 + gridW * 18 + 6;
            int arrowY = y0 + (gridH * 18) / 2 - 8;
            widgets.addFillingArrow(arrowX, arrowY, 20);
            widgets.addSlot(output, arrowX + 24, arrowY)
                    .recipeContext(this)
                    .large(true);
        }

        private record Slot(EmiIngredient ingredient, int x, int y) {}
    }
}


