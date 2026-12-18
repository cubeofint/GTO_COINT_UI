package com.coint.economy.pricecalc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class PriceCalcStorage {
   private static final Logger LOGGER = LogManager.getLogger("COINT:Economy:PriceCalc");
   private static final Gson GSON = (new GsonBuilder()).setPrettyPrinting().disableHtmlEscaping().create();
   private static final Type DOUBLE_MAP_TYPE = (new TypeToken<LinkedHashMap<String, Double>>() {
   }).getType();
   private static final Type STRING_MAP_TYPE = (new TypeToken<LinkedHashMap<String, String>>() {
   }).getType();
   private static final Type STRING_LIST_TYPE = (new TypeToken<List<String>>() {
   }).getType();
   private static final Type COMPUTED_MAP_TYPE = (new TypeToken<LinkedHashMap<String, PriceCalcStorage.ComputedPrice>>() {
   }).getType();
   private static final Path DIRECTORY = FMLPaths.CONFIGDIR.get().resolve("coint_economy").resolve("pricecalc");
   private static final Path ITEMS_FILE = DIRECTORY.resolve("base_prices_items.json");
   private static final Path FLUIDS_FILE = DIRECTORY.resolve("base_prices_fluids.json");
   private static final Path TAGS_FILE = DIRECTORY.resolve("base_prices_tags.json");
   private static final Path SETTINGS_FILE = DIRECTORY.resolve("settings.json");
   private static final Path COMPUTED_FILE = DIRECTORY.resolve("computed_prices.json");
   private static final Path PREFERRED_FILE = DIRECTORY.resolve("preferred_recipes.json");
   private static final Path MACHINE_BLACKLIST_FILE = DIRECTORY.resolve("machine_blacklist.json");
   private static final Path BACKUP_DIRECTORY = FMLPaths.CONFIGDIR.get().resolve("coint_economy").resolve("pricecalc_backups");
   private static final DateTimeFormatter BACKUP_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss_SSS");
   private static Map<String, Double> itemPrices = new LinkedHashMap<>();
   private static Map<String, Double> fluidPrices = new LinkedHashMap<>();
   private static Map<String, Double> tagPrices = new LinkedHashMap<>();
   private static Map<String, String> preferredRecipes = new LinkedHashMap<>();
   private static Map<String, PriceCalcStorage.ComputedPrice> computedPrices = new LinkedHashMap<>();
   private static Set<String> machineBlacklist = new LinkedHashSet<>();
   private static PriceCalcStorage.Settings settings = new PriceCalcStorage.Settings();
   private static boolean loaded;

   private PriceCalcStorage() {
   }

   public static synchronized void ensureLoaded() {
      if (!loaded) {
         load(false);
      }

   }

   public static synchronized PriceCalcStorage.ReloadResult reloadSafely() throws IOException {
      ensureLoaded();
      Path path = createBackup("reload");
      PriceCalcStorage.LoadResult pricecalcstorage$loadresult = load(false);
      if (!pricecalcstorage$loadresult.success()) {
         throw new IOException("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043f\u0435\u0440\u0435\u0447\u0438\u0442\u0430\u0442\u044c \u043a\u043e\u043d\u0444\u0438\u0433\u0438. \u0411\u0435\u043a\u0430\u043f \u0441\u043e\u0445\u0440\u0430\u043d\u0451\u043d: " + String.valueOf((Object)path.toAbsolutePath().normalize()));
      } else {
         return new PriceCalcStorage.ReloadResult(path, pricecalcstorage$loadresult.computedInvalidated());
      }
   }

   public static synchronized void reloadAndInvalidateComputed() {
      try {
         reloadAndInvalidateComputedSafely();
      } catch (IOException ioexception) {
         throw new IllegalStateException("Unable to back up price calculator configuration", ioexception);
      }
   }

   public static synchronized Path reloadAndInvalidateComputedSafely() throws IOException {
      ensureLoaded();
      Path path = createBackup("reload");
      PriceCalcStorage.LoadResult pricecalcstorage$loadresult = load(true);
      if (!pricecalcstorage$loadresult.success()) {
         throw new IOException("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043f\u0435\u0440\u0435\u0447\u0438\u0442\u0430\u0442\u044c \u043a\u043e\u043d\u0444\u0438\u0433\u0438. \u0411\u0435\u043a\u0430\u043f \u0441\u043e\u0445\u0440\u0430\u043d\u0451\u043d: " + String.valueOf((Object)path.toAbsolutePath().normalize()));
      } else {
         return path;
      }
   }

   public static synchronized void clearComputed() {
      try {
         clearComputedSafely();
      } catch (IOException ioexception) {
         throw new IllegalStateException("Unable to back up price calculator configuration", ioexception);
      }
   }

   public static synchronized Path clearComputedSafely() throws IOException {
      ensureLoaded();
      Path path = createBackup("clear");
      Map<String, PriceCalcStorage.ComputedPrice> map = computedPrices;
      Map<String, PriceCalcStorage.ComputedPrice> map1 = new LinkedHashMap<>();

      try {
         writeJsonChecked(COMPUTED_FILE, map1);
         computedPrices = map1;
         return path;
      } catch (IOException ioexception) {
         computedPrices = map;
         throw ioexception;
      }
   }

   public static synchronized Double getItemUnitPrice(ResourceLocation id) {
      ensureLoaded();
      return sanitizePrice(itemPrices.get(id.toString()));
   }

   /** Copy of all public item base prices (display gluons), safe for network snapshots. */
   public static synchronized java.util.Map<String, Double> itemUnitPrices() {
      ensureLoaded();
      return new java.util.LinkedHashMap<>(itemPrices);
   }

   public static synchronized Double getFluidUnitPrice(ResourceLocation id) {
      ensureLoaded();
      return sanitizePrice(fluidPrices.get(id.toString()));
   }

   public static synchronized Double getTagUnitPrice(ResourceLocation id) {
      ensureLoaded();
      Double d0 = tagPrices.get(id.toString());
      if (d0 == null) {
         d0 = tagPrices.get("#" + String.valueOf((Object)id));
      }

      return sanitizePrice(d0);
   }

   public static synchronized String getPreferredRecipe(String key) {
      ensureLoaded();
      return preferredRecipes.get(key);
   }

   /** Manual base price for an item (registry path without {@code #} or {@code fluid:}). */
   public static synchronized Path setItemUnitPrice(String id, double price) throws IOException {
      return setBasePrice(ITEMS_FILE, id, price, false);
   }

   /** Base price update that keeps already calculated values (used by the P hotkey). */
   public static synchronized Path setItemUnitPriceKeepComputed(String id, double price) throws IOException {
      return setBasePrice(ITEMS_FILE, id, price, true);
   }

   /** Manual base price for a fluid. */
   public static synchronized Path setFluidUnitPrice(String id, double price) throws IOException {
      return setBasePrice(FLUIDS_FILE, id, price, false);
   }

   public static synchronized Path setFluidUnitPriceKeepComputed(String id, double price) throws IOException {
      return setBasePrice(FLUIDS_FILE, id, price, true);
   }

   /** Manual base price for an item/block tag ({@code #minecraft:logs} or {@code minecraft:logs}). */
   public static synchronized Path setTagUnitPrice(String id, double price) throws IOException {
      return setBasePrice(TAGS_FILE, id, price, false);
   }

   private static Path setBasePrice(Path file, String rawId, double price, boolean keepComputed)
         throws IOException {
      ensureLoaded();
      String id = rawId == null ? "" : rawId.trim();
      if (id.startsWith("#")) id = id.substring(1);
      if (id.isBlank()) throw new IllegalArgumentException("Empty price key");

      double value = sanitizePrice(price);
      Path backup = createBackup("base-price");

      LinkedHashMap<String, Double> items = new LinkedHashMap<>(itemPrices);
      LinkedHashMap<String, Double> fluids = new LinkedHashMap<>(fluidPrices);
      LinkedHashMap<String, Double> tags = new LinkedHashMap<>(tagPrices);
      if (file.equals(ITEMS_FILE)) {
         items.put(id, value);
      } else if (file.equals(FLUIDS_FILE)) {
         fluids.put(id, value);
      } else {
         tags.put(id, value);
      }

      writeJsonChecked(file, file.equals(ITEMS_FILE) ? items : file.equals(FLUIDS_FILE) ? fluids : tags);
      itemPrices = items;
      fluidPrices = fluids;
      tagPrices = tags;

      if (!keepComputed) {
         LinkedHashMap<String, PriceCalcStorage.ComputedPrice> cleared = new LinkedHashMap<>();
         // Any computed price may depend on the changed base resource.
         writeJsonChecked(COMPUTED_FILE, cleared);
         computedPrices = cleared;
      }
      return backup;
   }

   public static synchronized void setPreferredRecipe(String key, String recipeKey) {
      ensureLoaded();
      preferredRecipes.put(key, recipeKey);
      writeJson(PREFERRED_FILE, preferredRecipes);
   }

   public static synchronized void removePreferredRecipe(String key) {
      ensureLoaded();
      if (preferredRecipes.remove(key) != null) {
         writeJson(PREFERRED_FILE, preferredRecipes);
      }

   }

   public static synchronized PriceCalcStorage.ComputedPrice getComputedPrice(String key) {
      ensureLoaded();
      return computedPrices.get(key);
   }

   public static synchronized boolean isMachineCategoryBlacklisted(ResourceLocation id) {
      return id != null && isMachineCategoryBlacklisted(id.toString());
   }

   public static synchronized boolean isMachineCategoryBlacklisted(String categoryId) {
      ensureLoaded();
      return categoryId != null && !categoryId.isBlank() ? machineBlacklist.contains(categoryId) : false;
   }

   public static synchronized List<String> getMachineBlacklist() {
      ensureLoaded();
      return new ArrayList<>(machineBlacklist);
   }

   public static synchronized Path setMachineCategoryBlacklistedSafely(String categoryId, boolean blocked) throws IOException {
      ensureLoaded();
      ResourceLocation resourcelocation = ResourceLocation.tryParse(categoryId == null ? "" : categoryId.trim());
      if (resourcelocation == null) {
         throw new IllegalArgumentException("\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 ID \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438: " + categoryId);
      } else {
         String s = resourcelocation.toString();
         boolean flag = machineBlacklist.contains(s);
         if (flag == blocked) {
            return null;
         } else {
            Path path = createBackup(blocked ? "blacklist-add" : "blacklist-remove");
            LinkedHashSet<String> linkedhashset = new LinkedHashSet<>(machineBlacklist);
            LinkedHashMap<String, PriceCalcStorage.ComputedPrice> linkedhashmap = new LinkedHashMap<>(computedPrices);
            LinkedHashSet<String> linkedhashset1 = new LinkedHashSet<>(machineBlacklist);
            if (blocked) {
               linkedhashset1.add(s);
            } else {
               linkedhashset1.remove(s);
            }

            LinkedHashMap<String, PriceCalcStorage.ComputedPrice> linkedhashmap1 = new LinkedHashMap<>();

            try {
               writeJsonChecked(MACHINE_BLACKLIST_FILE, linkedhashset1);
               writeJsonChecked(COMPUTED_FILE, linkedhashmap1);
               machineBlacklist = linkedhashset1;
               computedPrices = linkedhashmap1;
               return path;
            } catch (IOException ioexception2) {
               machineBlacklist = linkedhashset;
               computedPrices = linkedhashmap;

               try {
                  writeJsonChecked(MACHINE_BLACKLIST_FILE, linkedhashset);
               } catch (IOException ioexception1) {
                  ioexception2.addSuppressed(ioexception1);
               }

               try {
                  writeJsonChecked(COMPUTED_FILE, linkedhashmap);
               } catch (IOException ioexception) {
                  ioexception2.addSuppressed(ioexception);
               }

               throw ioexception2;
            }
         }
      }
   }

   public static synchronized void putComputedPrice(String key, double price, String recipeId) {
      LinkedHashMap<String, PriceCalcResultEntry> linkedhashmap = new LinkedHashMap<>();
      linkedhashmap.put(key, new PriceCalcResultEntry(price, recipeId));
      putComputedPrices(linkedhashmap);
   }

   public static synchronized void putComputedPrices(Map<String, PriceCalcResultEntry> values) {
      ensureLoaded();
      if (values != null && !values.isEmpty()) {
         long i = System.currentTimeMillis();
         boolean flag = false;

         for(Map.Entry<String, PriceCalcResultEntry> entry : values.entrySet()) {
            String s = entry.getKey();
            PriceCalcResultEntry pricecalcresultentry = entry.getValue();
            if (s != null && !s.isBlank() && pricecalcresultentry != null && Double.isFinite(pricecalcresultentry.price()) && !(pricecalcresultentry.price() < 0.0D)) {
               computedPrices.put(s, new PriceCalcStorage.ComputedPrice(pricecalcresultentry.price(), pricecalcresultentry.recipeId(), i));
               flag = true;
            }
         }

         if (flag) {
            writeJson(COMPUTED_FILE, computedPrices);
         }

      }
   }

   public static synchronized double getPricePerEu() {
      ensureLoaded();
      return Math.max(0.0D, settings.pricePerEu);
   }

   public static synchronized String getTooltipPriceFormat() {
      ensureLoaded();
      return sanitizeText(settings.tooltipPriceFormat, "\u0420\u0430\u0441\u0447\u0451\u0442\u043d\u0430\u044f \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: {price}");
   }

   public static synchronized String getTooltipBasePriceFormat() {
      ensureLoaded();
      return sanitizeText(settings.tooltipBasePriceFormat, "\u0411\u0430\u0437\u043e\u0432\u0430\u044f \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: {price}");
   }

   public static synchronized String getTooltipUncalculatedText() {
      ensureLoaded();
      return sanitizeText(settings.tooltipUncalculatedText, "[P] \u2014 \u0440\u0430\u0441\u0441\u0447\u0438\u0442\u0430\u0442\u044c \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c");
   }

   public static synchronized int getMaxDepth() {
      ensureLoaded();
      return Math.max(8, Math.min(256, settings.maxDepth));
   }

   public static synchronized int getComputedPriceCount() {
      ensureLoaded();
      return computedPrices.size();
   }

   public static synchronized int getPreferredRecipeCount() {
      ensureLoaded();
      return preferredRecipes.size();
   }

   public static synchronized int getMachineBlacklistCount() {
      ensureLoaded();
      return machineBlacklist.size();
   }

   public static synchronized int getBaseItemPriceCount() {
      ensureLoaded();
      return itemPrices.size();
   }

   public static synchronized int getBaseFluidPriceCount() {
      ensureLoaded();
      return fluidPrices.size();
   }

   public static synchronized int getBaseTagPriceCount() {
      ensureLoaded();
      return tagPrices.size();
   }

   public static Path getDirectory() {
      return DIRECTORY;
   }

   public static Path getBackupDirectory() {
      return BACKUP_DIRECTORY;
   }

   private static Path createBackup(String action) throws IOException {
      Files.createDirectories(DIRECTORY);
      Files.createDirectories(BACKUP_DIRECTORY);
      String s = BACKUP_TIME.format(LocalDateTime.now()) + "_" + action;
      Path path = BACKUP_DIRECTORY.resolve(s);
      Files.createDirectories(path);

      try (Stream<Path> stream = Files.list(DIRECTORY)) {
         for(Path path1 : stream.filter((x$0) -> Files.isRegularFile(x$0)).toList()) {
            String s1 = path1.getFileName().toString();
            if (!s1.endsWith(".tmp")) {
               Files.copy(path1, path.resolve(path1.getFileName()), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            }
         }
      }

      return path;
   }

   /** Copies bundled default pricecalc files on first run (never overwrites user edits). */
   private static void installDefaults() {
      try {
         Files.createDirectories(DIRECTORY);
         String[] names = {"base_prices_items.json", "base_prices_fluids.json", "base_prices_tags.json",
               "computed_prices.json", "preferred_recipes.json", "machine_blacklist.json", "settings.json"};
         for (String name : names) {
            Path dst = DIRECTORY.resolve(name);
            if (Files.exists(dst)) continue;
            try (InputStream in = PriceCalcStorage.class.getResourceAsStream(
                    "/data/coint_economy/pricecalc/" + name)) {
               if (in != null) Files.copy(in, dst);
            }
         }
      } catch (Throwable ignored) { }
   }

   private static PriceCalcStorage.LoadResult load(boolean forceInvalidateComputed) {
      boolean flag = loaded;

      try {
         installDefaults();
         Files.createDirectories(DIRECTORY);
         ensureFile(ITEMS_FILE, "{}\n");
         ensureFile(FLUIDS_FILE, "{}\n");
         ensureFile(TAGS_FILE, "{}\n");
         ensureFile(PREFERRED_FILE, "{}\n");
         ensureFile(COMPUTED_FILE, "{}\n");
         ensureFile(MACHINE_BLACKLIST_FILE, "[]\n");
         ensureFile(SETTINGS_FILE, "{\n  \"price_per_eu\": 0.0,\n  \"max_depth\": 64,\n  \"tooltip_price_format\": \"\u0420\u0430\u0441\u0447\u0451\u0442\u043d\u0430\u044f \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: {price}\",\n  \"tooltip_base_price_format\": \"\u0411\u0430\u0437\u043e\u0432\u0430\u044f \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: {price}\",\n  \"tooltip_uncalculated_text\": \"[P] \u2014 \u0440\u0430\u0441\u0441\u0447\u0438\u0442\u0430\u0442\u044c \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c\"\n}\n");
         Map<String, Double> map = readDoubleMap(ITEMS_FILE);
         Map<String, Double> map1 = readDoubleMap(FLUIDS_FILE);
         Map<String, Double> map2 = readDoubleMap(TAGS_FILE);
         Map<String, String> map3 = readStringMap(PREFERRED_FILE);
         Map<String, PriceCalcStorage.ComputedPrice> map4 = readComputedMap(COMPUTED_FILE);
         Set<String> set = readStringSet(MACHINE_BLACKLIST_FILE);
         PriceCalcStorage.Settings pricecalcstorage$settings = readSettings(SETTINGS_FILE);
         boolean flag1 = flag && (!itemPrices.equals(map) || !fluidPrices.equals(map1) || !tagPrices.equals(map2) || !preferredRecipes.equals(map3) || !machineBlacklist.equals(set) || Double.compare(settings.pricePerEu, pricecalcstorage$settings.pricePerEu) != 0 || settings.maxDepth != pricecalcstorage$settings.maxDepth);
         boolean flag2 = forceInvalidateComputed || flag1;
         if (flag2) {
            map4 = new LinkedHashMap<>();
            writeJsonChecked(COMPUTED_FILE, map4);
         }

         itemPrices = map;
         fluidPrices = map1;
         tagPrices = map2;
         preferredRecipes = map3;
         computedPrices = map4;
         machineBlacklist = set;
         settings = pricecalcstorage$settings;
         loaded = true;
         return new PriceCalcStorage.LoadResult(true, flag2);
      } catch (Throwable throwable1) {
         LOGGER.error("Unable to load price calculator configuration", throwable1);
         if (!flag) {
            itemPrices = new LinkedHashMap<>();
            fluidPrices = new LinkedHashMap<>();
            tagPrices = new LinkedHashMap<>();
            preferredRecipes = new LinkedHashMap<>();
            computedPrices = new LinkedHashMap<>();
            machineBlacklist = new LinkedHashSet<>();
            settings = new PriceCalcStorage.Settings();
            loaded = true;
         }

         return new PriceCalcStorage.LoadResult(false, false);
      }
   }

   private static Map<String, Double> readDoubleMap(Path file) throws IOException {
      String s = Files.readString(file, StandardCharsets.UTF_8);
      Map<String, Double> map = (Map)GSON.fromJson(s, DOUBLE_MAP_TYPE);
      return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
   }

   private static Map<String, String> readStringMap(Path file) throws IOException {
      String s = Files.readString(file, StandardCharsets.UTF_8);
      Map<String, String> map = (Map)GSON.fromJson(s, STRING_MAP_TYPE);
      return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
   }

   private static Set<String> readStringSet(Path file) throws IOException {
      String s = Files.readString(file, StandardCharsets.UTF_8);
      List<String> list = (List)GSON.fromJson(s, STRING_LIST_TYPE);
      LinkedHashSet<String> linkedhashset = new LinkedHashSet<>();
      if (list == null) {
         return linkedhashset;
      } else {
         for(String s1 : list) {
            ResourceLocation resourcelocation = ResourceLocation.tryParse(s1 == null ? "" : s1.trim());
            if (resourcelocation != null) {
               linkedhashset.add(resourcelocation.toString());
            }
         }

         return linkedhashset;
      }
   }

   private static Map<String, PriceCalcStorage.ComputedPrice> readComputedMap(Path file) throws IOException {
      String s = Files.readString(file, StandardCharsets.UTF_8);
      Map<String, PriceCalcStorage.ComputedPrice> map = (Map)GSON.fromJson(s, COMPUTED_MAP_TYPE);
      return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
   }

   private static PriceCalcStorage.Settings readSettings(Path file) throws IOException {
      JsonElement jsonelement = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
      if (!jsonelement.isJsonObject()) {
         return new PriceCalcStorage.Settings();
      } else {
         JsonObject jsonobject = jsonelement.getAsJsonObject();
         PriceCalcStorage.Settings pricecalcstorage$settings = new PriceCalcStorage.Settings();
         if (jsonobject.has("price_per_eu")) {
            pricecalcstorage$settings.pricePerEu = jsonobject.get("price_per_eu").getAsDouble();
         }

         if (jsonobject.has("max_depth")) {
            pricecalcstorage$settings.maxDepth = jsonobject.get("max_depth").getAsInt();
         }

         boolean flag = false;
         boolean flag1 = jsonobject.has("tooltip_price_format");
         if (flag1) {
            pricecalcstorage$settings.tooltipPriceFormat = jsonobject.get("tooltip_price_format").getAsString();
         } else {
            jsonobject.addProperty("tooltip_price_format", pricecalcstorage$settings.tooltipPriceFormat);
            flag = true;
         }

         if (jsonobject.has("tooltip_base_price_format")) {
            pricecalcstorage$settings.tooltipBasePriceFormat = jsonobject.get("tooltip_base_price_format").getAsString();
         } else {
            if (flag1) {
               pricecalcstorage$settings.tooltipBasePriceFormat = pricecalcstorage$settings.tooltipPriceFormat;
            }

            jsonobject.addProperty("tooltip_base_price_format", pricecalcstorage$settings.tooltipBasePriceFormat);
            flag = true;
         }

         if (jsonobject.has("tooltip_uncalculated_text")) {
            pricecalcstorage$settings.tooltipUncalculatedText = jsonobject.get("tooltip_uncalculated_text").getAsString();
         } else {
            jsonobject.addProperty("tooltip_uncalculated_text", pricecalcstorage$settings.tooltipUncalculatedText);
            flag = true;
         }

         if (flag) {
            writeJsonChecked(file, jsonobject);
         }

         return pricecalcstorage$settings;
      }
   }

   private static void ensureFile(Path file, String defaultContent) throws IOException {
      if (!Files.exists(file)) {
         Files.writeString(file, defaultContent, StandardCharsets.UTF_8);
      }

   }

   private static void writeJson(Path file, Object value) {
      try {
         writeJsonChecked(file, value);
      } catch (Throwable throwable) {
         LOGGER.error("Unable to save price calculator file {}", file, throwable);
      }

   }

   private static void writeJsonChecked(Path file, Object value) throws IOException {
      Files.createDirectories(DIRECTORY);
      Path path = file.resolveSibling(String.valueOf((Object)file.getFileName()) + ".tmp");
      Files.writeString(path, GSON.toJson(value) + "\n", StandardCharsets.UTF_8);

      try {
         Files.move(path, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException ioexception) {
         Files.move(path, file, StandardCopyOption.REPLACE_EXISTING);
      }

   }

   private static Double sanitizePrice(Double price) {
      return price != null && Double.isFinite(price) && !(price < 0.0D) ? price : null;
   }

   private static String sanitizeText(String text, String fallback) {
      return text != null && !text.isBlank() ? text : fallback;
   }

   public static final class ComputedPrice {
      public double price;
      public String recipeId;
      public long calculatedAt;

      public ComputedPrice() {
      }

      public ComputedPrice(double price, String recipeId, long calculatedAt) {
         this.price = price;
         this.recipeId = recipeId;
         this.calculatedAt = calculatedAt;
      }
   }

   private static record LoadResult(boolean success, boolean computedInvalidated) {
   }

   public static record ReloadResult(Path backup, boolean computedInvalidated) {
   }

   private static final class Settings {
      private double pricePerEu = 0.0D;
      private int maxDepth = 64;
      private String tooltipPriceFormat = "\u0420\u0430\u0441\u0447\u0451\u0442\u043d\u0430\u044f \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: {price}";
      private String tooltipBasePriceFormat = "\u0411\u0430\u0437\u043e\u0432\u0430\u044f \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: {price}";
      private String tooltipUncalculatedText = "[P] \u2014 \u0440\u0430\u0441\u0441\u0447\u0438\u0442\u0430\u0442\u044c \u0441\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c";

      private Settings() {
      }
   }
}
