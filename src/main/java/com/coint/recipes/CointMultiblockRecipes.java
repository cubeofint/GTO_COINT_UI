package com.coint.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.ItemIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.GTRecipeBuilder;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runtime GT recipe loader for the COINT multiblocks.
 *
 * <p>Sources (config wins over jar):</p>
 * <ul>
 *     <li>{@code config/coint_ui/multiblock_recipes/**.json}</li>
 *     <li>jar: {@code coint_recipes/gt_recipes/*.json}</li>
 * </ul>
 *
 * <p>Each file is either a single recipe object or {@code {"recipes":[...]}}.
 * Recipes are rebuilt on {@link #reload()}; previously added ids are removed from
 * GT's recipe database first, so the editor can iterate without restarting.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CointMultiblockRecipes {
    private static final List<ResourceLocation> LOADED = new ArrayList<>();
    private static final Map<ResourceLocation, com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition> APPLIED =
            new LinkedHashMap<>();
    private static final Map<ResourceLocation, GTRecipeType> APPLIED_TYPES = new LinkedHashMap<>();
    private static final List<String> ERRORS = new ArrayList<>();
    private static int debugSamples;
    /** True once GTOCore baked the search index; runtime re-registration would be invisible to machines. */
    private static volatile boolean baked;
    private static final String[] JAR_FILES = {"expansion.json", "stargate.json"};

    private CointMultiblockRecipes() {}

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("multiblock_recipes");
    }

    /** Diagnostic that survives Forge dropping early INFO logs from the data-gen phase. */
    private static void debug(String message) {
        try {
            Path path = FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("recipe_debug.txt");
            Files.createDirectories(path.getParent());
            Files.writeString(path,
                    "[" + java.time.LocalDateTime.now() + "] " + message + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // diagnostics must never break recipe loading
        }
    }

    /** Called by the coremod right after {@code RecipeBuilder.finish()}. */
    public static void markBaked() {
        baked = true;
        debug("markBaked before restore: baked=true registered=" + countRegistered()
                + " types=" + count(CointRecipeTypes.PHOTONIC_WEAVING) + "/"
                + count(CointRecipeTypes.SPACETIME_COMPRESSION) + "/"
                + count(CointRecipeTypes.STARGATE_ASSEMBLY));
        // finish() rebuilds the per-type maps from its own staging list and drops the
        // definitions an addon registered. ServerAboutToStartEvent never fires on a pure
        // client, so restore here as well - otherwise a client connected to a dedicated
        // server keeps empty maps and EMI shows no recipes.
        reapplyToTypeMaps();
        try {
            logType("photonic_weaving", CointRecipeTypes.PHOTONIC_WEAVING);
            logType("spacetime_compression", CointRecipeTypes.SPACETIME_COMPRESSION);
            logType("stargate_assembly", CointRecipeTypes.STARGATE_ASSEMBLY);
            for (var entry : new java.util.LinkedHashMap<String, com.gregtechceu.gtceu.api.machine.MachineDefinition>() {{
                put("loom", CointRecipeMachines.photonicLoom());
                put("chamber", CointRecipeMachines.spacetimeCompressionChamber());
                put("foundry", CointRecipeMachines.stargateFoundry());
            }}.entrySet()) {
                var def = entry.getValue();
                if (def == null) continue;
                com.coint.ui.CointUiMod.LOGGER.info(
                        "[COINT] machine {} recipeTypes={}", entry.getKey(),
                        java.util.Arrays.toString(def.getRecipeTypes()));
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] machine recipe type probe failed: {}", t.toString());
        }
    }

    /** Human-readable dump of what the live recipe maps actually contain. */
    public static List<String> dbReport() {
        List<String> lines = new ArrayList<>();
        record TypeEntry(String name, GTRecipeType type) {}
        List<TypeEntry> types = List.of(
                new TypeEntry("photonic_weaving", CointRecipeTypes.PHOTONIC_WEAVING),
                new TypeEntry("spacetime_compression", CointRecipeTypes.SPACETIME_COMPRESSION),
                new TypeEntry("stargate_assembly", CointRecipeTypes.STARGATE_ASSEMBLY));
        for (TypeEntry entry : types) {
            GTRecipeType type = entry.type();
            lines.add("COINT db " + entry.name() + "=" + (type == null ? "null" : type.recipes.size()));
            if (type == null) continue;
            int shown = 0;
            for (var def : type.recipes.values()) {
                if (shown++ >= 5) {
                    lines.add("  ...");
                    break;
                }
                lines.add("  " + def.id + " in=" + def.itemInputs.size()
                        + " fin=" + def.fluidInputs.size()
                        + " out=" + def.itemOutputs.size()
                        + " dur=" + def.duration + " reg=" + def.registered);
            }
        }
        return lines;
    }

    /** Human-readable live state for {@code /coint recipe types}. */
    public static List<String> typeReport() {
        List<String> lines = new ArrayList<>();
        lines.add("COINT recipe types:");
        lines.add("  photonic_weaving=" + count(CointRecipeTypes.PHOTONIC_WEAVING)
                + " spacetime_compression=" + count(CointRecipeTypes.SPACETIME_COMPRESSION)
                + " stargate_assembly=" + count(CointRecipeTypes.STARGATE_ASSEMBLY));
        lines.add("  baked=" + baked + " global=" + countGlobal()
                + " registered=" + countRegistered());
        try {
            var defs = new java.util.LinkedHashMap<String, com.gregtechceu.gtceu.api.machine.MachineDefinition>();
            defs.put("loom", CointRecipeMachines.photonicLoom());
            defs.put("chamber", CointRecipeMachines.spacetimeCompressionChamber());
            defs.put("foundry", CointRecipeMachines.stargateFoundry());
            for (var entry : defs.entrySet()) {
                var def = entry.getValue();
                if (def == null) {
                    lines.add("  machine " + entry.getKey() + " = null");
                    continue;
                }
                StringBuilder types = new StringBuilder();
                for (var type : def.getRecipeTypes()) {
                    if (types.length() > 0) types.append(", ");
                    types.append(type == null ? "null" : String.valueOf(type));
                }
                lines.add("  machine " + entry.getKey() + " recipeTypes=[" + types + "]");
            }
        } catch (Throwable t) {
            lines.add("  machine probe failed: " + t);
        }
        return lines;
    }

    private static final java.lang.reflect.Method INIT_DB = findInitDb();

    private static java.lang.reflect.Method findInitDb() {
        try {
            var method = com.gregtechceu.gtceu.api.recipe.GTRecipeType.class.getDeclaredMethod("initDB");
            method.setAccessible(true);
            return method;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Rebuilds the cached RecipeDB from the current recipe map. GTOCore builds it during
     * finish() while our definitions are absent, and invalidating it makes GT rebuild later
     * from a map that GTOCore may have cleared again - both end with an empty database and
     * machines idling on a placeholder. Build it explicitly after our restore instead.
     */
    private static void rebuildSearchDb(String name, GTRecipeType type) {
        if (type == null) return;
        if (INIT_DB == null) return;
        try {
            INIT_DB.invoke(type);
            debug("search db rebuilt: " + name + " recipes=" + type.recipes.size());
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] search db rebuild failed for {}: {}", name, t.toString());
        }
    }

    private static void rebuildAllSearchDbs() {
        rebuildSearchDb("photonic_weaving", CointRecipeTypes.PHOTONIC_WEAVING);
        rebuildSearchDb("spacetime_compression", CointRecipeTypes.SPACETIME_COMPRESSION);
        rebuildSearchDb("stargate_assembly", CointRecipeTypes.STARGATE_ASSEMBLY);
    }

    /**
     * GTOCore rebuilds the per-type recipe maps inside finish(), dropping definitions
     * that were saved too late. Put them back and clear the cached search DB so the
     * machine-side search re-indexes from the map on first use.
     */
    public static void reapplyToTypeMaps() {
        try {
            int restored = 0;
            for (var entry : APPLIED.entrySet()) {
                var type = APPLIED_TYPES.get(entry.getKey());
                var definition = entry.getValue();
                if (type == null || definition == null) continue;
                var stored = definition;
                if (!definition.registered) {
                    // finish() never processed this definition, so it is marked as
                    // not registered and the search DB ignores it. Rebuild a copy
                    // flagged as registered.
                    stored = registeredCopy(definition);
                }
                if (!type.recipes.containsKey(entry.getKey())) {
                    type.recipes.put(entry.getKey(), stored);
                    restored++;
                } else if (!type.recipes.get(entry.getKey()).registered) {
                    // The entry is present but invisible to the search index; swap it
                    // for the registered copy without touching the recipe contents.
                    type.recipes.put(entry.getKey(), stored);
                    restored++;
                }
            }
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] post-bake restore: {} definition(s) re-added, "
                            + "photonic_weaving={} spacetime_compression={} stargate_assembly={} global={}",
                    restored,
                    count(CointRecipeTypes.PHOTONIC_WEAVING),
                    count(CointRecipeTypes.SPACETIME_COMPRESSION),
                    count(CointRecipeTypes.STARGATE_ASSEMBLY),
                    countGlobal());
            debug("post-bake restore: restored=" + restored
                    + " registered=" + countRegistered());
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] post-bake restore failed: {}", t.toString());
        }
    }

    private static com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition registeredCopy(
            com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition source) {
        try {
            return new com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition(
                    true,
                    source.recipeType,
                    source.recipeCategory,
                    source.id,
                    source.itemInputs,
                    source.itemOutputs,
                    source.fluidInputs,
                    source.fluidOutputs,
                    java.util.Arrays.asList(source.conditions),
                    java.util.Arrays.asList(source.recipeExtensions),
                    java.util.Arrays.asList(source.tickRecipeExtensions),
                    source.data,
                    source.chanceFunction,
                    source.eut,
                    source.tier,
                    source.duration,
                    source.priority);
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] cannot mark {} as registered: {}", source.id, t.toString());
            return source;
        }
    }

    private static int countGlobal() {
        try {
            return com.gtolib.api.recipe.RecipeBuilder.values().size();
        } catch (Throwable t) {
            return -1;
        }
    }

    private static int countRegistered() {
        int registered = 0;
        for (var definition : APPLIED.values()) {
            if (definition != null && definition.registered) registered++;
        }
        return registered;
    }

    private static int count(com.gregtechceu.gtceu.api.recipe.GTRecipeType type) {
        return type == null ? -1 : type.recipes.size();
    }

    private static void logType(String name, com.gregtechceu.gtceu.api.recipe.GTRecipeType type) {
        if (type == null) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] recipe type {} is null", name);
            return;
        }
        com.coint.ui.CointUiMod.LOGGER.info(
                "[COINT] recipe type {} has {} recipe(s)", name, type.recipes.size());
    }

    public static boolean isBaked() {
        return baked;
    }

    /** Re-applies the definitions and reports the resulting per-type counts. */
    public static void restoreAndReport(String where) {
        reapplyToTypeMaps();
        // Build the search DB once the maps hold every definition again. Doing it earlier
        // (right after finish) bakes an index without our recipes; invalidating the cache
        // makes GT rebuild it later from a map GTOCore may already have cleared.
        rebuildAllSearchDbs();
        com.coint.ui.CointUiMod.LOGGER.info(
                "[COINT] recipe maps after {}: photonic_weaving={} spacetime_compression={} "
                        + "stargate_assembly={}",
                where,
                count(CointRecipeTypes.PHOTONIC_WEAVING),
                count(CointRecipeTypes.SPACETIME_COMPRESSION),
                count(CointRecipeTypes.STARGATE_ASSEMBLY));
    }

    public static List<String> errors() {
        return List.copyOf(ERRORS);
    }

    public static List<ResourceLocation> loadedIds() {
        return List.copyOf(LOADED);
    }

    /** Raw recipe JSONs after merging jar + config overrides, keyed by recipe id. */
    public static synchronized Map<ResourceLocation, JsonObject> entries() {
        Map<ResourceLocation, JsonObject> merged = new LinkedHashMap<>();
        for (String file : JAR_FILES) {
            try {
                JsonObject root = readJar(file);
                if (root != null) collect(root, merged);
            } catch (Throwable t) {
                ERRORS.add("jar " + file + ": " + t.getMessage());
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
                        JsonObject root = JsonParser.parseString(
                                Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                        collect(root, merged);
                    } catch (Throwable t) {
                        ERRORS.add(relative + ": " + t.getMessage());
                    }
                }
            } catch (Throwable t) {
                ERRORS.add("config: " + t.getMessage());
            }
        }
        return merged;
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        // The coremod hook loads the recipes inside Data#commonInit, before the bake, on
        // every side. This is only a fallback when that hook did not run.
        event.enqueueWork(() -> {
            if (LOADED.isEmpty()) {
                reload();
            }
            reapplyToTypeMaps();
        });
    }

    /** A pure client never fires ServerAboutToStart, so finish the DB here. */
    @SubscribeEvent
    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            reapplyToTypeMaps();
            rebuildAllSearchDbs();
        });
    }

    /**
     * Rebuilds GT's per-type search index after a hot reload. If this fails the
     * recipes are still in the map (EMI shows them), but machines need a restart.
     */
    public static void refreshIndex() {
        if (baked) {
            com.coint.ui.CointUiMod.LOGGER.info(
                    "[COINT] recipe JSON updated; restart the game to apply machine recipes");
            return;
        }
        try {
            com.gtolib.api.recipe.RecipeBuilder.finish();
            baked = true;
            com.coint.ui.CointUiMod.LOGGER.info("[COINT] GT recipe index rebuilt");
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] GT recipe index rebuild failed (restart required): {}", t.toString());
        }
    }

    /** Rebuilds every recipe from the current JSON sources. */
    public static synchronized int reload() {
        debug("reload start: baked=" + baked + " applied=" + APPLIED.size());
        ERRORS.clear();
        if (baked) {
            // The GT search index is immutable after startup: machines only see recipes
            // that were registered before RecipeBuilder.finish(). Keep the already baked
            // recipes untouched so a reload cannot break working machines.
            int count = entries().size();
            com.coint.ui.CointUiMod.LOGGER.info(
                    "[COINT] multiblock recipe JSON refreshed ({} entries). "
                            + "Machine recipe changes need a restart: the GT search index "
                            + "is baked once at startup.", count);
            return count;
        }
        for (ResourceLocation id : LOADED) {
            try {
                com.gtolib.api.recipe.RecipeBuilder.remove(id);
            } catch (Throwable ignored) {
                // recipe was never registered
            }
        }
        LOADED.clear();
        APPLIED.clear();
        APPLIED_TYPES.clear();

        int added = 0;
        for (Map.Entry<ResourceLocation, JsonObject> entry : entries().entrySet()) {
            try {
                if (register(entry.getKey(), entry.getValue())) added++;
            } catch (Throwable t) {
                ERRORS.add(entry.getKey() + ": " + t.getMessage());
            }
        }
        com.coint.ui.CointUiMod.LOGGER.warn(
                "[COINT] multiblock recipes loaded: {} ({} error(s), global={}, registered={})",
                added, ERRORS.size(), countGlobal(), countRegistered());
        debug("reload done: added=" + added + " errors=" + ERRORS.size()
                + " global=" + countGlobal() + " registered=" + countRegistered());
        for (String error : ERRORS) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] recipe error: {}", error);
        }
        return added;
    }

    private static boolean register(ResourceLocation id, JsonObject json) {
        if (json.has("enabled") && !json.get("enabled").getAsBoolean()) return false;
        String typeName = json.get("type").getAsString();
        GTRecipeType type = type(typeName);
        if (type == null) throw new IllegalArgumentException("unknown recipe type " + typeName);

        int duration = json.has("duration") ? json.get("duration").getAsInt() : 100;
        long eut = json.has("eut") ? json.get("eut").getAsLong() : 0L;

        // Same pipeline CointCoreGTO uses: build through the addon builder returned by
        // type.builder(...), then attach into the recipe map and the category map.
        com.gtolib.api.recipe.RecipeBuilder builder = null;
        try {
            if (type instanceof com.gtolib.api.recipe.RecipeType recipeType) {
                builder = recipeType.builder(id.getPath(), new Object[0]);
                if (builder != null) {
                    builder.duration(duration);
                    builder.EUt(eut);
                }
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] builder unavailable for {}: {}",
                    id, t.toString());
            builder = null;
        }

        List<Content<ItemIngredient>> itemInputs = new ArrayList<>();
        List<Content<ItemIngredient>> itemOutputs = new ArrayList<>();
        List<Content<FluidIngredient>> fluidInputs = new ArrayList<>();
        List<Content<FluidIngredient>> fluidOutputs = new ArrayList<>();
        int parsedItemInputs = 0;
        int parsedFluidInputs = 0;

        for (JsonObject input : objects(json, "item_inputs")) {
            int count = input.has("count") ? input.get("count").getAsInt() : 1;
            boolean notConsumable = input.has("not_consumable")
                    && input.get("not_consumable").getAsBoolean();
            Ingredient ingredient = null;
            ItemStack stack = null;
            if (input.has("tag")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM,
                        new ResourceLocation(input.get("tag").getAsString()));
                ingredient = Ingredient.of(tag);
            } else if (input.has("item")) {
                stack = item(input.get("item").getAsString(), count);
                ingredient = Ingredient.of(stack);
            }
            if (ingredient == null) continue;
            parsedItemInputs++;
            itemInputs.add(new Content<>(
                    stack != null ? ItemIngredient.of(stack) : ItemIngredient.of(ingredient, count),
                    notConsumable ? 0 : Content.MAX_CHANCE, 0));
            if (builder != null) {
                try {
                    if (notConsumable) builder.notConsumable(ingredient);
                    else builder.inputItems(ingredient, count);
                } catch (Throwable ignored) {
                    builder = null;
                }
            }
        }

        for (JsonObject output : objects(json, "item_outputs")) {
            int count = output.has("count") ? output.get("count").getAsInt() : 1;
            ItemStack stack = item(output.get("item").getAsString(), count);
            int chance = output.has("chance") ? output.get("chance").getAsInt() : Content.MAX_CHANCE;
            itemOutputs.add(new Content<>(ItemIngredient.of(stack), chance, 0));
            if (builder != null) {
                try {
                    if (output.has("chance")) builder.chancedOutput(stack, count, chance);
                    else builder.outputItems(stack);
                } catch (Throwable ignored) {
                    builder = null;
                }
            }
        }

        for (JsonObject input : objects(json, "fluid_inputs")) {
            int amount = input.has("amount") ? input.get("amount").getAsInt() : 1000;
            FluidStack stack = fluid(input.get("fluid").getAsString(), amount);
            parsedFluidInputs++;
            fluidInputs.add(new Content<>(FluidIngredient.of(stack), Content.MAX_CHANCE, 0));
            if (builder != null) {
                try {
                    builder.inputFluids(stack);
                } catch (Throwable ignored) {
                    builder = null;
                }
            }
        }

        for (JsonObject output : objects(json, "fluid_outputs")) {
            int amount = output.has("amount") ? output.get("amount").getAsInt() : 1000;
            FluidStack stack = fluid(output.get("fluid").getAsString(), amount);
            fluidOutputs.add(new Content<>(FluidIngredient.of(stack), Content.MAX_CHANCE, 0));
            if (builder != null) {
                try {
                    builder.outputFluids(stack);
                } catch (Throwable ignored) {
                    builder = null;
                }
            }
        }

        GTRecipeDefinition definition = null;
        if (builder != null) {
            try {
                GTRecipeDefinition built = builder.build(true);
                if (built != null && built.duration == duration
                        && built.itemInputs.size() == parsedItemInputs
                        && built.fluidInputs.size() == parsedFluidInputs) {
                    definition = built;
                } else if (built != null) {
                    debug("builder returned a placeholder for " + id
                            + " (dur=" + built.duration + " in=" + built.itemInputs.size()
                            + "), building directly");
                }
            } catch (Throwable t) {
                debug("builder failed for " + id + ": " + t);
            }
        }
        if (definition == null) {
            // Direct construction: GTOCore's builder sometimes returns a gtceu:dummy
            // placeholder with duration 100 and no contents.
            definition = new GTRecipeDefinition(
                    true, type, type.getCategory(), id,
                    itemInputs, itemOutputs, fluidInputs, fluidOutputs,
                    java.util.List.of(), java.util.List.of(), java.util.List.of(),
                    new com.gto.datasynclib.datasream.DataComponentMap(),
                    com.gregtechceu.gtceu.api.recipe.content.ChanceBoostFunction.NONE,
                    eut, 0, duration, 0);
        }

        type.recipes.remove(id);
        type.recipes.put(id, definition);
        // Machines resolve recipes through the per-category map, not only through
        // type.recipes; CointCoreGTO registers its own recipes the same way.
        try {
            type.addToMainCategory(definition);
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] addToMainCategory failed for {}: {}",
                    id, t.toString());
        }
        APPLIED.put(id, definition);
        APPLIED_TYPES.put(id, type);
        LOADED.add(id);
        if (debugSamples < 4) {
            debugSamples++;
            debug("def " + id + " in=" + definition.itemInputs.size()
                    + " fin=" + definition.fluidInputs.size()
                    + " out=" + definition.itemOutputs.size()
                    + " dur=" + definition.duration
                    + " eut=" + definition.eut
                    + " type=" + definition.recipeType);
        }
        return true;
    }

    private static GTRecipeType type(String name) {
        ResourceLocation id = new ResourceLocation(name);
        if (id.getNamespace().equals("coint_recipes")) {
            switch (id.getPath()) {
                case "photonic_weaving":
                    return CointRecipeTypes.PHOTONIC_WEAVING;
                case "spacetime_compression":
                    return CointRecipeTypes.SPACETIME_COMPRESSION;
                case "stargate_assembly":
                    return CointRecipeTypes.STARGATE_ASSEMBLY;
                default:
                    break;
            }
        }
        return GTRegistries.RECIPE_TYPES.get(id);
    }

    private static ItemStack item(String id, int count) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (item == null || item == Items.AIR) {
            throw new IllegalArgumentException("unknown item " + id);
        }
        return new ItemStack(item, count);
    }

    private static FluidStack fluid(String id, int amount) {
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(new ResourceLocation(id));
        if (fluid == null || fluid == Fluids.EMPTY) {
            throw new IllegalArgumentException("unknown fluid " + id);
        }
        return new FluidStack(fluid, amount);
    }

    private static List<JsonObject> objects(JsonObject json, String key) {
        List<JsonObject> list = new ArrayList<>();
        if (!json.has(key)) return list;
        JsonArray array = json.getAsJsonArray(key);
        for (JsonElement element : array) {
            if (element.isJsonObject()) list.add(element.getAsJsonObject());
        }
        return list;
    }

    private static void collect(JsonObject root, Map<ResourceLocation, JsonObject> out) {
        if (root.has("recipes")) {
            for (JsonElement element : root.getAsJsonArray("recipes")) {
                if (!element.isJsonObject()) continue;
                JsonObject recipe = element.getAsJsonObject();
                if (!recipe.has("id")) continue;
                out.put(new ResourceLocation(recipe.get("id").getAsString()), recipe);
            }
        } else if (root.has("id")) {
            out.put(new ResourceLocation(root.get("id").getAsString()), root);
        }
    }

    private static JsonObject readJar(String file) throws Exception {
        var modFile = ModList.get().getModFileById("coint_ui").getFile();
        Path path = modFile.findResource("coint_recipes", "gt_recipes", file);
        if (path == null) return null;
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** Serializes the editor state into the on-disk single-recipe format. */
    public static void write(ResourceLocation id, JsonObject recipe) throws Exception {
        JsonObject copy = recipe.deepCopy();
        copy.addProperty("id", id.toString());
        Path dir = configDir();
        Files.createDirectories(dir);
        Path target = dir.resolve(id.getPath().replace('/', java.io.File.separatorChar) + ".json");
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        Files.writeString(target, new com.google.gson.GsonBuilder()
                .setPrettyPrinting().create().toJson(copy), StandardCharsets.UTF_8);
    }

    public static void delete(ResourceLocation id) throws Exception {
        Path dir = configDir();
        if (!Files.isDirectory(dir)) return;
        Files.deleteIfExists(dir.resolve(id.getPath().replace('/', java.io.File.separatorChar) + ".json"));
    }
}
