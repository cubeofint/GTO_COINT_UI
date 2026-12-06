package com.coint.economy.pricecalc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.EconomyManager;
import com.coint.economy.economy.EconomySnapshot;
import com.coint.economy.economy.GluonStore;
import com.coint.economy.economy.PriceEntry;
import com.coint.economy.economy.PriceRegistry;
import com.coint.ui.CointUiMod;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.network.CointNetwork;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import cpw.mods.fml.common.Loader;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;

/** Snapshot Minecraft and GT recipe inputs on the server thread, price detached data off thread. */
public final class GtnhPrices {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();
    private static final int CAPTURE_PER_TICK = 384;
    private static final int MAX_RECIPES = 250_000;
    private static final int MAX_PUBLIC = 2_000;
    private static final int PAGE_SIZE = 12;

    private record Need(List<String> options, int amount) {}

    private record Output(String id, int quantity) {}

    private record Recipe(String machine, List<Need> inputs, List<Output> outputs, long energy) {}

    private record Result(Map<String, Long> prices, Map<String, String> recipes) {}

    private static final class Config {

        int version = 1;
        long energyPerMillionEu = 1_000;
        Map<String, Long> base = new LinkedHashMap<>();
        Map<String, Long> manual = new LinkedHashMap<>();
        Map<String, Long> publicPrices = new LinkedHashMap<>();
        Map<String, Long> computed = new LinkedHashMap<>();
        Map<String, String> recipes = new LinkedHashMap<>();
        Set<String> disabledMachines = new HashSet<>();
    }

    private static Config config = new Config();
    private static Job job;

    private static final class Job {

        final List<Recipe> recipes = new ArrayList<>();
        final Iterator<IRecipe> crafting = CraftingManager.getInstance()
            .getRecipeList()
            .iterator();
        final Iterator<Map.Entry<ItemStack, ItemStack>> furnace = FurnaceRecipes.smelting()
            .getSmeltingList()
            .entrySet()
            .iterator();
        final GtCapture gregtech = Loader.isModLoaded("gregtech") ? new GtCapture() : null;
        final Set<String> disabled = Set.copyOf(config.disabledMachines);
        final long energy = Math.max(0, Math.min(config.energyPerMillionEu, GluonStore.MAX_BALANCE));
        CompletableFuture<Result> calculation;
    }

    private GtnhPrices() {}

    private static Path file() {
        return CointUiMod.configDir()
            .resolve("coint_economy/pricecalc/gtnh_prices.json");
    }

    public static void load() {
        unload();
        config = new Config();
        try {
            if (Files.isRegularFile(file())) {
                Config loaded = GSON.fromJson(Files.readString(file()), Config.class);
                if (loaded != null && loaded.base != null
                    && loaded.manual != null
                    && loaded.publicPrices != null
                    && loaded.computed != null
                    && loaded.recipes != null
                    && loaded.disabledMachines != null) {
                    config = loaded;
                }
            } else {
                config.base.put("minecraft:log", 1_000L);
                config.base.put("minecraft:cobblestone", 100L);
                config.base.put("minecraft:sand", 100L);
                config.base.put("minecraft:coal", 500L);
                config.base.put("ore:ingotIron", 4_000L);
                config.base.put("ore:ingotCopper", 3_000L);
                config.base.put("ore:ingotTin", 3_000L);
                config.base.put("minecraft:diamond", 25_000L);
                config.base.put("fluid:water", 1L);
                save();
            }
        } catch (IOException | RuntimeException e) {
            CointUiMod.LOGGER.warn("Cannot load GTNH price settings", e);
        }
        apply();
    }

    public static void unload() {
        if (job != null && job.calculation != null) job.calculation.cancel(true);
        job = null;
    }

    private static void apply() {
        PriceRegistry.clear();
        config.manual.forEach(
            (id, amount) -> { if (valid(id, amount)) PriceRegistry.set(id, amount, PriceRegistry.SOURCE_MANUAL); });
        if (EconomyConfig.flatMode()) {
            long units = Math.max(1L, Math.min(GluonStore.MAX_BALANCE, Math.round(EconomyConfig.flatPrice() * 1_000L)));
            Map<String, Long> flat = new LinkedHashMap<>();
            for (ItemStack stack : LegacyItems.registeredItems()) {
                String id = LegacyItems.id(stack);
                if (!id.isEmpty()) flat.put(id, units);
            }
            PriceRegistry.replaceComputed(flat, Map.of(), PriceRegistry.SOURCE_FLAT);
        } else {
            Map<String, Long> prices = resolveBase();
            config.computed.forEach((id, amount) -> { if (valid(id, amount)) prices.putIfAbsent(id, amount); });
            PriceRegistry.replaceComputed(prices, config.recipes, PriceRegistry.SOURCE_COMPUTED);
        }
    }

