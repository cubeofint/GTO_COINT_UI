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
        registry.addWorkstation(PHOTONIC, EmiStack.of(CraftingRegistry.ME_PHOTONIC_WORKBENCH_ITEM.get()));
        registry.addWorkstation(SPACETIME, EmiStack.of(CraftingRegistry.ME_SPACETIME_WORKBENCH_ITEM.get()));
        registry.addWorkstation(CONTINUUM, EmiStack.of(CraftingRegistry.ME_CONTINUUM_WORKBENCH_ITEM.get()));
        registry.addRecipeHandler(CraftingRegistry.WORKBENCH_MENU.get(), new WorkbenchRecipeHandler());
        registerStargatePreview(registry);
        registerTradeMachinePreview(registry);
        registerWorkbenchTableRecipe(registry);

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

    /**
     * Registers the Stargate multiblock page directly. GT's own EMI sweep is not
     * reliable for a machine registered from a coremod hook, so we add the same
     * GT recipe ourselves and record what the registry looked like at this point.
     */
    private static void registerStargatePreview(EmiRegistry registry) {
        try {
            var gate = com.coint.blocks.stargate.StargateRegistration.gate();
            if (gate == null) {
                com.coint.blocks.stargate.StargateRegistration.debug("emi stargate: gate null");
                return;
            }
            boolean inValues = com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES
                    .values().contains(gate);
            int shapes = gate.getMatchingShapes().size();
            // This plugin is appended last to EMI's plugin list (EmiAgnosPluginsMixin), so the
            // GTCEu / GTOCore generated Stargate preview pages are already registered. Remove
            // every existing Stargate multiblock page so only our custom 3D-toggle page remains.
            var gateItem = gate.asItem();
            registry.removeRecipes(recipe -> {
                if (recipe == null) return false;
                try {
                    if (recipe instanceof com.coint.blocks.stargate.client.StargateEmiRecipe) {
                        return true;
                    }
                    var id = recipe.getId();
                    if (id != null && "coint_recipes".equals(id.getNamespace())
                            && id.getPath().contains("stargate")) {
                        return true;
                    }
                    for (var stack : recipe.getOutputs()) {
                        if (stack != null && stack.getItemStack().getItem() == gateItem) {
                            return true;
                        }
                    }
                } catch (Throwable ignored) {
                    // foreign recipe implementation: leave it alone
                }
                return false;
            });
            registry.addRecipe(new com.coint.blocks.stargate.client.StargateEmiRecipe());
            com.coint.blocks.stargate.StargateRegistration.debug(
                    "emi stargate added inValues=" + inValues + " shapes=" + shapes);
        } catch (Throwable t) {
            com.coint.blocks.stargate.StargateRegistration.debug("emi stargate failed: " + t);
        }
    }

    /**
     * GT-style multiblock info page for the arrival terminal: a rotatable 3D preview with a
     * 3D-model/blocks toggle (default: model) and layer stepping to see how to place blocks.
     */
    private static void registerTradeMachinePreview(EmiRegistry registry) {
        try {
            registry.addRecipe(new com.coint.economy.trade.client.TradeMachineEmiRecipe());
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] trade machine EMI preview failed", t);
        }
    }

    /**
     * The 9x9 bench itself is crafted on a vanilla crafting table, and its recipe
     * lives in our jar (the data-pack layer does not expose it to the client), so
     * EMI never saw it. Register the vanilla-style page explicitly.
     */
    private static void registerWorkbenchTableRecipe(EmiRegistry registry) {
        try {
            var id = new ResourceLocation("coint_ui", "photonic_workbench");
            if (registry.getRecipeManager().byKey(id).isPresent()) return;
            for (CraftingRecipe recipe : WorkbenchRecipeBootstrap.all()) {
                if (!id.equals(recipe.getId())) continue;
                if (recipe instanceof ShapedRecipe shaped) {
                    registry.addRecipe(new dev.emi.emi.recipe.EmiShapedRecipe(shaped));
                }
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] workbench table recipe page failed", t);
        }
    }

    /** Opens the EMI recipe page for the matching workbench tier (9/11/13). */
    public static void openCategoryForTier(int tier) {
        EmiRecipeCategory cat = switch (tier) {
            case 9 -> PHOTONIC;
            case 11 -> SPACETIME;
            case 13 -> CONTINUUM;
            default -> null;
        };
        if (cat != null) {
            dev.emi.emi.api.EmiApi.displayRecipeCategory(cat);
        }
    }

    /** True when the page belongs to one of the three Synthesis Horizon benches. */
    public static boolean isWorkbenchRecipe(EmiRecipe recipe) {        ResourceLocation id = recipe.getCategory().getId();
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
        private final List<EmiIngredient> inputs;
        private final EmiStack output;

        private static final int CELL = 18;
        private static final int LABEL_H = 12;

        private WorkbenchEmiRecipe(CraftingRecipe recipe, EmiRecipeCategory category, int minSize) {
            this.recipe = recipe;
            this.category = category;
            this.minSize = Math.max(1, minSize);
            this.output = EmiStack.of(recipe.getResultItem(RegistryAccess.EMPTY));

            int grid = this.minSize;
            List<EmiIngredient> cells = new ArrayList<>(
                    java.util.Collections.nCopies(grid * grid, EmiStack.EMPTY));

            if (recipe instanceof ShapedRecipe shaped) {
                int width = shaped.getWidth();
                int height = shaped.getHeight();
                List<Ingredient> ingredients = shaped.getIngredients();
                // Keep the JSON pattern position, centred inside the real bench grid.
                int offsetX = Math.max(0, (grid - width) / 2);
                int offsetY = Math.max(0, (grid - height) / 2);
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        Ingredient ingredient = ingredients.get(x + y * width);
                        if (ingredient.isEmpty()) continue;
                        int gx = offsetX + x;
                        int gy = offsetY + y;
                        if (gx >= grid || gy >= grid) continue;
                        cells.set(gy * grid + gx, EmiIngredient.of(ingredient));
                    }
                }
            } else {
                int index = 0;
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (ingredient.isEmpty()) continue;
                    if (index >= cells.size()) break;
                    cells.set(index++, EmiIngredient.of(ingredient));
                }
            }

            this.inputs = cells;
        }

        /**
         * Grid edge in EMI pixels. Large benches (11x11, 13x13) used to ask for a 214/250 px
         * tall page while EMI only gives the recipe ~187 px (and less on small windows or high
         * GUI scale), so the grid spilled out of the page. Scale the grid down just enough to
         * fit the space EMI actually offers on this window.
         */
        private int gridPx() {
            int grid = minSize;
            int nominal = grid * CELL;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            int guiW = 480;
            int guiH = 270;
            try {
                if (mc.getWindow() != null) {
                    guiW = Math.max(320, mc.getWindow().getGuiScaledWidth());
                    guiH = Math.max(240, mc.getWindow().getGuiScaledHeight());
                }
            } catch (Throwable ignored) {
                // window not ready: fall back to a conservative small-screen layout
            }
            int bgH = Math.min(dev.emi.emi.config.EmiConfig.maximumRecipeScreenHeight,
                    guiH - 52 - dev.emi.emi.config.EmiConfig.verticalMargin);
            int usableH = bgH - 46;
            if (dev.emi.emi.config.EmiConfig.workstationLocation
                    == dev.emi.emi.config.SidebarSide.BOTTOM) {
                usableH -= 23;
            }
            int maxGridH = Math.max(52, usableH - LABEL_H - 2);
            int maxGridW = Math.max(52, guiW - 88);
            return Math.max(1, Math.min(nominal, Math.min(maxGridH, maxGridW)));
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
            return inputs;
        }

        @Override
        public List<EmiStack> getOutputs() {
            return List.of(output);
        }

        @Override
        public int getDisplayWidth() {
            return gridPx() + 56;
        }

        @Override
        public int getDisplayHeight() {
            return LABEL_H + gridPx() + 2;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int grid = minSize;
            int gridPx = gridPx();
            float scale = gridPx / (float) (grid * CELL);
            widgets.addText(Component.literal(grid + "x" + grid), 0, 0, 0xFFFFFF, false);
            int y0 = LABEL_H;
            List<dev.emi.emi.api.widget.SlotWidget> cells = new ArrayList<>(grid * grid);
            for (int i = 0; i < grid * grid; i++) {
                cells.add(new dev.emi.emi.api.widget.SlotWidget(
                        i < inputs.size() ? inputs.get(i) : EmiStack.EMPTY,
                        (i % grid) * CELL, (i / grid) * CELL).recipeContext(this));
            }
            widgets.add(new ScaledGridWidget(0, y0, gridPx, gridPx, grid, scale, cells, this));
            int arrowX = gridPx + 4;
            int arrowY = y0 + gridPx / 2 - 9;
            // Static vanilla-style arrow (addFillingArrow animates, crafting pages do not).
            widgets.addTexture(dev.emi.emi.api.render.EmiTexture.EMPTY_ARROW, arrowX, arrowY);
            widgets.addSlot(output, arrowX + 25, arrowY + 1)
                    .recipeContext(this)
                    .large(true);
        }
    }

    /**
     * A scaled 9x9..13x13 grid: draws ordinary EMI slot widgets under a scaled pose and forwards
     * tooltips/clicks to the cell under the mouse in design coordinates.
     */
    private static final class ScaledGridWidget extends dev.emi.emi.api.widget.SlotWidget {
        private static final int CELL = 18;
        private final int gx;
        private final int gy;
        private final int gw;
        private final int gh;
        private final int grid;
        private final float scale;
        private final List<dev.emi.emi.api.widget.SlotWidget> cells;
        private final EmiRecipe owner;
        private int hovered = -1;

        private ScaledGridWidget(int x, int y, int w, int h, int grid, float scale,
                                 List<dev.emi.emi.api.widget.SlotWidget> cells, EmiRecipe owner) {
            super(EmiStack.EMPTY, x, y);
            this.gx = x;
            this.gy = y;
            this.gw = w;
            this.gh = h;
            this.grid = grid;
            this.scale = scale;
            this.cells = cells;
            this.owner = owner;
        }

        @Override
        public dev.emi.emi.api.widget.Bounds getBounds() {
            return new dev.emi.emi.api.widget.Bounds(gx, gy, gw, gh);
        }

        private int cellAt(int mouseX, int mouseY) {
            double lx = (mouseX - gx) / scale;
            double ly = (mouseY - gy) / scale;
            if (lx < 0 || ly < 0) return -1;
            int col = (int) (lx / CELL);
            int row = (int) (ly / CELL);
            if (col < 0 || row < 0 || col >= grid || row >= grid) return -1;
            return row * grid + col;
        }

        @Override
        public void m_88315_(net.minecraft.client.gui.GuiGraphics draw, int mouseX, int mouseY,
                            float delta) {
            int idx = cellAt(mouseX, mouseY);
            hovered = idx >= 0 && !cells.get(idx).getStack().isEmpty() ? idx : -1;
            int dmx = (int) Math.floor((mouseX - gx) / scale);
            int dmy = (int) Math.floor((mouseY - gy) / scale);
            draw.pose().pushPose();
            draw.pose().translate((float) gx, (float) gy, 0F);
            draw.pose().scale(scale, scale, 1F);
            for (dev.emi.emi.api.widget.SlotWidget cell : cells) {
                cell.m_88315_(draw, dmx, dmy, delta);
            }
            draw.pose().popPose();
        }

        @Override
        public List<net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent>
                getTooltip(int mouseX, int mouseY) {
            int idx = cellAt(mouseX, mouseY);
            if (idx < 0) return List.of();
            int dmx = (int) Math.floor((mouseX - gx) / scale);
            int dmy = (int) Math.floor((mouseY - gy) / scale);
            return cells.get(idx).getTooltip(dmx, dmy);
        }

        @Override
        public EmiIngredient getStack() {
            if (hovered < 0 || hovered >= cells.size()) return EmiStack.EMPTY;
            return cells.get(hovered).getStack();
        }

        @Override
        public EmiRecipe getRecipe() {
            return owner;
        }

        @Override
        public boolean mouseClicked(int mouseX, int mouseY, int button) {
            int idx = cellAt(mouseX, mouseY);
            if (idx < 0 || cells.get(idx).getStack().isEmpty()) return false;
            int dmx = (int) Math.floor((mouseX - gx) / scale);
            int dmy = (int) Math.floor((mouseY - gy) / scale);
            return cells.get(idx).mouseClicked(dmx, dmy, button);
        }
    }
}
