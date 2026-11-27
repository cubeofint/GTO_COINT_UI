package com.coint.economy.economy;

import com.coint.economy.pricecalc.PriceCalcStorage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Imports the native recipe-tree calculator results into the economy price registry.
 *
 * <p>The calculator (ported from CointCore into {@code com.coint.economy.pricecalc}) resolves
 * item prices from base resources and stores them in
 * {@code config/coint_economy/pricecalc/computed_prices.json}. This class only consumes that
 * output — the heavy EMI traversal stays in the calculator.</p>
 *
 * <ul>
 *   <li>{@code flat} (default, test): every known item costs {@code flatPrice} gluons;</li>
 *   <li>{@code computed}: {@code computed_prices.json} × {@code priceScale}.</li>
 * </ul>
 *
 * <p>On first run it also copies legacy {@code config/cointcoregto/pricecalc} files, so
 * removing CointCore later does not lose base prices or preferred recipes.</p>
 */
public final class PriceImporter {
    private static final String COMPUTED_FILE = "computed_prices.json";
    private static final String BASE_ITEMS_FILE = "base_prices_items.json";
    private static final String[] LEGACY_FILES = {
            BASE_ITEMS_FILE, "base_prices_fluids.json", "base_prices_tags.json",
            COMPUTED_FILE, "preferred_recipes.json", "machine_blacklist.json", "settings.json"
    };

    /** Fallback catalogue for test mode. Unknown ids are skipped. */
    private static final String[] DEFAULT_TEST_ITEMS = {
            "minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:copper_ingot",
            "minecraft:diamond", "minecraft:emerald", "minecraft:netherite_ingot",
            "minecraft:coal", "minecraft:redstone", "minecraft:lapis_lazuli",
            "minecraft:quartz", "minecraft:glowstone_dust", "minecraft:ender_pearl",
            "minecraft:blaze_rod", "minecraft:glass", "minecraft:clay_ball",
            "minecraft:flint", "minecraft:stone", "minecraft:cobblestone",
            "minecraft:andesite", "minecraft:granite", "minecraft:diorite",
            "gtceu:steel_ingot", "gtceu:aluminium_ingot", "gtceu:tin_ingot",
            "gtceu:lead_ingot", "gtceu:silver_ingot", "gtceu:zinc_ingot",
            "gtceu:silicon_ingot", "gtceu:bronze_ingot", "gtceu:brass_ingot"
    };

    private static volatile String resolvedDirectory = "";
    private static volatile long lastMtime = -1L;
    private static volatile long lastCheck;
    private static volatile int installedCount;
    private static volatile long loadedAt;
    private static volatile String status = "not loaded";

    private PriceImporter() {}

    /** Re-reads config + calculator data and replaces the computed price layer. */
    public static synchronized int reload() {
        EconomyConfig.load();
        migrateLegacy();
        try {
            PriceCalcStorage.ensureLoaded();
        } catch (Throwable ignored) { }

        Path dir = PriceCalcStorage.getDirectory();
        resolvedDirectory = dir == null ? "" : dir.toAbsolutePath().toString();

        Map<String, Long> prices = new LinkedHashMap<>();
        Map<String, String> recipes = new HashMap<>();
        String source;
        int skipped = 0;
        List<String> order = null;

        if (EconomyConfig.flatMode()) {
            Set<String> ids = readBaseItemKeys(dir);
            boolean builtIn = ids.isEmpty();
            if (builtIn) ids = new LinkedHashSet<>(Arrays.asList(DEFAULT_TEST_ITEMS));
            long flat = GluonMath.fromDisplay(EconomyConfig.flatPrice());
            if (EconomyConfig.flatPrice() > 0D && flat <= 0L) flat = 1L;
            for (String id : ids) {
                if (!validItem(id)) {
                    skipped++;
                    continue;
                }
                prices.put(id, flat);
                recipes.put(id, "flat");
            }
            source = PriceRegistry.SOURCE_FLAT;
            status = "flat " + GluonMath.formatPlain(flat) + " GLUONS from "
                    + (builtIn ? "built-in list" : BASE_ITEMS_FILE);
            order = new ArrayList<>(prices.keySet());
        } else {
            skipped = readComputed(dir, prices, recipes);
            source = PriceRegistry.SOURCE_COMPUTED;
            status = "computed from " + COMPUTED_FILE;
        }

        PriceRegistry.replaceComputed(prices, recipes, source);
        PriceRegistry.setOrder(order);
        installedCount = prices.size();
        loadedAt = System.currentTimeMillis();
        lastMtime = mtime(dir == null ? null : dir.resolve(COMPUTED_FILE));
        if (skipped > 0) status += " (skipped " + skipped + " unknown ids)";
        return prices.size();
    }