    private static boolean valid(String id, Long amount) {
        return id != null && !id.isBlank() && amount != null && amount > 0 && amount <= GluonStore.MAX_BALANCE;
    }

    private static Map<String, Long> resolveBase() {
        Map<String, Long> out = new HashMap<>();
        config.base.forEach((id, amount) -> {
            if (!valid(id, amount)) return;
            if (!id.startsWith("ore:")) {
                out.put(id, amount);
                return;
            }
            for (ItemStack stack : OreDictionary.getOres(id.substring(4))) {
                if (!LegacyItems.empty(stack)) out.put(LegacyItems.id(stack), amount);
            }
        });
        return out;
    }

    private static void save() throws IOException {
        Path file = file();
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "gtnh_prices", ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(config));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static void set(String layer, String id, long amount) throws IOException {
        Map<String, Long> prices = switch (layer) {
            case "base" -> config.base;
            case "public" -> config.publicPrices;
            default -> config.manual;
        };
        if (id.isBlank() || id.length() > 200 || amount < 0 || amount > GluonStore.MAX_BALANCE) {
            throw new IllegalArgumentException("Цена или предмет вне диапазона");
        }
        if (amount > 0 && prices == config.publicPrices && prices.size() >= MAX_PUBLIC && !prices.containsKey(id)) {
            throw new IllegalArgumentException("Достигнут лимит публичных цен");
        }
        Long old = amount == 0 ? prices.remove(id) : prices.put(id, amount);
        try {
            save();
        } catch (IOException e) {
            if (old == null) prices.remove(id);
            else prices.put(id, old);
            throw e;
        }
        apply();
    }

    public static void blacklist(String machine, boolean disabled) throws IOException {
        if (disabled) config.disabledMachines.add(machine);
        else config.disabledMachines.remove(machine);
        save();
    }

    public static boolean calculate() {
        if (job != null) return false;
        job = new Job();
        return true;
    }

    public static String status() {
        return job == null ? "Цен: " + PriceRegistry.size()
            : job.calculation == null ? "Сбор рецептов: " + job.recipes.size() : "Расчёт цен…";
    }

    public static void tick() {
        Job work = job;
        if (work == null) return;
        if (work.calculation != null) {
            if (!work.calculation.isDone()) return;
            job = null;
            try {
                Result result = work.calculation.join();
                config.computed = result.prices;
                config.recipes = result.recipes;
                save();
                apply();
                CointUiMod.LOGGER.info("GTNH price calculation completed with {} entries", result.prices.size());
            } catch (IOException | RuntimeException e) {
                CointUiMod.LOGGER.warn("GTNH price calculation failed", e);
            }
            return;
        }

        for (int i = 0; i < CAPTURE_PER_TICK && work.recipes.size() < MAX_RECIPES; i++) {
            if (work.crafting.hasNext()) {
                Recipe recipe = fromCrafting(work.crafting.next());
                if (recipe != null && !work.disabled.contains(recipe.machine)) work.recipes.add(recipe);
            } else if (work.furnace.hasNext()) {
                var smelt = work.furnace.next();
                Recipe recipe = make(
                    "minecraft:furnace",
                    new Object[] { smelt.getKey() },
                    new ItemStack[] { smelt.getValue() },
                    null,
                    0L);
                if (recipe != null && !work.disabled.contains(recipe.machine)) work.recipes.add(recipe);
            } else if (work.gregtech != null && work.gregtech.capture(work)) {
                // One GT recipe was examined.
            } else {
                break;
            }
        }
        if (work.recipes.size() >= MAX_RECIPES
            || !work.crafting.hasNext() && !work.furnace.hasNext() && (work.gregtech == null || work.gregtech.done())) {
            Map<String, Long> base = resolveBase();
            config.manual.forEach((id, amount) -> { if (valid(id, amount)) base.put(id, amount); });
            work.calculation = CompletableFuture.supplyAsync(() -> resolve(work.recipes, base));
        }
    }

