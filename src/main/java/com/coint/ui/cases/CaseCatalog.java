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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Bundled case catalog shared by the server (rolls) and the client (UI). */
public final class CaseCatalog {
    private static final Gson GSON = new GsonBuilder().create();
    private static volatile List<CaseDefinition> ALL = List.of();
    private static volatile boolean loaded;

    private CaseCatalog() {
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try (InputStream in = CaseCatalog.class.getResourceAsStream("/assets/coint_ui/cases.json")) {
            if (in == null) {
                CointUiMod.LOGGER.warn("[Cases] cases.json is missing from the jar");
                return;
            }
            Root root;
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                root = GSON.fromJson(reader, Root.class);
            }
            if (root == null || root.cases == null) return;
            List<CaseDefinition> list = new ArrayList<>();
            for (CaseDefinition def : root.cases) {
                if (def == null || !def.usable()) continue;
                def.id = def.id.trim().toLowerCase(Locale.ROOT);
                if (byId(list, def.id) != null) continue;
                // Drop rewards whose item id is not present in this pack.
                def.pool.removeIf(reward -> reward == null || stack(reward.item, 1).isEmpty());
                if (def.pool.isEmpty()) continue;
                if (def.rolls <= 0) def.rolls = 1;
                list.add(def);
            }
            ALL = List.copyOf(list);
            CointUiMod.LOGGER.info("[Cases] loaded {} case(s)", ALL.size());
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Cases] cannot load cases.json: {}", throwable.toString());
        }
    }

    public static void reload() {
        loaded = false;
        ALL = List.of();
        load();
    }

    public static List<CaseDefinition> all() {
        load();
        return ALL;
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
        if (grade == null) return "ОБЫЧНЫЙ";
        return switch (grade.toLowerCase(Locale.ROOT)) {
            case "uncommon" -> "НЕОБЫЧНЫЙ";
            case "rare" -> "РЕДКИЙ";
            case "epic" -> "ЭПИЧЕСКИЙ";
            case "legendary" -> "ЛЕГЕНДАРНЫЙ";
            default -> "ОБЫЧНЫЙ";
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

    public static String rewardLabel(String rarity) {
        if (rarity == null) return "ОБЫЧНЫЙ";
        return switch (rarity.toLowerCase(Locale.ROOT)) {
            case "rare" -> "РЕДКИЙ";
            case "legendary" -> "ЛЕГЕНДАРНЫЙ";
            default -> "ОБЫЧНЫЙ";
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
        List<CaseDefinition> cases;
    }
}