    /** Cheap periodic check: reload only when the calculator rewrote computed_prices.json. */
    public static void tick() {
        try {
            if (EconomyConfig.flatMode()) return;
            long now = System.currentTimeMillis();
            if (now - lastCheck < EconomyConfig.autoReloadSeconds() * 1000L) return;
            lastCheck = now;
            Path dir = PriceCalcStorage.getDirectory();
            long mt = mtime(dir == null ? null : dir.resolve(COMPUTED_FILE));
            if (mt > 0L && mt != lastMtime) reload();
        } catch (Throwable ignored) {
            // never let price polling break the server tick
        }
    }

    /* --------------------------------------------------------------- sources */

    /** Copies CointCore's old pricecalc folder once, before it is removed from the pack. */
    private static void migrateLegacy() {
        try {
            Path ours = FMLPaths.CONFIGDIR.get().resolve("coint_economy").resolve("pricecalc");
            Path legacy = FMLPaths.CONFIGDIR.get().resolve("cointcoregto").resolve("pricecalc");
            if (!Files.isDirectory(legacy)) return;
            Files.createDirectories(ours);
            for (String name : LEGACY_FILES) {
                Path from = legacy.resolve(name);
                Path to = ours.resolve(name);
                if (Files.isRegularFile(from) && !Files.isRegularFile(to)) {
                    Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        } catch (Throwable ignored) { }
    }

    private static Set<String> readBaseItemKeys(Path dir) {
        Set<String> ids = new LinkedHashSet<>();
        if (dir == null) return ids;
        Path file = dir.resolve(BASE_ITEMS_FILE);
        if (!Files.isRegularFile(file)) return ids;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (String key : root.keySet()) {
                if (validItem(key)) ids.add(key);
            }
        } catch (Throwable ignored) { }
        return ids;
    }

    /** @return number of skipped unknown ids */
    private static int readComputed(Path dir, Map<String, Long> prices, Map<String, String> recipes) {
        if (dir == null) return 0;
        Path file = dir.resolve(COMPUTED_FILE);
        if (!Files.isRegularFile(file)) return 0;

        double scale = GluonMath.UNITS_PER_GLUON;
        int skipped = 0;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                String id = entry.getKey();
                if (id == null || id.startsWith("fluid:")) continue;   // item icons only for now
                if (!validItem(id)) {
                    skipped++;
                    continue;
                }
                JsonObject obj = entry.getValue().getAsJsonObject();
                double price = obj.has("price") ? obj.get("price").getAsDouble() : 0D;
                String recipe = obj.has("recipeId") ? obj.get("recipeId").getAsString() : "";
                long gluons = Math.round(price * scale);
                if (price > 0D && gluons <= 0L) gluons = 1L;
                prices.put(id, Math.max(0L, gluons));
                recipes.put(id, recipe);
            }
        } catch (Throwable ignored) { }
        return skipped;
    }

    private static boolean validItem(String id) {
        try {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            return rl != null && BuiltInRegistries.ITEM.getOptional(rl).isPresent();
        } catch (Throwable t) {
            return false;
        }
    }

    private static long mtime(Path file) {
        try {
            return file != null && Files.isRegularFile(file)
                    ? Files.getLastModifiedTime(file).toMillis() : -1L;
        } catch (Throwable t) {
            return -1L;
        }
    }

    /* ---------------------------------------------------------------- status */

    public static String directoryPath() {
        return resolvedDirectory;
    }

    public static int installedCount() {
        return installedCount;
    }

    public static long loadedAt() {
        return loadedAt;
    }

    public static String statusText() {
        return status;
    }

    public static List<String> describe() {
        List<String> lines = new ArrayList<>();
        lines.add("Режим: " + (EconomyConfig.flatMode()
                ? "flat " + GluonMath.formatPlain(GluonMath.fromDisplay(EconomyConfig.flatPrice()))
                        + " глюонов"
                : "computed (цены калькулятора)"));
        lines.add("Импортировано: " + installedCount
                + " (manual: " + PriceRegistry.manualCount() + ")");
        lines.add("Каталог: " + (resolvedDirectory.isBlank() ? "(нет)" : resolvedDirectory));
        lines.add("Статус: " + status);
        return lines;
    }
}