    private static Recipe fromCrafting(IRecipe recipe) {
        Object[] inputs;
        if (recipe instanceof ShapedRecipes shaped) inputs = shaped.recipeItems;
        else if (recipe instanceof ShapelessRecipes shapeless) inputs = shapeless.recipeItems.toArray();
        else if (recipe instanceof ShapedOreRecipe shaped) inputs = shaped.getInput();
        else if (recipe instanceof ShapelessOreRecipe shapeless) inputs = shapeless.getInput()
            .toArray();
        else return null;
        return make("minecraft:crafting", inputs, new ItemStack[] { recipe.getRecipeOutput() }, null, 0L);
    }

    private static Recipe make(String machine, Object[] in, ItemStack[] out, FluidStack[] fluid, long energy) {
        List<Need> wanted = new ArrayList<>();
        if (in != null) for (Object value : in) {
            if (value instanceof ItemStack stack && !LegacyItems.empty(stack)) {
                Need need = need(stack);
                if (need == null) return null;
                wanted.add(need);
            } else if (value instanceof List<?>list) {
                List<String> options = new ArrayList<>();
                for (Object part : list) if (part instanceof ItemStack stack && !LegacyItems.empty(stack)) {
                    Need need = need(stack);
                    if (need != null) options.addAll(need.options);
                }
                if (options.isEmpty()) return null;
                wanted.add(new Need(List.copyOf(options), 1));
            }
        }
        if (fluid != null) for (FluidStack stack : fluid) {
            if (stack != null && stack.amount > 0) {
                wanted.add(
                    new Need(
                        List.of(
                            "fluid:" + stack.getFluid()
                                .getName()),
                        stack.amount));
            }
        }
        if (wanted.isEmpty() || out == null || out.length == 0 || LegacyItems.empty(out[0])) return null;
        return new Recipe(
            machine,
            List.copyOf(wanted),
            List.of(new Output(LegacyItems.id(out[0]), out[0].stackSize)),
            energy);
    }

    private static Need need(ItemStack stack) {
        String id = LegacyItems.id(stack);
        if (id.isEmpty()) return null;
        if (stack.getItemDamage() != OreDictionary.WILDCARD_VALUE) return new Need(List.of(id), stack.stackSize);
        // Creative-tab subtype enumeration is client-only in 1.7.10.
        Set<String> options = new java.util.LinkedHashSet<>();
        options.add(id.substring(0, id.lastIndexOf('@')));
        for (int ore : OreDictionary.getOreIDs(stack)) {
            for (ItemStack variant : OreDictionary.getOres(OreDictionary.getOreName(ore))) {
                if (!LegacyItems.empty(variant) && variant.getItemDamage() != OreDictionary.WILDCARD_VALUE) {
                    options.add(LegacyItems.id(variant));
                }
            }
        }
        return new Need(List.copyOf(options), stack.stackSize);
    }

    private static Result resolve(List<Recipe> recipes, Map<String, Long> base) {
        Map<String, Long> prices = new HashMap<>(base);
        Map<String, String> source = new HashMap<>();
        for (int step = 0; step < 32; step++) {
            boolean changed = false;
            for (Recipe recipe : recipes) {
                long cost = cost(recipe, prices);
                if (cost <= 0L) continue;
                for (Output out : recipe.outputs) {
                    if (out.id.isEmpty() || base.containsKey(out.id)) continue;
                    long candidate = Math.max(1L, (cost + out.quantity - 1L) / out.quantity);
                    if (candidate < prices.getOrDefault(out.id, Long.MAX_VALUE)) {
                        prices.put(out.id, candidate);
                        source.put(out.id, recipe.machine);
                        changed = true;
                    }
                }
            }
            if (!changed) break;
        }
        base.keySet()
            .forEach(prices::remove);
        return new Result(prices, source);
    }

    private static long cost(Recipe recipe, Map<String, Long> prices) {
        long total = recipe.energy;
        for (Need need : recipe.inputs) {
            long best = Long.MAX_VALUE;
            for (String id : need.options) best = Math.min(best, prices.getOrDefault(id, Long.MAX_VALUE));
            if (best == Long.MAX_VALUE || best > (GluonStore.MAX_BALANCE - total) / need.amount) return 0L;
            total += best * need.amount;
        }
        return total;
    }

