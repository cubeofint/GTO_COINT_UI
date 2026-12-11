package com.coint.blocks.crafting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Workbench recipe source of truth.
 *
 * <p>Recipes are compiled from two layers, in order of priority:</p>
 * <ol>
 *     <li>{@code config/coint_ui/recipes/*.json} — editable without rebuilding the mod;</li>
 *     <li>the JSON files shipped inside the jar under {@code data/coint_ui/recipes/}.</li>
 * </ol>
 *
 * <p>The same list feeds the workbench menu, EMI and the visual editor, so a
 * reload is enough to see a change (no resource/data-pack reload required).</p>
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

    /** Folder with user-editable recipe overrides. */
    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("recipes");
    }

    public static synchronized void reload() {
        cached = null;
    }

    /**
     * All workbench recipes: config overrides first, then jar entries.
     */
    public static synchronized List<CraftingRecipe> all() {
        if (cached != null) return cached;
        Map<ResourceLocation, CraftingRecipe> recipes = new LinkedHashMap<>();

        for (String file : RECIPE_FILES) {
            try {
                JsonObject json = readJarJson(file);
                if (json == null) {
                    com.coint.ui.CointUiMod.LOGGER.warn("[COINT] recipe file not found in jar: {}", file);
                    continue;
                }
                ResourceLocation id = new ResourceLocation("coint_ui", idPath(file));
                parse(id, json).ifPresent(recipe -> recipes.put(id, recipe));
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.error("[COINT] failed to parse workbench recipe {}", file, t);
            }
        }

        Path dir = configDir();
        if (Files.isDirectory(dir)) {
            try (var stream = Files.walk(dir)) {
                for (Path path : stream.sorted().toList()) {
                    if (!Files.isRegularFile(path)) continue;
                    String relative = dir.relativize(path).toString().replace('\\', '/');
                    if (!relative.endsWith(".json")) continue;
                    try {
                        ResourceLocation id = new ResourceLocation(
                                "coint_ui", relative.substring(0, relative.length() - ".json".length()));
                        JsonObject json = JsonParser.parseString(
                                Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                        parse(id, json).ifPresent(recipe -> recipes.put(id, recipe));
                    } catch (Throwable t) {
                        com.coint.ui.CointUiMod.LOGGER.error(
                                "[COINT] failed to read recipe override {}", relative, t);
                    }
                }
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.error("[COINT] failed to list recipe overrides", t);
            }
        }

        cached = new ArrayList<>(recipes.values());
        com.coint.ui.CointUiMod.LOGGER.info("[COINT] workbench recipes loaded: {}", cached.size());
        return cached;
    }

    private static java.util.Optional<CraftingRecipe> parse(ResourceLocation id, JsonObject json) {
        if (json.has("recipes") && json.getAsJsonArray("recipes").size() == 1) {
            json = json.getAsJsonArray("recipes").get(0).getAsJsonObject()
                    .getAsJsonObject("recipe");
        }
        Recipe<?> recipe = RecipeManager.fromJson(id, json);
        if (recipe instanceof CraftingRecipe crafting && !crafting.getIngredients().isEmpty()) {
            return java.util.Optional.of(crafting);
        }
        return java.util.Optional.empty();
    }

    public static String idPath(String file) {
        return file.substring("recipes/".length(), file.length() - ".json".length());
    }

    /** Ids of every recipe currently visible to the workbench (jar + config). */
    public static synchronized List<ResourceLocation> ids() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (CraftingRecipe recipe : all()) ids.add(recipe.getId());
        return ids;
    }

    /**
     * Writes (or overwrites) a config override.
     *
     * @param id     recipe path without namespace, e.g. {@code crafting/my_item}
     * @param grid   row-major grid, length = tier * tier
     * @param tier   bench tier (min_size)
     * @param result output stack
     * @param count  output count
     */
    public static synchronized boolean save(String id, List<ItemStack> grid, int tier,
                                            ItemStack result, int count) throws Exception {
        if (result.isEmpty()) throw new IllegalArgumentException("empty result");
        if (grid.size() != tier * tier) throw new IllegalArgumentException("grid size mismatch");

        Map<String, Character> keys = new LinkedHashMap<>();
        char next = 'A';
        StringBuilder patternRow = new StringBuilder();
        List<String> pattern = new ArrayList<>();

        for (int y = 0; y < tier; y++) {
            patternRow.setLength(0);
            for (int x = 0; x < tier; x++) {
                ItemStack stack = grid.get(y * tier + x);
                if (stack.isEmpty()) {
                    patternRow.append(' ');
                    continue;
                }
                ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (itemId == null) throw new IllegalArgumentException("unregistered item");
                String key = itemId.toString();
                Character symbol = keys.get(key);
                if (symbol == null) {
                    if (next > 'Z') throw new IllegalArgumentException("more than 26 distinct items");
                    symbol = next++;
                    keys.put(key, symbol);
                }
                patternRow.append(symbol);
            }
            pattern.add(patternRow.toString());
        }

        JsonObject json = new JsonObject();
        json.addProperty("type", "coint_blocks:extreme_shaped");
        json.addProperty("min_size", tier);
        var patternArray = new com.google.gson.JsonArray();
        for (String row : pattern) patternArray.add(row);
        json.add("pattern", patternArray);

        JsonObject keyObject = new JsonObject();
        for (var entry : keys.entrySet()) {
            JsonObject item = new JsonObject();
            item.addProperty("item", entry.getKey());
            keyObject.add(entry.getValue().toString(), item);
        }
        json.add("key", keyObject);

        JsonObject resultObject = new JsonObject();
        resultObject.addProperty("item", BuiltInRegistries.ITEM.getKey(result.getItem()).toString());
        resultObject.addProperty("count", Math.max(1, count));
        json.add("result", resultObject);

        Path dir = configDir();
        Files.createDirectories(dir);
        Path target = dir.resolve(id.replace('/', java.io.File.separatorChar) + ".json");
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        Files.writeString(target,
                new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(json),
                StandardCharsets.UTF_8);
        reload();
        return true;
    }

    public static synchronized boolean delete(String id) throws Exception {
        Path dir = configDir();
        if (!Files.isDirectory(dir)) return false;
        boolean removed = Files.deleteIfExists(
                dir.resolve(id.replace('/', java.io.File.separatorChar) + ".json"));
        reload();
        return removed;
    }

    /** Reads a shipped recipe JSON straight from the jar (client or server side). */
    public static JsonObject readJarJson(String file) throws Exception {
        var modFile = ModList.get().getModFileById("coint_ui").getFile();
        String[] parts = file.split("/");
        String[] full = new String[parts.length + 2];
        full[0] = "data";
        full[1] = "coint_ui";
        System.arraycopy(parts, 0, full, 2, parts.length);
        Path path = modFile.findResource(full);
        if (path == null) return null;
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** Inject the jar + config recipes into the server recipe manager (vanilla tables). */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        applyToServer(event.getServer());
    }

    /** Re-applies the current recipe list to a running server (after a reload/save). */
    public static void applyToServer(MinecraftServer server) {
        try {
            RecipeManager manager = server.getRecipeManager();
            List<Recipe<?>> recipes = new ArrayList<>(manager.getRecipes());
            int added = 0;
            for (CraftingRecipe recipe : all()) {
                if (manager.byKey(recipe.getId()).isPresent()) continue;
                recipes.add(recipe);
                added++;
            }
            if (added > 0) {
                manager.replaceRecipes(recipes);
                com.coint.ui.CointUiMod.LOGGER.info(
                        "[COINT] injected {} workbench recipes into RecipeManager", added);
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.error("[COINT] workbench recipe bootstrap failed", t);
        }
    }
}
