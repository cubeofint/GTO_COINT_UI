package com.coint.ui.npc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;

import com.coint.ui.CointUiMod;
import com.coint.ui.forge.LegacyItems;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public final class ContractStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();
    private static final int MAX_CONTRACTS = 2_000;
    private static final int MAX_COUNT = 1_000_000;
    private static List<ContractDef> contracts = List.of();

    private ContractStore() {}

    private static final class Config {

        int version = 1;
        List<ContractDef> contracts = new ArrayList<>();
    }

    public static synchronized void reload() {
        Path file = CointUiMod.configDir()
            .resolve("coint_ui/contracts.json");
        try {
            if (!Files.isRegularFile(file)) {
                Config defaults = new Config();
                defaults.contracts = defaults();
                Files.createDirectories(file.getParent());
                Path temp = Files.createTempFile(file.getParent(), "contracts", ".tmp");
                try {
                    Files.writeString(temp, GSON.toJson(defaults));
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temp);
                }
            }
            Config config = GSON.fromJson(Files.readString(file), Config.class);
            if (config == null || config.contracts == null) throw new IllegalArgumentException("contracts");
            List<ContractDef> accepted = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (ContractDef def : config.contracts) {
                if (accepted.size() >= MAX_CONTRACTS) break;
                if (valid(def) && seen.add(def.id)) accepted.add(def);
            }
            contracts = List.copyOf(accepted);
        } catch (IOException | RuntimeException e) {
            CointUiMod.LOGGER.warn("Cannot load COINT NPC contracts: {}", e.getMessage());
            if (contracts.isEmpty()) contracts = defaults();
        }
    }

    public static List<ContractDef> offers(String npc, int era) {
        NpcKind kind = NpcKind.of(npc);
        return contracts.stream()
            .filter(d -> d.enabled && kind.matches(d.npc) && NpcTiers.index(d.minEra) <= era)
            .toList();
    }

    public static ContractDef get(String id) {
        for (ContractDef def : contracts) if (def.enabled && def.id.equals(id)) return def;
        return null;
    }

    private static boolean valid(ContractDef def) {
        if (def == null || def.id == null || !def.id.matches("[a-z0-9_]{1,64}") || !NpcKind.known(def.npc))
            return false;
        if (def.title == null || def.description == null || def.title.length() > 200 || def.description.length() > 500)
            return false;
        if (NpcTiers.index(def.minEra) < 0 || def.weight < 1 || def.weight > 10_000) return false;
        if (def.gluons < 0 || def.gluons > MAX_COUNT || def.xp < 0 || def.xp > MAX_COUNT) return false;
        if (def.requirements == null || def.requirements.isEmpty()
            || def.requirements.size() > 12
            || def.rewardItems == null
            || def.rewardItems.size() > 12) return false;
        for (ContractDef.Requirement req : def.requirements) {
            if (req == null || req.amount < 1 || req.amount > MAX_COUNT) return false;
            if (!isFluid(req) && parseStack(req.stack) == null && !isOre(req.stack)) return false;
            if (isFluid(req) && NpcQuests.fluid(req.fluid) == null) return false;
        }
        for (String reward : def.rewardItems) if (LegacyItems.empty(parseStack(reward))) return false;
        return def.gluons > 0 || def.xp > 0 || !def.rewardItems.isEmpty();
    }

    public static boolean isFluid(ContractDef.Requirement req) {
        return req.fluid != null && !req.fluid.isBlank();
    }

    public static boolean isOre(String id) {
        return id != null && id.startsWith("ore:");
    }

    public static ItemStack parseStack(String text) {
        if (text == null || text.isBlank() || text.length() > 8192) return null;
        if (!text.startsWith("{")) return LegacyItems.resolve(text, 1);
        try {
            return LegacyItems.read((NBTTagCompound) JsonToNBT.func_150315_a(text));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static List<ContractDef> defaults() {
        return List.of(
            item("engineer_stone", NpcKind.ENGINEER, "Камень для стройки", "minecraft:cobblestone", 64),
            item("engineer_wood", NpcKind.ENGINEER, "Партия досок", "minecraft:planks", 32),
            item("engineer_tools", NpcKind.ENGINEER, "Партия железа", "ore:ingotIron", 16),
            item("engineer_lv", NpcKind.ENGINEER, "Моторы низкого напряжения", "gtitem:Electric_Motor_LV", 4, "LV"),
            item("engineer_mv", NpcKind.ENGINEER, "Приводы среднего напряжения", "gtitem:Conveyor_Module_MV", 4, "MV"),
            item("chemist_sand", NpcKind.CHEMIST, "Кварцевый песок", "minecraft:sand", 48),
            item("chemist_glass", NpcKind.CHEMIST, "Стекло для колб", "minecraft:glass", 24),
            fluid("chemist_water", "Образец воды", "water", 4000),
            item("chemist_sulfur", NpcKind.CHEMIST, "Серная пыль", "ore:dustSulfur", 16, "LV"),
            item("chemist_carbon", NpcKind.CHEMIST, "Углеродное сырьё", "minecraft:coal", 16),
            item("geologist_gravel", NpcKind.GEOLOGIST, "Проба гравия", "minecraft:gravel", 48),
            item("geologist_coal", NpcKind.GEOLOGIST, "Каменный уголь", "minecraft:coal", 16),
            item("geologist_quartz", NpcKind.GEOLOGIST, "Образец кварца", "minecraft:quartz", 8),
            item("geologist_copper", NpcKind.GEOLOGIST, "Образец меди", "ore:oreCopper", 12, "LV"),
            item("geologist_tin", NpcKind.GEOLOGIST, "Образец олова", "ore:oreTin", 12, "LV"),
            item("witch_bone", NpcKind.WITCH, "Кости для исследований", "minecraft:bone", 16),
            item("witch_spider", NpcKind.WITCH, "Паучьи глаза", "minecraft:spider_eye", 8),
            item("witch_paper", NpcKind.WITCH, "Бумага для записей", "minecraft:paper", 24),
            item("witch_brew", NpcKind.WITCH, "Зелья для опытов", "minecraft:potion", 3),
            item("witch_ender", NpcKind.WITCH, "Жемчуг Края", "minecraft:ender_pearl", 4, "LV"));
    }

    private static ContractDef item(String id, NpcKind npc, String title, String stack, int amount) {
        return item(id, npc, title, stack, amount, "stone");
    }

    private static ContractDef item(String id, NpcKind npc, String title, String stack, int amount, String era) {
        ContractDef def = new ContractDef();
        def.id = id;
        def.npc = npc.id();
        def.origin = "SYSTEM";
        def.title = title;
        def.minEra = era;
        ContractDef.Requirement req = new ContractDef.Requirement();
        req.stack = stack;
        req.amount = amount;
        def.requirements.add(req);
        return def;
    }

    private static ContractDef fluid(String id, String title, String name, int amount) {
        ContractDef def = item(id, NpcKind.CHEMIST, title, "", amount);
        def.requirements.get(0).fluid = name;
        return def;
    }
}