    private static final class GtCapture {

        private final Iterator<RecipeMap<?>> maps = RecipeMap.ALL_RECIPE_MAPS.values()
            .iterator();
        private Iterator<GTRecipe> current = List.<GTRecipe>of()
            .iterator();
        private String machine;

        boolean done() {
            return !current.hasNext() && !maps.hasNext();
        }

        boolean capture(Job work) {
            if (!current.hasNext()) {
                if (!maps.hasNext()) return false;
                RecipeMap<?> map = maps.next();
                machine = map.unlocalizedName;
                if (work.disabled.contains(machine)) return true;
                current = map.getAllRecipes()
                    .iterator();
                if (!current.hasNext()) return true;
            }
            GTRecipe src = current.next();
            if (!src.mEnabled || src.mHidden || src.mFakeRecipe || src.getOutputChance(0) < 10_000) return true;
            double used = (double) Math.max(0, src.mEUt) * Math.max(0, src.mDuration) * work.energy / 1_000_000D;
            long energy = Math.min(GluonStore.MAX_BALANCE, Math.round(used));
            Recipe recipe = make(machine, src.mInputs, src.mOutputs, src.mFluidInputs, energy);
            if (recipe != null) work.recipes.add(recipe);
            return true;
        }
    }

    public static void sendPublic(EntityPlayerMP player) {
        NBTTagCompound response = new NBTTagCompound();
        config.publicPrices.forEach((id, amount) -> { if (valid(id, amount)) response.setLong(id, amount); });
        CointNetwork.send(player, "publicPrices", response);
    }

    public static long publicPrice(String itemId) {
        return config.publicPrices.getOrDefault(itemId, 0L);
    }

    public static long unitPrice(String itemId) {
        long price = PriceRegistry.priceOf(itemId);
        if (price > 0L || !EconomyConfig.flatMode() || itemId == null) return price;
        int meta = itemId.lastIndexOf('@');
        return meta < 0 ? price : PriceRegistry.priceOf(itemId.substring(0, meta));
    }

    public static void send(EntityPlayerMP player, String filter, int page) {
        if (!player.canCommandSenderUseCommand(2, "coint")) return;
        String query = filter.toLowerCase(Locale.ROOT);
        List<PriceEntry> rows = PriceRegistry.entries(Integer.MAX_VALUE);
        if (!query.isBlank()) rows = rows.stream()
            .filter(
                r -> r.itemId()
                    .toLowerCase(Locale.ROOT)
                    .contains(query))
            .toList();
        int pages = Math.max(1, (rows.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pages - 1));
        NBTTagCompound response = new NBTTagCompound();
        response.setInteger("page", page);
        response.setInteger("pages", pages);
        response.setString("status", status());
        NBTTagList list = new NBTTagList();
        for (PriceEntry entry : rows.subList(page * PAGE_SIZE, Math.min((page + 1) * PAGE_SIZE, rows.size()))) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("id", entry.itemId());
            row.setLong("price", entry.price());
            row.setString("source", entry.source());
            row.setString("machine", entry.recipe());
            list.appendTag(row);
        }
        response.setTag("entries", list);
        CointNetwork.send(player, "prices", response);
    }

    public static void sendEconomy(EntityPlayerMP player) {
        if (!player.canCommandSenderUseCommand(2, "coint")) return;
        EconomySnapshot snapshot = EconomyManager.build(MinecraftServer.getServer());
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("supply", snapshot.moneySupply());
        tag.setLong("volume", snapshot.volume24h());
        tag.setInteger("accounts", snapshot.accounts());
        NBTTagList chart = new NBTTagList();
        for (long value : snapshot.chart()) chart.appendTag(new net.minecraft.nbt.NBTTagLong(value));
        tag.setTag("chart", chart);
        NBTTagList rows = new NBTTagList();
        for (EconomySnapshot.Transaction transaction : snapshot.transactions()) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("type", transaction.type());
            row.setString("from", transaction.from());
            row.setString("to", transaction.to());
            row.setLong("amount", transaction.amount());
            row.setString("reason", transaction.reason());
            rows.appendTag(row);
        }
        tag.setTag("entries", rows);
        CointNetwork.send(player, "economy", tag);
    }
}
