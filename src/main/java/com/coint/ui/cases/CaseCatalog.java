package com.coint.ui.cases;

import com.coint.ui.CointUiMod;
import com.coint.ui.playerinfo.Privilege;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    public static final String KIND_ITEM = "item";
    public static final String KIND_COSMETIC = "cosmetic";
    public static final String KIND_PRIVILEGE = "privilege";
    public static final String[] RARITIES = {"common", "uncommon", "rare", "epic", "legendary", "mystical"};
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
            if (def.pool == null) def.pool = new ArrayList<>();
            for (CaseDefinition.Reward reward : def.pool) normalizeReward(reward);
            // Drop rewards whose item id is not present in this pack / invalid kind data.
            def.pool.removeIf(reward -> reward == null || !isValidReward(reward));
            if (def.rolls <= 0) def.rolls = 1;
            list.add(def);
        }
        list.sort(orderComparator());
        return List.copyOf(list);
    }

    /** Canonical reward kind: item, cosmetic or privilege. Handles legacy paper privileges. */
    public static String rewardKind(CaseDefinition.Reward reward) {
        if (reward == null) return KIND_ITEM;
        String raw = reward.kind == null ? "" : reward.kind.trim().toLowerCase(Locale.ROOT);
        if (KIND_PRIVILEGE.equals(raw) || KIND_COSMETIC.equals(raw) || KIND_ITEM.equals(raw)) return raw;
        if (reward.item != null && reward.item.startsWith("coint_cosmetics:")) return KIND_COSMETIC;
        if (isLegacyPrivilege(reward)) return KIND_PRIVILEGE;
        return KIND_ITEM;
    }

    public static String cosmeticIdOf(CaseDefinition.Reward reward) {
        if (reward == null || reward.item == null) return null;
        if (!reward.item.startsWith("coint_cosmetics:")) return null;
        return reward.item.substring("coint_cosmetics:".length());
    }

    public static String normalizePrivilegeKey(String value) {
        if (value == null) return "";
        String key = value.trim().toLowerCase(Locale.ROOT);
        if (key.startsWith("group.")) key = key.substring("group.".length());
        if (key.isEmpty()) return "";
        Privilege privilege = Privilege.of(key);
        if (privilege != Privilege.PLAYER) return privilege.name().toLowerCase(Locale.ROOT);
        return "";
    }

    public static String privilegeLabel(String key) {
        Privilege privilege = Privilege.of(key);
        return privilege == Privilege.PLAYER ? key : privilege.label;
    }

    public static boolean isKnownPrivilege(String key) {
        return !normalizePrivilegeKey(key).isEmpty();
    }

    public static String privilegeDisplayNbt(String key, int days) {
        String label = privilegeLabel(normalizePrivilegeKey(key).isEmpty() ? key : normalizePrivilegeKey(key));
        String when;
        if (days <= 0) when = "навсегда";
        else if (days == 30) when = "на месяц";
        else {
            int mod100 = days % 100;
            int mod10 = days % 10;
            String word = (mod100 >= 11 && mod100 <= 14) ? "дней"
                    : mod10 == 1 ? "день" : mod10 >= 2 && mod10 <= 4 ? "дня" : "дней";
            when = "на " + days + " " + word;
        }
        JsonObject text = new JsonObject();
        text.addProperty("text", "Привилегия \"" + label + "\" " + when);
        CompoundTag tag = new CompoundTag();
        tag.putInt("RepairCost", 0);
        CompoundTag display = new CompoundTag();
        display.putString("Name", GSON.toJson(text));
        tag.put("display", display);
        return tag.toString();
    }

    private static boolean isLegacyPrivilege(CaseDefinition.Reward reward) {
        if (reward == null || reward.item == null || !"minecraft:paper".equals(reward.item)) return false;
        return !legacyPrivilegeKey(reward.nbt).isEmpty();
    }

    /** Extracts "Quantum" out of a legacy paper reward named «Привилегия "Quantum" на месяц». */
    public static String legacyPrivilegeKey(String nbt) {
        if (nbt == null || nbt.isBlank()) return "";
        try {
            CompoundTag tag = TagParser.parseTag(nbt);
            String nameJson = tag.getCompound("display").getString("Name");
            String text = nameJson;
            try {
                var component = net.minecraft.network.chat.Component.Serializer.fromJson(nameJson);
                if (component != null) text = component.getString();
            } catch (Throwable ignored) {
                text = nameJson.replace("\\\"", "\"");
            }
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("Привилегия\\s*\"([^\"]+)\"").matcher(text == null ? "" : text);
            if (!m.find()) return "";
            return normalizePrivilegeKey(m.group(1));
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static int legacyPrivilegeDays(String nbt) {
        if (nbt == null || nbt.isBlank()) return 30;
        String low = nbt.toLowerCase(Locale.ROOT);
        if (low.contains("навсегда")) return 0;
        if (low.contains("месяц")) return 30;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("на\\s+(\\d+)\\s+д").matcher(low);
        if (m.find()) {
            try { return Math.max(1, Math.min(3650, Integer.parseInt(m.group(1)))); } catch (Throwable ignored) { }
        }
        return 30;
    }

    public static void normalizeReward(CaseDefinition.Reward reward) {
        if (reward == null) return;
        String kind = rewardKind(reward);
        if (KIND_PRIVILEGE.equals(kind)) {
            String key = normalizePrivilegeKey(reward.privilege);
            boolean legacy = (reward.privilege == null || reward.privilege.isBlank())
                    && (reward.kind == null || reward.kind.isBlank());
            if (key.isEmpty()) key = legacyPrivilegeKey(reward.nbt);
            if (key.isEmpty()) {
                reward.kind = KIND_ITEM;
                return;
            }
            if (legacy) reward.days = legacyPrivilegeDays(reward.nbt);
            if (reward.days < 0) reward.days = 0;
            if (reward.days > 3650) reward.days = 3650;
            reward.kind = KIND_PRIVILEGE;
            reward.privilege = key;
            reward.item = "minecraft:paper";
            reward.nbt = privilegeDisplayNbt(key, reward.days);
            reward.min = 1;
            reward.max = 1;
        } else if (KIND_COSMETIC.equals(kind)) {
            reward.kind = KIND_COSMETIC;
            reward.nbt = "";
            reward.min = 1;
            reward.max = 1;
        } else {
            reward.kind = KIND_ITEM;
        }
    }

    public static boolean isValidReward(CaseDefinition.Reward reward) {
        if (reward == null || reward.weight <= 0) return false;
        if (reward.min < 1 || reward.max < reward.min) return false;
        String kind = rewardKind(reward);
        if (KIND_PRIVILEGE.equals(kind)) {
            return isKnownPrivilege(reward.privilege) && reward.days >= 0 && reward.days <= 3650;
        }
        if (KIND_COSMETIC.equals(kind)) {
            String cosmeticId = cosmeticIdOf(reward);
            return cosmeticId != null && !cosmeticId.isBlank() && !stack(reward.item, 1).isEmpty();
        }
        if (reward.max > 64) return false;
        return !stack(reward.item, 1).isEmpty();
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
        String kind = rewardKind(reward);
        if (KIND_PRIVILEGE.equals(kind)) {
            ItemStack stack = new ItemStack(Items.PAPER);
            String nbt = reward.nbt == null || reward.nbt.isBlank()
                    ? privilegeDisplayNbt(reward.privilege, reward.days) : reward.nbt;
            try {
                stack.setTag(TagParser.parseTag(nbt));
            } catch (Throwable t) {
                try {
                    stack.setTag(TagParser.parseTag(privilegeDisplayNbt(reward.privilege, reward.days)));
                } catch (Throwable ignored) { }
            }
            return stack;
        }
        ItemStack stack = stack(reward.item, count);
        if (stack.isEmpty() || reward.nbt == null || reward.nbt.isBlank()) return stack;
        try {
            var tag = TagParser.parseTag(reward.nbt);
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
                    && !stack(reward, 1).isEmpty()) {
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

    /** Snapshot sent to the graphical case editor (OP 2). */
    public static String editorJson() {
        return toJson();
    }

    /** Client-side parse of the editor snapshot; never mutates the live catalog. */
    public static List<CaseDefinition> parseEditor(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            Root root = GSON.fromJson(json, Root.class);
            if (root == null || root.cases == null) return List.of();
            List<CaseDefinition> out = new ArrayList<>();
            for (CaseDefinition def : root.cases) {
                if (def == null) continue;
                if (def.pool == null) def.pool = new ArrayList<>();
                out.add(def);
            }
            return out;
        } catch (Throwable ignored) {
            return List.of();
        }
    }

    public static boolean isCaseGrade(String grade) {
        if (grade == null) return false;
        return switch (grade.trim().toLowerCase(Locale.ROOT)) {
            case "common", "uncommon", "rare", "epic", "legendary", "mystical" -> true;
            default -> false;
        };
    }

    /**
     * Validates and applies the graphical case editor payload. All cases in the payload must
     * already exist in the catalog; fields not editable in the editor keep their server values.
     */
    public static synchronized List<String> applyEditor(String json) {
        List<String> errors = new ArrayList<>();
        Root root;
        try {
            root = GSON.fromJson(json == null ? "" : json, Root.class);
        } catch (Throwable t) {
            errors.add("Некорректный JSON редактора");
            return errors;
        }
        if (root == null || root.cases == null || root.cases.isEmpty()) {
            errors.add("Пустой список кейсов");
            return errors;
        }
        List<CaseDefinition> current = all();
        List<CaseDefinition> updated = new ArrayList<>();
        for (CaseDefinition in : root.cases) {
            if (in == null || in.id == null || in.id.isBlank()) {
                errors.add("Кейс без id");
                continue;
            }
            String id = in.id.trim().toLowerCase(Locale.ROOT);
            CaseDefinition cur = byId(current, id);
            if (cur == null) {
                errors.add("Неизвестный кейс: " + id);
                continue;
            }
            String name = in.name == null ? "" : in.name.trim();
            if (name.isEmpty()) {
                errors.add("Кейс " + id + ": пустое отображаемое название");
            } else if (name.length() > 64) {
                errors.add("Кейс " + id + ": название длиннее 64 символов");
            }
            String grade = in.grade == null ? "" : in.grade.trim().toLowerCase(Locale.ROOT);
            if (!isCaseGrade(grade)) {
                errors.add("Кейс " + id + ": недопустимая редкость кейса");
            }
            List<CaseDefinition.Reward> pool = new ArrayList<>();
            List<CaseDefinition.Reward> srcPool = in.pool == null ? List.of() : in.pool;
            if (srcPool.isEmpty()) errors.add("Кейс " + id + ": пустой пул наград");
            if (srcPool.size() > 200) errors.add("Кейс " + id + ": слишком много наград (макс. 200)");
            for (int i = 0; i < srcPool.size(); i++) {
                CaseDefinition.Reward r = srcPool.get(i);
                String where = "Кейс " + id + ", награда " + (i + 1) + ": ";
                if (r == null) {
                    errors.add(where + "пустая запись");
                    continue;
                }
                CaseDefinition.Reward out = r.copy();
                String kind = rewardKind(out);
                if (!KIND_ITEM.equals(kind) && !KIND_COSMETIC.equals(kind) && !KIND_PRIVILEGE.equals(kind)) {
                    errors.add(where + "неизвестный тип награды " + kind);
                    continue;
                }
                String rarity = out.rarity == null ? "" : out.rarity.trim().toLowerCase(Locale.ROOT);
                if (rarity.isEmpty()) {
                    rarity = "common";
                }
                boolean rarityOk = false;
                for (String allowed : RARITIES) if (allowed.equals(rarity)) rarityOk = true;
                if (!rarityOk) {
                    errors.add(where + "недопустимая редкость лута " + rarity);
                    continue;
                }
                out.rarity = rarity;
                if (out.weight < 1 || out.weight > 1_000_000) {
                    errors.add(where + "вес должен быть 1..1 000 000");
                    continue;
                }
                if (KIND_PRIVILEGE.equals(kind)) {
                    String key = normalizePrivilegeKey(out.privilege);
                    if (key.isEmpty()) {
                        errors.add(where + "не выбрана привилегия");
                        continue;
                    }
                    if (out.days < 0 || out.days > 3650) {
                        errors.add(where + "срок привилегии должен быть 0..3650 дней");
                        continue;
                    }
                    out.kind = KIND_PRIVILEGE;
                    out.privilege = key;
                    out.days = out.days == 0 ? 0 : out.days;
                    out.item = "minecraft:paper";
                    out.nbt = privilegeDisplayNbt(key, out.days);
                    out.min = 1;
                    out.max = 1;
                } else if (KIND_COSMETIC.equals(kind)) {
                    String cid = cosmeticIdOf(out);
                    if (cid == null || cid.isBlank() || stack(out.item, 1).isEmpty()) {
                        errors.add(where + "не выбрана косметика");
                        continue;
                    }
                    out.kind = KIND_COSMETIC;
                    out.item = "coint_cosmetics:" + cid;
                    out.nbt = "";
                    out.min = 1;
                    out.max = 1;
                } else {
                    if (stack(out.item, 1).isEmpty()) {
                        errors.add(where + "не выбран предмет");
                        continue;
                    }
                    if (out.min < 1 || out.max < out.min || out.max > 64) {
                        errors.add(where + "количество должно быть 1..64 (min ≤ max)");
                        continue;
                    }
                    if (out.nbt != null && !out.nbt.isBlank()) {
                        try {
                            TagParser.parseTag(out.nbt);
                        } catch (Throwable t) {
                            errors.add(where + "некорректный NBT");
                            continue;
                        }
                    }
                    out.kind = KIND_ITEM;
                }
                if (!isValidReward(out)) {
                    errors.add(where + "некорректная награда");
                    continue;
                }
                pool.add(out);
            }
            CaseDefinition next = new CaseDefinition();
            next.id = cur.id;
            next.name = name;
            next.grade = grade;
            next.icon = cur.icon;
            next.image = cur.image;
            next.hidden = cur.hidden;
            next.order = cur.order;
            next.rolls = cur.rolls;
            next.pool = pool;
            updated.add(next);
        }
        if (!errors.isEmpty()) return errors;
        ALL = normalize(updated);
        loaded = true;
        if (!save()) errors.add("Не удалось записать config/coint_ui/cases.json");
        return errors;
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
