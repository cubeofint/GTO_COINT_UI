package com.coint.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.ItemIngredient;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.extension.RecipeExtension;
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
    private static final String[] JAR_FILES = {"expansion.json", "stargate.json", "infusion.json"};

    private CointMultiblockRecipes() {}

    /** Editor config files live in CointCoreGTO's recipe tree so its loader and ours agree. */
    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get().resolve("cointcoregto")
                .resolve("gto_recipes").resolve("editor").resolve("cointcoregto");
    }

    private static Path ccgtDir() {
        return FMLPaths.CONFIGDIR.get().resolve("cointcoregto").resolve("gto_recipes");
    }

    private static Path legacyDir() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("multiblock_recipes");
    }

    private static boolean ccgtLoaded() {
        try {
            return ModList.get().isLoaded("cointcoregto");
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Ids that CointCoreGTO's GtoCustomRecipeLoader will register itself: it walks every
     * {@code .json} under {@code config/cointcoregto/gto_recipes} (including the editor folder).
     * Registering them here as well is what doubled the recipes in EMI.
     */
    private static java.util.Set<ResourceLocation> ccgtOwnedIds() {
        java.util.Set<ResourceLocation> ids = new java.util.HashSet<>();
        if (!ccgtLoaded()) return ids;
        Path dir = ccgtDir();
        if (!Files.isDirectory(dir)) return ids;
        try (var stream = Files.walk(dir)) {
            for (Path path : stream.filter(Files::isRegularFile).sorted().toList()) {
                if (!path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
                    continue;
                }
                try {
                    JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
                    if (parsed.isJsonObject()) collectIds(parsed.getAsJsonObject(), ids);
                } catch (Throwable ignored) {
                    // a broken file is CointCoreGTO's problem, not ours
                }
            }
        } catch (Throwable ignored) {
            // no directory access: register everything ourselves
        }
        return ids;
    }

    /**
     * CointCoreGTO's loader walks every {@code .json} under {@code config/cointcoregto/gto_recipes}
     * recursively. Copies of our own recipes (the pack's {@code expansion.json}/{@code stargate.json}
     * and our editor files) would be registered a second time by it, so rename those files to
     * {@code *.json.coint_off}: its loader ignores them, ours still reads them.
     */
    private static void neutralizeCcgtCopies() {
        Path dir = ccgtDir();
        if (!Files.isDirectory(dir)) return;
        try (var stream = Files.walk(dir)) {
            for (Path path : stream.filter(Files::isRegularFile).sorted().toList()) {
                String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                if (!name.endsWith(".json")) continue;
                try {
                    JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
                    if (!parsed.isJsonObject()) continue;
                    java.util.List<String> ids = new ArrayList<>();
                    collectIdStrings(parsed.getAsJsonObject(), ids);
                    if (ids.isEmpty()) continue;
                    boolean allOurs = true;
                    for (String raw : ids) {
                        ResourceLocation rl = ResourceLocation.tryParse(raw);
                        if (rl == null || !"coint_recipes".equals(rl.getNamespace())) {
                            allOurs = false;
                            break;
                        }
                    }
                    if (!allOurs) continue;
                    Path target = path.resolveSibling(path.getFileName().toString() + ".coint_off");
                    Files.move(path, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    debug("neutralized CointCoreGTO copy: " + dir.relativize(path));
                } catch (Throwable ignored) {
                    // foreign/broken file: leave it to CointCoreGTO
                }
            }
        } catch (Throwable ignored) {
            // no directory access: nothing to neutralize
        }
    }

    private static void collectIdStrings(JsonObject root, java.util.List<String> out) {
        if (root.has("recipes") && root.get("recipes").isJsonArray()) {
            for (JsonElement element : root.getAsJsonArray("recipes")) {
                if (!element.isJsonObject()) continue;
                JsonObject recipe = element.getAsJsonObject();
                if (recipe.has("id")) out.add(recipe.get("id").getAsString());
            }
        } else if (root.has("id")) {
            out.add(root.get("id").getAsString());
        }
    }

    private static void collectIds(JsonObject root, java.util.Set<ResourceLocation> out) {
        if (root.has("recipes") && root.get("recipes").isJsonArray()) {
            for (JsonElement element : root.getAsJsonArray("recipes")) {
                if (!element.isJsonObject()) continue;
                JsonObject recipe = element.getAsJsonObject();
                if (recipe.has("id")) addId(out, recipe.get("id").getAsString());
            }
        } else if (root.has("id")) {
            addId(out, root.get("id").getAsString());
        }
    }

    private static void addId(java.util.Set<ResourceLocation> out, String raw) {
        try {
            out.add(new ResourceLocation(raw));
        } catch (Throwable ignored) {
            // malformed id: ignore
        }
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
        captureIngredientMaps();
        debug("markBaked before restore: baked=true registered=" + countRegistered()
                + " types=" + count(CointRecipeTypes.PHOTONIC_WEAVING) + "/"
                + count(CointRecipeTypes.SPACETIME_COMPRESSION) + "/"
                + count(CointRecipeTypes.STARGATE_ASSEMBLY) + "/"
                + count(CointRecipeTypes.INFUSION));
        // finish() rebuilds the per-type maps from its own staging list and drops the
        // definitions an addon registered. ServerAboutToStartEvent never fires on a pure
        // client, so restore here as well - otherwise a client connected to a dedicated
        // server keeps empty maps and EMI shows no recipes.
        reapplyToTypeMaps();
        try {
            logType("photonic_weaving", CointRecipeTypes.PHOTONIC_WEAVING);
            logType("spacetime_compression", CointRecipeTypes.SPACETIME_COMPRESSION);
            logType("stargate_assembly", CointRecipeTypes.STARGATE_ASSEMBLY);
            logType("infusion", CointRecipeTypes.INFUSION);
            for (var entry : new java.util.LinkedHashMap<String, com.gregtechceu.gtceu.api.machine.MachineDefinition>() {{
                put("loom", CointRecipeMachines.photonicLoom());
                put("chamber", CointRecipeMachines.spacetimeCompressionChamber());
                put("foundry", CointRecipeMachines.stargateFoundry());
                put("infusion", CointRecipeMachines.infusionChamber());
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
                new TypeEntry("stargate_assembly", CointRecipeTypes.STARGATE_ASSEMBLY),
                new TypeEntry("infusion", CointRecipeTypes.INFUSION));
        for (TypeEntry entry : types) {
            GTRecipeType type = entry.type();
            lines.add("COINT db " + entry.name() + "=" + (type == null ? "null" : type.recipes.size()));
            if (type == null) continue;
            lines.addAll(categoryReport(type));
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<String> categoryReport(GTRecipeType type) {
        List<String> out = new ArrayList<>();
        try {
            Object map = type.getClass().getMethod("getCategoryMap").invoke(type);
            Object categories = type.getCategories();
            if (map == null || !(categories instanceof Iterable<?> iterable)) return out;
            for (Object category : iterable) {
                Object raw = null;
                try {
                    raw = map.getClass().getMethod("get", Object.class).invoke(map, category);
                } catch (NoSuchMethodException noGet) {
                    raw = map.getClass().getMethod("getOrDefault", Object.class, Object.class)
                            .invoke(map, category, null);
                }
                if (!(raw instanceof java.util.Set set)) continue;
                List<String> sample = new ArrayList<>();
                for (Object def : set) {
                    if (def instanceof GTRecipeDefinition definition && sample.size() < 4) {
                        sample.add(String.valueOf(definition.id));
                    }
                }
                out.add("  cat " + category + " size=" + set.size() + " sample=" + sample);
            }
        } catch (Throwable t) {
            out.add("  category report failed: " + t);
        }
        return out;
    }

    private static int periodicTick;
    private static int retryTick;

    /** Cheap safety net: if something rewrites the category maps later, collapse duplicates again. */
    public static void periodicDedupe() {
        if (!baked) return;
        if ((++retryTick % 20) == 0 && (dbRetryPending || !APPLIED.isEmpty())) {
            int restored = ensureAppliedInMaps();
            if (restored > 0) {
                com.coint.ui.CointUiMod.LOGGER.warn(
                        "[COINT] periodic restore: {} definition(s) re-added after a late map wipe",
                        restored);
            }
            if (isDedicatedServer()) {
                if (restored > 0) {
                    injectSerialDb(CointRecipeTypes.PHOTONIC_WEAVING);
                    injectSerialDb(CointRecipeTypes.SPACETIME_COMPRESSION);
                    injectSerialDb(CointRecipeTypes.STARGATE_ASSEMBLY);
                    injectSerialDb(CointRecipeTypes.INFUSION);
                }
            } else if (restored > 0 || dbRetryPending) {
                rebuildAllSearchDbs();
            }
        }
        if (++periodicTick < 100) return;
        periodicTick = 0;
        dedupeCategories(CointRecipeTypes.PHOTONIC_WEAVING);
        dedupeCategories(CointRecipeTypes.SPACETIME_COMPRESSION);
        dedupeCategories(CointRecipeTypes.STARGATE_ASSEMBLY);
        dedupeCategories(CointRecipeTypes.INFUSION);
        for (var type : new java.util.LinkedHashSet<>(APPLIED_TYPES.values())) {
            dedupeCategories(type);
        }
    }

    /** Puts our definitions back into the type maps if GTOCore wiped them after our restore. */
    private static int ensureAppliedInMaps() {
        int restored = 0;
        try {
            for (var entry : APPLIED.entrySet()) {
                var type = APPLIED_TYPES.get(entry.getKey());
                var definition = entry.getValue();
                if (type == null || definition == null) continue;
                GTRecipeDefinition stored = definition.registered
                        ? definition : registeredCopy(definition);
                if (type.recipes.get(entry.getKey()) != stored) {
                    type.recipes.put(entry.getKey(), stored);
                    ensureInCategory(type, stored);
                    restored++;
                }
            }
        } catch (Throwable t) {
            debug("ensureAppliedInMaps failed: " + t);
        }
        return restored;
    }

    /** Human-readable live state for {@code /coint recipe types}. */
    public static List<String> typeReport() {
        List<String> lines = new ArrayList<>();
        lines.add("COINT recipe types:");
        lines.add("  photonic_weaving=" + count(CointRecipeTypes.PHOTONIC_WEAVING)
                + " spacetime_compression=" + count(CointRecipeTypes.SPACETIME_COMPRESSION)
                + " stargate_assembly=" + count(CointRecipeTypes.STARGATE_ASSEMBLY)
                + " infusion=" + count(CointRecipeTypes.INFUSION));
        lines.add("  baked=" + baked + " global=" + countGlobal()
                + " registered=" + countRegistered());
        try {
            var defs = new java.util.LinkedHashMap<String, com.gregtechceu.gtceu.api.machine.MachineDefinition>();
            defs.put("loom", CointRecipeMachines.photonicLoom());
            defs.put("chamber", CointRecipeMachines.spacetimeCompressionChamber());
            defs.put("foundry", CointRecipeMachines.stargateFoundry());
            defs.put("infusion", CointRecipeMachines.infusionChamber());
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
    private static long lastDbErrorAt;
    private static String lastDbError = "";

    private static void rebuildSearchDb(String name, GTRecipeType type) {
        if (type == null) return;
        if (INIT_DB == null) {
            dbRetryPending = true;
            return;
        }
        try {
            INIT_DB.invoke(type);
            dbRetryPending = false;
            lastDbError = "";
            debug("search db rebuilt: " + name + " recipes=" + type.recipes.size());
            return;
        } catch (Throwable first) {
            // On dedicated servers MapIngredient's static maps can still be null at this point
            // (the client inits them through EMI). Allocate them and try once more.
            if (ensureIngredientMaps()) {
                try {
                    INIT_DB.invoke(type);
                    dbRetryPending = false;
                    lastDbError = "";
                    debug("search db rebuilt after map init: " + name
                            + " recipes=" + type.recipes.size());
                    com.coint.ui.CointUiMod.LOGGER.warn(
                            "[COINT] search db rebuilt for {} ({} recipes) after initializing GTO search maps",
                            name, type.recipes.size());
                    return;
                } catch (Throwable second) {
                    first = second;
                }
            }
            Throwable cause = first instanceof java.lang.reflect.InvocationTargetException ite
                    && ite.getCause() != null ? ite.getCause() : first;
            dbRetryPending = true;
            String message = cause.toString();
            long now = System.currentTimeMillis();
            if (!message.equals(lastDbError) || now - lastDbErrorAt > 30_000L) {
                lastDbError = message;
                lastDbErrorAt = now;
                com.coint.ui.CointUiMod.LOGGER.warn(
                        "[COINT] search db rebuild failed for {}: {} (will retry)",
                        name, message);
            }
        }
    }

    private static Object savedIngredientBuilder;
    private static Object savedCountMap;

    /** Called during finish(): GTO's MapIngredient caches are still alive here. */
    private static void captureIngredientMaps() {
        try {
            Class<?> ingredient = Class.forName("com.gtolib.api.recipe.lookup.MapIngredient");
            Object builder = ingredient.getField("INGREDIENT_BUILDER").get(null);
            Object count = ingredient.getField("COUNT_MAP").get(null);
            if (builder != null) savedIngredientBuilder = builder;
            if (count != null) savedCountMap = count;
        } catch (Throwable t) {
            debug("captureIngredientMaps failed: " + t);
        }
    }

    private static boolean ensureIngredientMaps() {
        try {
            Class<?> ingredient = Class.forName("com.gtolib.api.recipe.lookup.MapIngredient");
            boolean changed = false;
            java.lang.reflect.Field builderField = ingredient.getField("INGREDIENT_BUILDER");
            if (builderField.get(null) == null) {
                if (savedIngredientBuilder != null) {
                    builderField.set(null, savedIngredientBuilder);
                    changed = true;
                } else {
                    Class<?> mapClass = Class.forName(
                            "it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap");
                    builderField.set(null, mapClass.getDeclaredConstructor().newInstance());
                    changed = true;
                }
            }
            java.lang.reflect.Field countField = ingredient.getField("COUNT_MAP");
            if (countField.get(null) == null) {
                if (savedCountMap != null) {
                    countField.set(null, savedCountMap);
                    changed = true;
                } else {
                    Class<?> countClass = Class.forName(
                            "it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap");
                    countField.set(null, countClass.getDeclaredConstructor().newInstance());
                    changed = true;
                }
            }
            return changed;
        } catch (Throwable t) {
            debug("ensureIngredientMaps failed: " + t);
            return false;
        }
    }

    /**
     * Dedicated-server fallback: hand the machine a plain GT RecipeDB whose serialRecipes list
     * holds our definitions. {@code RecipeDB.search} iterates that list with the same predicate
     * when no branch index is built, so recipe matching works without MapIngredient at all.
     */
    private static boolean injectSerialDb(GTRecipeType type) {
        if (type == null || type.recipes.isEmpty()) return false;
        try {
            Class<?> dbClass = Class.forName("com.gregtechceu.gtceu.api.recipe.RecipeDB");
            Object db = dbClass.getDeclaredConstructor().newInstance();
            java.lang.reflect.Field serial = null;
            for (Class<?> c = dbClass; c != null && serial == null; c = c.getSuperclass()) {
                try {
                    serial = c.getDeclaredField("serialRecipes");
                } catch (NoSuchFieldException ignored) {
                    // keep walking up
                }
            }
            if (serial == null) {
                debug("injectSerialDb: serialRecipes field not found");
                return false;
            }
            serial.setAccessible(true);
            serial.set(db, new ArrayList<>(type.recipes.values()));
            java.lang.reflect.Field dbField = GTRecipeType.class.getDeclaredField("db");
            dbField.setAccessible(true);
            dbField.set(type, db);
            debug("injectSerialDb: " + type + " serial=" + type.recipes.size());
            return true;
        } catch (Throwable t) {
            debug("injectSerialDb failed for " + type + ": " + t);
            return false;
        }
    }

    private static boolean isDedicatedServer() {
        try {
            return net.minecraftforge.fml.loading.FMLEnvironment.dist
                    == net.minecraftforge.api.distmarker.Dist.DEDICATED_SERVER;
        } catch (Throwable t) {
            return false;
        }
    }

    private static volatile boolean dbRetryPending;

    private static void rebuildAllSearchDbs() {
        dbRetryPending = false;
        rebuildSearchDb("photonic_weaving", CointRecipeTypes.PHOTONIC_WEAVING);
        rebuildSearchDb("spacetime_compression", CointRecipeTypes.SPACETIME_COMPRESSION);
        rebuildSearchDb("stargate_assembly", CointRecipeTypes.STARGATE_ASSEMBLY);
        rebuildSearchDb("infusion", CointRecipeTypes.INFUSION);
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
                    ensureInCategory(type, stored);
                    restored++;
                } else if (!type.recipes.get(entry.getKey()).registered) {
                    // The entry is present but invisible to the search index; swap it
                    // for the registered copy without touching the recipe contents.
                    type.recipes.put(entry.getKey(), stored);
                    ensureInCategory(type, stored);
                    restored++;
                }
            }
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] post-bake restore: {} definition(s) re-added, "
                            + "photonic_weaving={} spacetime_compression={} stargate_assembly={} infusion={} global={}",
                    restored,
                    count(CointRecipeTypes.PHOTONIC_WEAVING),
                    count(CointRecipeTypes.SPACETIME_COMPRESSION),
                    count(CointRecipeTypes.STARGATE_ASSEMBLY),
                    count(CointRecipeTypes.INFUSION),
                    countGlobal());
            dedupeCategories(CointRecipeTypes.PHOTONIC_WEAVING);
            dedupeCategories(CointRecipeTypes.SPACETIME_COMPRESSION);
            dedupeCategories(CointRecipeTypes.STARGATE_ASSEMBLY);
            dedupeCategories(CointRecipeTypes.INFUSION);
            for (var type : new java.util.LinkedHashSet<>(APPLIED_TYPES.values())) {
                dedupeCategories(type);
            }
            debug("post-bake restore: restored=" + restored
                    + " registered=" + countRegistered());
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] post-bake restore failed: {}", t.toString());
        }
    }

    /**
     * GT's {@code categoryMap} is a set of {@link GTRecipeDefinition} keyed by identity (the class
     * has no equals/hashCode), while EMI lists recipes from it. When a definition is re-added as a
     * fresh {@code registeredCopy}, the category set keeps both instances and EMI shows the recipe
     * twice. Collapse the set to one instance per recipe id, preferring the one in {@code recipes}.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void dedupeCategories(GTRecipeType type) {
        if (type == null) return;
        try {
            Object map = type.getClass().getMethod("getCategoryMap").invoke(type);
            Object category = type.getClass().getMethod("getCategory").invoke(type);
            if (map == null || category == null) return;
            Object raw = null;
            try {
                raw = map.getClass().getMethod("get", Object.class).invoke(map, category);
            } catch (NoSuchMethodException noGet) {
                raw = map.getClass().getMethod("getOrDefault", Object.class, Object.class)
                        .invoke(map, category, null);
            }
            if (!(raw instanceof java.util.Set set) || set.size() <= 1) return;
            // Same recipe can arrive with different ids (our namespaced id vs a builder that
            // stamped another namespace), so collapse by content, not by id.
            java.util.Map<String, com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition> unique =
                    new java.util.LinkedHashMap<>();
            java.util.List<String> dropped = new ArrayList<>();
            for (Object entry : new ArrayList<>(set)) {
                if (!(entry instanceof com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition def)) {
                    continue;
                }
                String key = fingerprint(def);
                com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition kept = unique.get(key);
                if (kept == null) {
                    unique.put(key, def);
                    continue;
                }
                boolean defCanonical = type.recipes.get(def.id) == def;
                boolean keptCanonical = type.recipes.get(kept.id) == kept;
                if (defCanonical && !keptCanonical) {
                    unique.put(key, def);
                    dropped.add(String.valueOf(kept.id));
                } else {
                    dropped.add(String.valueOf(def.id));
                }
            }
            if (unique.size() < set.size()) {
                int before = set.size();
                set.clear();
                set.addAll(unique.values());
                com.coint.ui.CointUiMod.LOGGER.warn(
                        "[COINT] category dedupe {}: {} -> {} (dropped ids: {})",
                        type, before, set.size(),
                        dropped.size() > 6 ? dropped.subList(0, 6) + "..." : dropped);
                debug("category dedupe " + type + ": " + set.size() + " dropped=" + dropped);
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] category dedupe failed: {}", t.toString());
        }
    }

    /** Puts the definition into the main category set once (identity set, so same instance is safe). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void ensureInCategory(GTRecipeType type, GTRecipeDefinition def) {
        if (type == null || def == null) return;
        try {
            Object map = type.getClass().getMethod("getCategoryMap").invoke(type);
            Object category = type.getCategory();
            if (map == null || category == null) return;
            Object raw = null;
            try {
                raw = map.getClass().getMethod("get", Object.class).invoke(map, category);
            } catch (NoSuchMethodException noGet) {
                raw = map.getClass().getMethod("getOrDefault", Object.class, Object.class)
                        .invoke(map, category, null);
            }
            if (!(raw instanceof java.util.Set set)) return;
            for (Object entry : new ArrayList<>(set)) {
                if (entry instanceof GTRecipeDefinition other && sameRecipeId(other.id, def.id)) {
                    return;
                }
            }
            try {
                set.add(def);
            } catch (Throwable immutable) {
                type.addToMainCategory(def);
            }
        } catch (Throwable t) {
            debug("ensureInCategory failed: " + t);
        }
    }

    private static String fingerprint(com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition def) {
        return def.duration + "|" + def.eut + "|" + def.priority
                + "|" + def.itemInputs + "|" + def.itemOutputs
                + "|" + def.fluidInputs + "|" + def.fluidOutputs;
    }

    /**
     * Copies definitions CointCoreGTO already registered (they live in the category map) into
     * {@code type.recipes}, so machines see them after GTOCore's finish() without us creating a
     * second definition object that would show up twice in EMI.
     */
    private static int adoptedCountLast;

    private static void adoptFromCategories() {
        int adopted = 0;
        java.util.Set<GTRecipeType> types = new java.util.LinkedHashSet<>();
        types.add(CointRecipeTypes.PHOTONIC_WEAVING);
        types.add(CointRecipeTypes.SPACETIME_COMPRESSION);
        types.add(CointRecipeTypes.STARGATE_ASSEMBLY);
        types.add(CointRecipeTypes.INFUSION);
        for (GTRecipeType type : types) {
            if (type == null) continue;
            try {
                Object map = type.getClass().getMethod("getCategoryMap").invoke(type);
                if (map == null) continue;
                for (Object category : type.getCategories()) {
                    Object raw = null;
                    try {
                        raw = map.getClass().getMethod("get", Object.class).invoke(map, category);
                    } catch (NoSuchMethodException noGet) {
                        raw = map.getClass().getMethod("getOrDefault", Object.class, Object.class)
                                .invoke(map, category, null);
                    }
                    if (!(raw instanceof java.util.Set<?> set)) continue;
                    for (Object entry : new ArrayList<>(set)) {
                        if (!(entry instanceof GTRecipeDefinition def) || def.id == null) continue;
                        if (hasDefinition(type, def.id)) continue;
                        GTRecipeDefinition stored = def;
                        if (!def.registered) {
                            try {
                                stored = registeredCopy(def);
                            } catch (Throwable ignored) {
                                stored = def;
                            }
                        }
                        type.recipes.put(def.id, stored);
                        adopted++;
                    }
                }
            } catch (Throwable t) {
                debug("adopt failed for " + type + ": " + t);
            }
        }
        if (adopted > 0 && adopted != adoptedCountLast) {
            com.coint.ui.CointUiMod.LOGGER.warn(
                    "[COINT] adopted {} CointCoreGTO definition(s) into type maps", adopted);
            adoptedCountLast = adopted;
        }
    }

    /** Registers our own recipe only if CointCoreGTO skipped it (e.g. one file with a bad field). */
    private static void fillMissingFromJson() {
        if (!ccgtLoaded()) return;
        try {
            int filled = 0;
            for (var entry : entries().entrySet()) {
                ResourceLocation id = entry.getKey();
                JsonObject json = entry.getValue();
                String typeName = json.has("type") ? json.get("type").getAsString() : "";
                GTRecipeType type = type(typeName);
                if (type == null) continue;
                if (hasDefinition(type, id)) continue;
                try {
                    if (register(id, json)) filled++;
                } catch (Throwable t) {
                    debug("fill failed for " + id + ": " + t);
                }
            }
            if (filled > 0) {
                com.coint.ui.CointUiMod.LOGGER.warn(
                        "[COINT] filled {} recipe(s) CointCoreGTO did not register", filled);
            }
        } catch (Throwable t) {
            debug("fill missing failed: " + t);
        }
    }

    private static boolean hasDefinition(GTRecipeType type, ResourceLocation id) {
        if (type.recipes.containsKey(id)) return true;
        for (GTRecipeDefinition def : type.recipes.values()) {
            if (def != null && def.id != null && sameRecipeId(def.id, id)) return true;
        }
        return false;
    }

    /**
     * Compares recipe ids ignoring the namespace and the optional {@code typePath/} prefix that
     * GT's builder stamps: {@code coint_recipes:spacetime_weave} and
     * {@code gtceu:photonic_weaving/coint_recipes/spacetime_weave} are the same recipe.
     */
    private static boolean sameRecipeId(ResourceLocation a, ResourceLocation b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        String pa = a.getPath();
        String pb = b.getPath();
        return pa.equals(pb) || pa.endsWith("/" + pb) || pb.endsWith("/" + pa);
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
        // On a dedicated server the DB built during GTOCore's finish() is already valid and
        // rebuilding it there breaks MapIngredient (its caches are nulled after the bake).
        if (!isDedicatedServer()) {
            rebuildAllSearchDbs();
        } else {
            // Dedicated: GTO's native search index cannot be rebuilt here (MapIngredient caches
            // are dropped after finish()). Inject a GT RecipeDB with our definitions in its
            // serialRecipes list: RecipeDB.search falls back to scanning that list with the
            // machine's own predicate, so recipes match even without the native index.
            injectSerialDb(CointRecipeTypes.PHOTONIC_WEAVING);
            injectSerialDb(CointRecipeTypes.SPACETIME_COMPRESSION);
            injectSerialDb(CointRecipeTypes.STARGATE_ASSEMBLY);
            injectSerialDb(CointRecipeTypes.INFUSION);
        }
        com.coint.ui.CointUiMod.LOGGER.info(
                "[COINT] recipe maps after {}: photonic_weaving={} spacetime_compression={} "
                        + "stargate_assembly={} infusion={}",
                where,
                count(CointRecipeTypes.PHOTONIC_WEAVING),
                count(CointRecipeTypes.SPACETIME_COMPRESSION),
                count(CointRecipeTypes.STARGATE_ASSEMBLY),
                count(CointRecipeTypes.INFUSION));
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
        for (Path dir : List.of(legacyDir(), configDir())) {
            if (!Files.isDirectory(dir)) continue;
            // The new directory is shared with CointCoreGTO's recipe editor: only take files
            // that belong to this mod's namespaces, their loader owns the rest.
            boolean onlyOurs = dir.equals(configDir());
            try (var stream = Files.walk(dir)) {
                for (Path path : stream.sorted().toList()) {
                    if (!Files.isRegularFile(path)) continue;
                    String relative = dir.relativize(path).toString().replace('\\', '/');
                    if (!(relative.endsWith(".json") || relative.endsWith(".json.coint_off"))) continue;
                    try {
                        JsonObject root = JsonParser.parseString(
                                Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                        collect(root, merged, onlyOurs);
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
            if (isDedicatedServer()) {
                injectSerialDb(CointRecipeTypes.PHOTONIC_WEAVING);
                injectSerialDb(CointRecipeTypes.SPACETIME_COMPRESSION);
                injectSerialDb(CointRecipeTypes.STARGATE_ASSEMBLY);
                injectSerialDb(CointRecipeTypes.INFUSION);
            } else {
                rebuildAllSearchDbs();
            }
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
        captureIngredientMaps();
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

        neutralizeCcgtCopies();
        Map<ResourceLocation, JsonObject> all = entries();
        warnRecipeConflicts(all);
        int added = 0;
        for (Map.Entry<ResourceLocation, JsonObject> entry : all.entrySet()) {
            try {
                if (register(entry.getKey(), entry.getValue())) added++;
            } catch (Throwable t) {
                ERRORS.add(entry.getKey() + ": " + t.getMessage());
            }
        }
        com.coint.ui.CointUiMod.LOGGER.warn(
                "[COINT] multiblock recipes loaded: {} ({} error(s), global={}, registered={})",
                added, ERRORS.size(), countGlobal(), countRegistered());
        debug("reload done: added=" + added
                + " errors=" + ERRORS.size()
                + " global=" + countGlobal() + " registered=" + countRegistered());
        for (String error : ERRORS) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] recipe error: {}", error);
        }
        return added;
    }

    /**
     * Guards against recipe-mixing bugs: two recipes of the same type that require the same set
     * of item ingredients (only counts differ) both match the inventory when the larger count is
     * supplied, so the machine may pick the cheaper recipe at random. Duplicate entries of the
     * same item inside one recipe are reported too.
     */
    private static void warnRecipeConflicts(Map<ResourceLocation, JsonObject> all) {
        Map<String, Map<java.util.Set<String>, List<String>>> byType = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonObject> entry : all.entrySet()) {
            JsonObject json = entry.getValue();
            if (json.has("enabled") && !json.get("enabled").getAsBoolean()) continue;
            String type = json.has("type") ? json.get("type").getAsString() : "?";
            java.util.Set<String> keys = new java.util.TreeSet<>();
            java.util.Set<String> duplicates = new java.util.LinkedHashSet<>();
            for (JsonObject input : objects(json, "item_inputs")) {
                String key;
                if (input.has("item")) key = "item:" + input.get("item").getAsString();
                else if (input.has("tag")) key = "tag:" + input.get("tag").getAsString();
                else continue;
                if (!keys.add(key)) duplicates.add(key);
            }
            if (!duplicates.isEmpty()) {
                com.coint.ui.CointUiMod.LOGGER.warn(
                        "[COINT] recipe {} lists the same item input more than once: {} - merge the counts",
                        entry.getKey(), duplicates);
            }
            if (keys.isEmpty()) continue;
            byType.computeIfAbsent(type, k -> new LinkedHashMap<>())
                    .computeIfAbsent(keys, k -> new ArrayList<>()).add(entry.getKey().toString());
        }
        for (Map.Entry<String, Map<java.util.Set<String>, List<String>>> typeEntry : byType.entrySet()) {
            for (Map.Entry<java.util.Set<String>, List<String>> group : typeEntry.getValue().entrySet()) {
                if (group.getValue().size() > 1) {
                    com.coint.ui.CointUiMod.LOGGER.warn(
                            "[COINT] recipe conflict in {}: {} share the same item set {} (only counts differ) "
                                    + "- make their components distinct",
                            typeEntry.getKey(), group.getValue(), group.getKey());
                }
            }
        }
    }

    private static boolean register(ResourceLocation id, JsonObject json) {
        if (json.has("enabled") && !json.get("enabled").getAsBoolean()) return false;
        String typeName = json.get("type").getAsString();
        GTRecipeType type = type(typeName);
        if (type == null) throw new IllegalArgumentException("unknown recipe type " + typeName);

        int duration = json.has("duration") ? json.get("duration").getAsInt() : 100;
        long eut = json.has("eut") ? json.get("eut").getAsLong() : 0L;
        int voltageTier = com.gregtechceu.gtceu.utils.GTUtil.getTierByVoltage(eut);
        long mana = json.has("mana") ? json.get("mana").getAsLong() : 0L;

        // Build the definition directly: GT's builder stamps its own id family
        // ("gtceu:<type>/coint_recipes:<name>") on dedicated servers, which then shows up as a
        // second copy in EMI and marks the definition unregistered.
        com.gtolib.api.recipe.RecipeBuilder builder = null;

        List<Content<ItemIngredient>> itemInputs = new ArrayList<>();
        List<Content<ItemIngredient>> itemOutputs = new ArrayList<>();
        List<Content<FluidIngredient>> fluidInputs = new ArrayList<>();
        List<Content<FluidIngredient>> fluidOutputs = new ArrayList<>();
        com.gto.datasynclib.datasream.DataComponentMap data =
                new com.gto.datasynclib.datasream.DataComponentMap();
        List<RecipeExtension> recipeExtensions = new ArrayList<>();
        if (mana > 0L) {
            data.put(com.gtolib.api.recipe.extension.MANARecipeExtension.INSTANCE, mana);
            recipeExtensions.add(com.gtolib.api.recipe.extension.MANARecipeExtension.INSTANCE);
        }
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
                        && built.tier == voltageTier
                        && built.itemInputs.size() == parsedItemInputs
                        && built.fluidInputs.size() == parsedFluidInputs) {
                    definition = built;
                } else if (built != null) {
                    debug("builder returned a placeholder for " + id
                            + " (dur=" + built.duration + " tier=" + built.tier
                            + " in=" + built.itemInputs.size()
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
                    java.util.List.of(), recipeExtensions, java.util.List.of(),
                    data,
                    com.gregtechceu.gtceu.api.recipe.content.ChanceBoostFunction.NONE,
                    eut, voltageTier, duration, 0);
        }

        ResourceLocation defId = definition.id != null ? definition.id : id;
        GTRecipeDefinition previous = type.recipes.get(defId);
        if (previous != null && previous != definition) {
            type.recipes.remove(defId);
            removeFromMainCategory(type, previous);
        }
        type.recipes.put(defId, definition);
        // Machines resolve recipes through the per-category map, not only through
        // type.recipes; CointCoreGTO registers its own recipes the same way.
        try {
            type.addToMainCategory(definition);
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] addToMainCategory failed for {}: {}",
                    defId, t.toString());
        }
        APPLIED.put(defId, definition);
        APPLIED_TYPES.put(defId, type);
        LOADED.add(defId);
        if (debugSamples < 4) {
            debugSamples++;
            debug("def " + defId + " (json id " + id + ") in=" + definition.itemInputs.size()
                    + " fin=" + definition.fluidInputs.size()
                    + " out=" + definition.itemOutputs.size()
                    + " dur=" + definition.duration
                    + " eut=" + definition.eut
                    + " type=" + definition.recipeType);
        }
        return true;
    }

    /** Best-effort category cleanup used when a recipe with the same id is replaced. */
    private static void removeFromMainCategory(GTRecipeType type, GTRecipeDefinition def) {
        if (type == null || def == null) return;
        try {
            type.getClass().getMethod("removeFromMainCategory", GTRecipeDefinition.class).invoke(type, def);
        } catch (Throwable ignored) {
            // not present on this GT build; the category set is keyed by identity anyway
        }
        try {
            type.getClass().getMethod("removeRecipe", GTRecipeDefinition.class).invoke(type, def);
        } catch (Throwable ignored) {
            // optional method
        }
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
                case "infusion":
                    return CointRecipeTypes.INFUSION;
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
        collect(root, out, false);
    }

    private static void collect(JsonObject root, Map<ResourceLocation, JsonObject> out,
                                boolean onlyOurs) {
        if (root.has("recipes")) {
            for (JsonElement element : root.getAsJsonArray("recipes")) {
                if (!element.isJsonObject()) continue;
                JsonObject recipe = element.getAsJsonObject();
                if (!recipe.has("id")) continue;
                put(out, new ResourceLocation(recipe.get("id").getAsString()), recipe, onlyOurs);
            }
        } else if (root.has("id")) {
            put(out, new ResourceLocation(root.get("id").getAsString()), root, onlyOurs);
        }
    }

    private static void put(Map<ResourceLocation, JsonObject> out, ResourceLocation id,
                            JsonObject recipe, boolean onlyOurs) {
        if (onlyOurs && !"coint_recipes".equals(id.getNamespace())) return;
        out.put(id, recipe);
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
        if (!copy.has("enabled")) copy.addProperty("enabled", true);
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
