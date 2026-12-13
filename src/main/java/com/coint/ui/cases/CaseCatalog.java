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
    /**
     * Fixed case roster and display order. The set never changes; only the rewards
     * inside are editable, so a mistyped id cannot push the real cases away.
     */
    public static final java.util.List<String> CANONICAL_ORDER =
            List.of("scrap", "industrial", "advanced", "elite", "legendary");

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
            if (def.rolls <= 0) def.rolls = 1;
            list.add(def);
        }
        list.sort(orderComparator());
        return List.copyOf(list);
    }

    /** Custom {@code order} first (ascending), then the canonical roster, then id. */
    private static java.util.Comparator<CaseDefinition> orderComparator() {
        return java.util.Comparator
                .comparingInt((CaseDefinition def) -> def.order >= 0 ? def.order : 1000 + canonicalRank(def.id))
                .thenComparingInt(def -> canonicalRank(def.id))
                .thenComparing(def -> def.id);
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

    /** Folder where {@code /coint cases export} writes {@code out_case_<id>.json}. */
    public static Path overrideDir() {
        Path file = overridePath();
        return file == null ? null : file.getParent();
    }

    /**
     * Exports cases to {@code config/coint_ui}.
     * <ul>
     *     <li>{@code id == null} - one {@code out_cases_all_<stamp>.json} with the whole roster;</li>
     *     <li>{@code id} - one {@code out_case_<id>_<stamp>.json}.</li>
     * </ul>
     * Returns the number of cases written (0 when the id is unknown).
     */
    public static synchronized int export(String id) throws Exception {
        Path dir = overrideDir();
        if (dir == null) throw new IllegalStateException("config dir is unavailable");
        Files.createDirectories(dir);
        String stamp = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));

        if (id == null) {
            Root root = new Root();
            root.cases = new ArrayList<>(all());
            Path target = dir.resolve("out_cases_all_" + stamp + ".json");
            try (Writer writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
                writer.write(GSON.toJson(root));
            }
            CointUiMod.LOGGER.info("[Cases] exported {}", target);
            return root.cases.size();
        }

        for (CaseDefinition def : all()) {
            if (!def.id.equalsIgnoreCase(id)) continue;
            Root root = new Root();
            root.cases = new ArrayList<>();
            root.cases.add(def);
            Path target = dir.resolve("out_case_" + def.id + "_" + stamp + ".json");
            try (Writer writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
                writer.write(GSON.toJson(root));
            }
            CointUiMod.LOGGER.info("[Cases] exported {}", target);
            return 1;
        }
        return 0;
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
        List<CaseDefinition> ordered = new ArrayList<>(ALL);
        ordered.sort(orderComparator());
        return List.copyOf(ordered);
    }

    /** Cases shown in the menu: hidden cards are filtered out and custom order applies. */
    public static List<CaseDefinition> visible() {
        List<CaseDefinition> list = new ArrayList<>();
        for (CaseDefinition def : all()) {
            if (!def.hidden) list.add(def);
        }
        return List.copyOf(list);
    }

    /** Position in the fixed roster; unknown ids sort after every canonical case. */
    public static int canonicalRank(String id) {
        int index = CANONICAL_ORDER.indexOf(id == null ? "" : id);
        return index < 0 ? CANONICAL_ORDER.size() : index;
    }

    public static boolean isCanonical(String id) {
        return id != null && CANONICAL_ORDER.contains(id);
    }

    /** Removes a non-canonical case from the live catalog (cleanup after a typo). */
    public static synchronized boolean remove(String id) {
        if (id == null || isCanonical(id)) return false;
        List<CaseDefinition> next = new ArrayList<>(ALL);
        boolean removed = next.removeIf(def -> id.equalsIgnoreCase(def.id));
        if (removed) ALL = List.copyOf(next);
        return removed;
    }

    /** Display order of case grades (lower = earlier). */
    public static int gradeRank(String grade) {
        if (grade == null) return 0;
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> 1;
            case "rare" -> 2;
            case "epic" -> 3;
            case "legendary" -> 4;
            case "mystical" -> 5;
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

    /** Builds the reward stack including its stored SNBT (shulker contents, custom name). */
    public static ItemStack stack(CaseDefinition.Reward reward, int count) {
        if (reward == null) return ItemStack.EMPTY;
        ItemStack stack = stack(reward.item, count);
        if (stack.isEmpty() || reward.nbt == null || reward.nbt.isBlank()) return stack;
        try {
            var tag = net.minecraft.nbt.TagParser.parseTag(reward.nbt);
            stack.setTag(tag);
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[Cases] bad NBT for {}: {}", reward.item, t.toString());
        }
        return stack;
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

    /** Live case by id (case-insensitive), or null. */
    public static CaseDefinition find(String id) {
        if (id == null || id.isBlank()) return null;
        for (CaseDefinition def : all()) {
            if (def.id.equalsIgnoreCase(id)) return def;
        }
        return null;
    }

    public static int gradeColor(String grade) {
        if (grade == null) return 0xFF8FA4C8;
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> 0xFF2E9E5B;
            case "rare" -> 0xFF4F6FA8;
            case "epic" -> 0xFF9E4FA8;
            case "legendary" -> 0xFFC05A5A;
            case "mystical" -> 0xFFC9A45C;
            default -> 0xFF6E6E6E;
        };
    }

    public static String gradeLabel(String grade) {
        if (grade == null) return "Обычный";
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> "Необычный";
            case "rare" -> "Редкий";
            case "epic" -> "Эпический";
            case "legendary" -> "Легендарный";
            case "mystical" -> "Мифический";
            default -> "Обычный";
        };
    }

    /** Reward tier: explicit value wins, otherwise derived from the drop chance. */
    public static String rewardRarity(CaseDefinition.Reward reward, int totalWeight) {
        if (reward == null) return "common";
        if (reward.rarity != null && !reward.rarity.isBlank()) {
            String explicit = reward.rarity.trim().toLowerCase(Locale.ROOT);
            return switch (explicit) {
                case "uncommon", "rare", "epic", "legendary", "mystical" -> explicit;
                default -> "common";
            };
        }
        double chance = totalWeight <= 0 ? 0D : 100D * reward.weight / totalWeight;
        if (chance < 1.5D) return "mystical";
        if (chance < 5D) return "legendary";
        if (chance < 15D) return "epic";
        if (chance < 35D) return "rare";
        if (chance < 60D) return "uncommon";
        return "common";
    }

    /** The guarantee only targets the top tier. */
    public static final String GUARANTEE_RARITY = "mystical";

    /** True when the pool defines at least one valid mystical reward (guarantee applies). */
    public static boolean hasLegendary(CaseDefinition def) {
        if (def == null) return false;
        int total = def.totalWeight();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward != null && reward.weight > 0
                    && GUARANTEE_RARITY.equals(rewardRarity(reward, total))
                    && !stack(reward.item, 1).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static String rewardLabel(String rarity) {
        if (rarity == null) return "Обычный";
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> "Необычный";
            case "rare" -> "Редкий";
            case "epic" -> "Эпический";
            case "legendary" -> "Легендарный";
            case "mystical" -> "Мифический";
            default -> "Обычный";
        };
    }

    public static int rewardColor(String rarity) {
        if (rarity == null) return 0xFF9AA6B8;
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> 0xFF2E9E5B;
            case "rare" -> 0xFF4F6FA8;
            case "epic" -> 0xFF9E4FA8;
            case "legendary" -> 0xFFC05A5A;
            case "mystical" -> 0xFFC9A45C;
            default -> 0xFF6E6E6E;
        };
    }

    /** Legendary or better: the pity counter guarantees one of these. */
    public static boolean isHighTier(String rarity) {
        return "legendary".equals(rarity) || "mystical".equals(rarity);
    }

    /** PNG name under textures/gui/cases for the case card art. */
    public static String artFile(CaseDefinition def) {
        if (def == null) return "basic";
        if (def.image != null && !def.image.isBlank()) {
            String image = def.image.trim();
            if (image.endsWith(".png")) image = image.substring(0, image.length() - 4);
            return image;
        }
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
                case "mystical" -> "legendary";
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
