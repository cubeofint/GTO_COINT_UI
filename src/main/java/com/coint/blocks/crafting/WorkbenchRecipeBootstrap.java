package com.coint.blocks.crafting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads the Synthesis Horizon workbench recipes directly from the jar.
 *
 * <p>Forge's data-pack layer is not exposing {@code data/coint_ui} from this
 * multi-mod jar on this pack (the server recipe manager gets zero of them), so
 * the workbench JSONs are parsed and injected into the server recipe manager at
 * startup. This also keeps the workbench usable for players.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WorkbenchRecipeBootstrap {
    public static final String[] RECIPE_FILES = {
            "recipes/photonic_workbench.json",
            "recipes/crafting/ablative_shield_tile.json",
            "recipes/crafting/chronon_oscillator.json",
            "recipes/crafting/continuum_workbench.json",
            "recipes/crafting/flux_getter_cartridge.json",
            "recipes/crafting/grain_refiner_catalyst.json",
            "recipes/crafting/handshake_protocol_wafer.json",
            "recipes/crafting/max_field_generator.json",
            "recipes/crafting/microwormhole_generator.json",
            "recipes/crafting/naked_singularity_seed.json",
            "recipes/crafting/negative_index_metamaterial.json",
            "recipes/crafting/override_key.json",
            "recipes/crafting/phase_change_cryocooler.json",
            "recipes/crafting/phase_scanner.json",
            "recipes/crafting/photonic_loom.json",
            "recipes/crafting/piezo_stepper_drive.json",
            "recipes/crafting/spacetime_compression_chamber.json",
            "recipes/crafting/spacetime_workbench.json",
            "recipes/crafting/stargate_casing.json",
            "recipes/crafting/stargate_controller.json",
            "recipes/crafting/stargate_key.json",
            "recipes/crafting/superfluid_heat_sink.json",
    };

    private static List<CraftingRecipe> cached;

    private WorkbenchRecipeBootstrap() {}

    /**
     * The workbench recipes parsed straight from the jar, independent of the
     * data-pack / recipe-sync layer. Used by the menu and by EMI so both always
     * see the same 22 recipes.
     */
    public static synchronized List<CraftingRecipe> all() {
        if (cached != null) return cached;
        List<CraftingRecipe> recipes = new ArrayList<>();
        for (String file : RECIPE_FILES) {
            try {
                JsonObject json = readJson(file);
                if (json == null) {
                    com.coint.ui.CointUiMod.LOGGER.warn("[COINT] recipe file not found in jar: {}", file);
                    continue;
                }
                ResourceLocation id = new ResourceLocation("coint_ui", idPath(file));
                Recipe<?> recipe = RecipeManager.fromJson(id, json);
                if (recipe instanceof CraftingRecipe crafting && !crafting.getIngredients().isEmpty()) {
                    recipes.add(crafting);
                }
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.error("[COINT] failed to parse workbench recipe {}", file, t);
            }
        }
        cached = recipes;
        com.coint.ui.CointUiMod.LOGGER.info("[COINT] workbench jar recipes loaded: {}", recipes.size());
        return cached;
    }

    public static String idPath(String file) {
        return file.substring("recipes/".length(), file.length() - ".json".length());
    }

    /** Reads a workbench recipe JSON straight from the jar (client or server side). */
    public static JsonObject readJson(String file) throws Exception {
        var modFile = ModList.get().getModFileById("coint_ui").getFile();
        String[] parts = file.split("/");
        String[] full = new String[parts.length + 2];
        full[0] = "data";
        full[1] = "coint_ui";
        System.arraycopy(parts, 0, full, 2, parts.length);
        Path path = modFile.findResource(full);
        if (path == null) return null;
        JsonObject json = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8))
                .getAsJsonObject();
        if (json.has("recipes") && json.getAsJsonArray("recipes").size() == 1) {
            json = json.getAsJsonArray("recipes").get(0).getAsJsonObject().getAsJsonObject("recipe");
        }
        return json;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        try {
            RecipeManager manager = server.getRecipeManager();
            List<Recipe<?>> recipes = new ArrayList<>(manager.getRecipes());
            int added = 0;
            for (String file : RECIPE_FILES) {
                try {
                    JsonObject json = readJson(file);
                    if (json == null) {
                        com.coint.ui.CointUiMod.LOGGER.warn("[COINT] recipe file not found in jar: {}", file);
                        continue;
                    }
                    String idPath = file.substring("recipes/".length(), file.length() - ".json".length());
                    ResourceLocation id = new ResourceLocation("coint_ui", idPath);
                    if (manager.byKey(id).isPresent()) continue;
                    Recipe<?> recipe = RecipeManager.fromJson(id, json);
                    recipes.add(recipe);
                    added++;
                } catch (Throwable t) {
                    com.coint.ui.CointUiMod.LOGGER.error("[COINT] failed to load workbench recipe {}", file, t);
                }
            }
            if (added > 0) {
                manager.replaceRecipes(recipes);
                com.coint.ui.CointUiMod.LOGGER.info("[COINT] injected {} workbench recipes into RecipeManager", added);
            } else {
                com.coint.ui.CointUiMod.LOGGER.info("[COINT] workbench recipes already present or none loaded");
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.error("[COINT] workbench recipe bootstrap failed", t);
        }
    }
}
