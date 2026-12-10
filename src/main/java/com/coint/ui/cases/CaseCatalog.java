package com.coint.ui.cases;

import com.coint.ui.CointUiMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraftforge.fml.loading.FMLPaths;

/** Bundled case catalog shared by the server (rolls) and the client (UI). */
public final class CaseCatalog {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile List<CaseDefinition> ALL = List.of();
    private static volatile boolean loaded;

    private CaseCatalog() {
    }

    /** Admin override written by {@code /coint cases create}; wins over the bundled JSON. */
    private static Path overridePath() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("cases.json");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        Root root = null;

        Path external = overridePath();
        if (external != null && Files.isRegularFile(external)) {
            try (Reader reader = Files.newBufferedReader(external, StandardCharsets.UTF_8)) {
                root = GSON.fromJson(reader, Root.class);
                CointUiMod.LOGGER.info("[Cases] using override {}", external);
            } catch (Throwable throwable) {
                CointUiMod.LOGGER.warn("[Cases] cannot read override {}: {}",
                        external, throwable.toString());
            }
        }

        if (root == null) {
            try (InputStream in = CaseCatalog.class.getResourceAsStream("/assets/coint_ui/cases.json")) {
                if (in == null) {
                    CointUiMod.LOGGER.warn("[Cases] cases.json is missing from the jar");
                    return;
                }
                try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    root = GSON.fromJson(reader, Root.class);
                }
            } catch (Throwable throwable) {
                CointUiMod.LOGGER.warn("[Cases] cannot load cases.json: {}", throwable.toString());
                return;
            }
        }
        if (root == null || root.cases == null) return;
        ALL = normalize(root.cases);
        CointUiMod.LOGGER.info("[Cases] loaded {} case(s)", ALL.size());
    }

    private static List<CaseDefinition> normalize(List<CaseDefinition> input) {
        List<CaseDefinition> list = new ArrayList<>();
        for (CaseDefinition def : input) {
            if (def == null || !def.usable()) continue;
            def.id = def.id.trim().toLowerCase(Locale.ROOT);
            if (byId(list, def.id) != null) continue;
            // Drop rewards whose item id is not present in this pack.
            def.pool.removeIf(reward -> reward == null || stack(reward.item, 1).isEmpty());
            if (def.pool.isEmpty()) continue;
            if (def.rolls <= 0) def.rolls = 1;
            list.add(def);
        }
        return List.copyOf(list);
    }

    public static void reload() {
        loaded = false;
        ALL = List.of();
        load();
    }

    /** Replaces the live catalog from a JSON document (network sync or admin edit). */
    public static synchronized void applyJson(String json) {
        if (json == null || json.isBlank()) return;
        try {
            Root root = GSON.fromJson(json, Root.class);
            if (root == null || root.cases == null) return;
            ALL = normalize(root.cases);
            loaded = true;
            CointUiMod.LOGGER.info("[Cases] catalog synced ({} case(s))", ALL.size());
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Cases] cannot apply catalog JSON: {}", throwable.toString());
        }
    }

    public static synchronized String toJson() {
        load();
        Root root = new Root();
        root.version = 1;
        root.cases = new ArrayList<>(ALL);
        return GSON.toJson(root);
    }

    /** Writes the live catalog to {@code config/coint_ui/cases.json}. */
    public static synchronized boolean save() {
        Path file = overridePath();
        if (file == null) return false;
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                writer.write(toJson());
            }
            CointUiMod.LOGGER.info("[Cases] saved override {}", file);
            return true;
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Cases] cannot save override: {}", throwable.toString());
            return false;
        }
    }

    /** Adds or replaces one case in the live catalog. */
    public static synchronized void put(CaseDefinition def) {
        if (def == null || !def.usable()) return;
        List<CaseDefinition> next = new ArrayList<>(ALL);
        next.removeIf(existing -> existing.id.equals(def.id));
        next.add(def);
        ALL = List.copyOf(next);
    }

    public static List<CaseDefinition> all() {
        load();
        // Strict tier order: basic -> industrial -> advanced -> elite -> legendary.
        // /coint cases create appends a recreated case to the end of the list, so sorting here
        // keeps the UI stable no matter which case was rebuilt last.
        List<CaseDefinition> ordered = new ArrayList<>(ALL);
        ordered.sort((a, b) -> Integer.compare(gradeRank(a.grade), gradeRank(b.grade)));
        return List.copyOf(ordered);
    }

    /** Display order of case grades (lower = earlier). */
    public static int gradeRank(String grade) {
        if (grade == null) return 0;
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> 1;
            case "rare" -> 2;
            case "epic" -> 3;
            case "legendary" -> 4;
            default -> 0;   // common / basic
        };
    }

    public static CaseDefinition byId(String id) {
        load();
        if (id == null) return null;
        String needle = id.trim().toLowerCase(Locale.ROOT);
        for (CaseDefinition def : ALL) {
            if (def.id.equals(needle)) return def;
        }
        return null;
    }

    public static ItemStack stack(String itemId, int count) {
        if (itemId == null || itemId.isBlank() || count <= 0) return ItemStack.EMPTY;
        try {
            ResourceLocation id = ResourceLocation.tryParse(itemId);
            if (id == null) return ItemStack.EMPTY;
            Item item = ForgeRegistries.ITEMS.getValue(id);
            if (item == null) return ItemStack.EMPTY;
            return new ItemStack(item, Math.min(count, 64));
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

    public static ItemStack icon(CaseDefinition def) {
        if (def == null) return ItemStack.EMPTY;
        ItemStack icon = stack(def.icon, 1);
        if (!icon.isEmpty()) return icon;
        for (CaseDefinition.Reward reward : def.pool) {
            ItemStack stack = stack(reward.item, 1);
            if (!stack.isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static int gradeColor(String grade) {
        if (grade == null) return 0xFF8FA4C8;
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> 0xFF2FE18A;
            case "rare" -> 0xFF62D7FF;
            case "epic" -> 0xFFBB63FF;
            case "legendary" -> 0xFFFFD166;
            default -> 0xFF8FA4C8;
        };
    }

    public static String gradeLabel(String grade) {
        if (grade == null) return "Обычный";
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> "Необычный";
            case "rare" -> "Редкий";
            case "epic" -> "Эпический";
            case "legendary" -> "Легендарный";
            default -> "Обычный";
        };
    }

    /** Reward tier: explicit value wins, otherwise derived from the drop chance. */
    public static String rewardRarity(CaseDefinition.Reward reward, int totalWeight) {
        if (reward == null) return "common";
        if (reward.rarity != null && !reward.rarity.isBlank()) {
            String explicit = reward.rarity.trim().toLowerCase(Locale.ROOT);
            if (explicit.equals("rare") || explicit.equals("legendary")) return explicit;
            return "common";
        }
        double chance = totalWeight <= 0 ? 0D : 100D * reward.weight / totalWeight;
        if (chance < 5D) return "legendary";
        if (chance < 9D) return "rare";
        return "common";
    }

    /** True when the pool defines at least one valid legendary reward (guarantee applies). */
    public static boolean hasLegendary(CaseDefinition def) {
        if (def == null) return false;
        int total = def.totalWeight();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward != null && reward.weight > 0
                    && "legendary".equals(rewardRarity(reward, total))
                    && !stack(reward.item, 1).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static String rewardLabel(String rarity) {
        if (rarity == null) return "Обычный";
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "rare" -> "Редкий";
            case "legendary" -> "Легендарный";
            default -> "Обычный";
        };
    }

    public static int rewardColor(String rarity) {
        if (rarity == null) return 0xFF8FA4C8;
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "rare" -> 0xFF62D7FF;
            case "legendary" -> 0xFFFFD166;
            default -> 0xFF8FA4C8;
        };
    }

    /** PNG name under textures/gui/cases for the case card art. */
    public static String artFile(CaseDefinition def) {
        if (def == null) return "basic";
        return switch (def.id) {
            case "scrap" -> "basic";
            case "industrial" -> "prom";
            case "advanced" -> "advanced";
            case "elite" -> "elite";
            case "legendary" -> "legendary";
            default -> switch (def.grade == null ? "common" : def.grade.toLowerCase(Locale.ROOT)) {
                case "uncommon" -> "prom";
                case "rare" -> "advanced";
                case "epic" -> "elite";
                case "legendary" -> "legendary";
                default -> "basic";
            };
        };
    }

    private static CaseDefinition byId(List<CaseDefinition> list, String id) {
        for (CaseDefinition def : list) {
            if (def.id.equals(id)) return def;
        }
        return null;
    }

    private static final class Root {
        int version = 1;
        List<CaseDefinition> cases;
    }
}
