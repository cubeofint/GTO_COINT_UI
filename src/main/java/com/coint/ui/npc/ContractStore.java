package com.coint.ui.npc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Server-side store for the editable contract pool.
 *
 * <p>The first run exports every code-defined built-in variant into
 * {@code config/coint_ui/contracts.json}; from then on the JSON is the source of truth. The code
 * pools stay as a fallback if the file is missing or broken.</p>
 */
public final class ContractStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("coint_ui/contracts.json");

    private static List<ContractDef> contracts = new ArrayList<>();
    private static boolean loaded;

    private ContractStore() {}

    public static final class Payload {
        public List<ContractDef> contracts = new ArrayList<>();
    }

    /* ---------------------------------------------------------------- load */

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        if (!Files.exists(FILE)) {
            contracts = NpcContracts.seedContracts();
            writeFile(payloadJson());
            return;
        }
        try {
            String json = Files.readString(FILE, StandardCharsets.UTF_8);
            Payload payload = GSON.fromJson(json, Payload.class);
            if (payload == null || payload.contracts == null) throw new JsonSyntaxException("empty file");
            contracts = payload.contracts;
            for (ContractDef def : contracts) repair(def);
            if (mergeEarlyBuiltins(contracts)) writeFile(payloadJson());
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] contracts.json is broken ({}), using built-ins", t.toString());
            contracts = NpcContracts.seedContracts();
        }
    }

    public static synchronized void reload() {
        loaded = false;
        ensureLoaded();
    }

    /** Pretty JSON for the admin UI. */
    public static synchronized String json() {
        ensureLoaded();
        return payloadJson();
    }

    private static String payloadJson() {
        Payload payload = new Payload();
        payload.contracts = contracts;
        return GSON.toJson(payload);
    }

    private static void writeFile(String json) {
        try {
            Files.createDirectories(FILE.getParent());
            Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            Files.writeString(temp, json, StandardCharsets.UTF_8);
            Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            com.coint.ui.CointUiMod.LOGGER.error("[COINT] cannot write contracts.json", e);
        }
    }

    /** Repairs SNBT stacks whose count overflowed the byte field (early 1.8.0 seed). */
    private static void repair(ContractDef def) {
        if (def == null) return;
        if (def.requirements != null) {
            for (ContractDef.Requirement req : def.requirements) {
                if (req.stack != null && !req.stack.isBlank()) {
                    req.stack = repairStack(req.stack);
                }
            }
        }
        if (def.rewardItems != null) {
            for (int i = 0; i < def.rewardItems.size(); i++) {
                String snbt = def.rewardItems.get(i);
                if (snbt != null && !snbt.isBlank()) {
                    def.rewardItems.set(i, repairStack(snbt));
                }
            }
        }
    }

    /**
     * One-time migration for installations that already have {@code contracts.json}: append the
     * new STONE/STEAM built-ins while keeping every existing admin edit and custom entry intact.
     */
    private static boolean mergeEarlyBuiltins(List<ContractDef> list) {
        for (ContractDef def : list) {
            if (def == null) continue;
            if (def.isSystem() && ("STONE".equalsIgnoreCase(def.minEra)
                    || "STEAM".equalsIgnoreCase(def.minEra))) {
                return false;
            }
        }
        List<ContractDef> early = NpcContracts.seedEarlyContracts();
        if (early.isEmpty()) return false;
        java.util.Set<String> ids = new java.util.HashSet<>();
        java.util.Set<String> sigs = new java.util.HashSet<>();
        for (ContractDef def : list) {
            if (def == null) continue;
            if (def.id != null) ids.add(def.id);
            sigs.add(defSignature(def));
        }
        boolean added = false;
        for (ContractDef def : early) {
            String sig = defSignature(def);
            if (!sigs.add(sig)) continue;
            String id = def.id;
            int suffix = 2;
            while (!ids.add(id)) id = def.id + "_" + (suffix++);
            def.id = id;
            list.add(def);
            added = true;
        }
        return added;
    }

    private static String defSignature(ContractDef def) {
        StringBuilder sb = new StringBuilder();
        sb.append(def.npc == null ? "" : def.npc.toLowerCase(java.util.Locale.ROOT))
                .append('|').append(def.kind == null ? "" : def.kind)
                .append('|').append(def.minEra == null ? "" : def.minEra)
                .append('|').append(def.xp).append(':').append(def.gluons);
        if (def.requirements != null) {
            for (ContractDef.Requirement req : def.requirements) {
                if (req == null) continue;
                sb.append('|').append(req.fluid == null ? "" : req.fluid)
                        .append(':').append(req.stack == null ? "" : req.stack)
                        .append(':').append(req.amount);
            }
        }
        return sb.toString();
    }

    private static String repairStack(String snbt) {
        if (parseStack(snbt) != null && !parseStack(snbt).isEmpty()) return snbt;
        try {
            CompoundTag tag = TagParser.parseTag(snbt);
            String id = tag.getString("id");
            net.minecraft.world.item.Item item =
                    ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (item == null || item == net.minecraft.world.item.Items.AIR) return "";
            ItemStack stack = new ItemStack(item);
            if (tag.contains("tag", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                stack.setTag(tag.getCompound("tag"));
            }
            return NpcContracts.snbt(stack.copyWithCount(1));
        } catch (Throwable ignored) {
            return "";
        }
    }

    /* ---------------------------------------------------------------- save */

    /** Validates and replaces the whole pool. Returns human-readable errors (empty = saved). */
    public static synchronized List<String> saveJson(String json) {
        ensureLoaded();
        List<String> errors = new ArrayList<>();
        Payload payload;
        try {
            payload = GSON.fromJson(json, Payload.class);
        } catch (Throwable t) {
            errors.add("JSON не разобран: " + t.getMessage());
            return errors;
        }
        if (payload == null || payload.contracts == null) {
            errors.add("Пустой файл контрактов.");
            return errors;
        }
        List<ContractDef> clean = new ArrayList<>();
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (ContractDef def : payload.contracts) {
            if (def == null) continue;
            String error = validate(def, ids);
            if (error != null) errors.add(error);
            else clean.add(def);
        }
        if (!errors.isEmpty()) return errors;
        contracts = clean;
        writeFile(payloadJson());
        return errors;
    }

    private static String validate(ContractDef def, java.util.Set<String> ids) {
        String who = def.id == null || def.id.isBlank() ? "без id" : def.id;
        if (def.id == null || def.id.isBlank()) return "Контракт без id.";
        if (!ids.add(def.id)) return "Дублируется id: " + def.id;
        if (!"*".equals(def.npc) && !NpcKind.known(def.npc)) return who + ": неизвестный NPC.";
        if (def.title != null && def.title.length() > 120) return who + ": название длиннее 120.";
        if (def.description != null && def.description.length() > 500) return who + ": описание длиннее 500.";
        if (def.xp < 0 || def.xp > 1_000_000) return who + ": XP вне 0..1 000 000.";
        if (def.gluons < 0 || def.gluons > 1_000_000) return who + ": глюоны вне 0..1 000 000.";
        if (def.requirements == null || def.requirements.isEmpty()) return who + ": нет условий.";
        if (def.requirements.size() > 16) return who + ": больше 16 условий.";
        for (ContractDef.Requirement req : def.requirements) {
            if (req.amount < 1 || req.amount > 1_000_000) return who + ": количество вне 1..1 000 000.";
            boolean fluid = req.fluid != null && !req.fluid.isBlank();
            boolean item = req.stack != null && !req.stack.isBlank();
            if (fluid == item) return who + ": условие должно быть либо предметом, либо жидкостью.";
            if (fluid && !NpcContracts.fluidExists(req.fluid)) return who + ": неизвестная жидкость " + req.fluid;
            if (item && parseStack(req.stack).isEmpty()) return who + ": битый предмет " + req.stack;
        }
        if (def.rewardItems != null) {
            if (def.rewardItems.size() > 8) return who + ": больше 8 наград-предметов.";
            for (String snbt : def.rewardItems) {
                if (parseStack(snbt).isEmpty()) return who + ": битая награда " + snbt;
            }
        }
        return null;
    }

    /* --------------------------------------------------------------- offers */

    /** Enabled JSON contracts for the NPC/era, with the code pool as a fallback. */
    public static synchronized List<NpcContracts.Proto> offers(NpcKind kind, int era) {
        ensureLoaded();
        List<NpcContracts.Proto> out = new ArrayList<>();
        for (ContractDef def : contracts) {
            if (def == null || !def.enabled) continue;
            if (!"*".equals(def.npc) && !kind.id().equalsIgnoreCase(def.npc)) continue;
            if (def.requirements == null || def.requirements.isEmpty()) continue;
            int min = NpcTiers.index(def.minEra);
            if (min < 0) min = 0;
            if (min > era) continue;
            NpcContracts.Proto proto = toProto(def, min);
            if (proto != null) out.add(proto);
        }
        if (contracts.isEmpty()) out.addAll(NpcContracts.builtinOffers(kind, era));
        return out;
    }

    private static NpcContracts.Proto toProto(ContractDef def, int min) {
        List<NpcContracts.Line> lines = new ArrayList<>();
        for (ContractDef.Requirement req : def.requirements) {
            if (req.fluid != null && !req.fluid.isBlank()) {
                String cell = NpcContracts.cellFor(req.amount);
                if (cell == null || !NpcContracts.fluidExists(req.fluid)) continue;
                lines.add(new NpcContracts.Line(cell, req.fluid, req.amount));
            } else {
                ItemStack stack = parseStack(req.stack);
                if (stack.isEmpty()) continue;
                stack.setCount(1);
                String id = ForgeRegistries.ITEMS.getKey(stack.getItem()).toString();
                lines.add(new NpcContracts.Line(id, "", req.amount, stack));
            }
        }
        if (lines.isEmpty()) return null;

        List<ItemStack> rewards = new ArrayList<>();
        if (def.rewardItems != null) {
            for (String snbt : def.rewardItems) {
                ItemStack stack = parseStack(snbt);
                if (!stack.isEmpty()) rewards.add(stack);
            }
        }
        if (def.xp <= 0 && def.gluons <= 0 && rewards.isEmpty()) return null;

        String kind = def.kind == null || def.kind.isBlank() ? "custom" : def.kind;
        return new NpcContracts.Proto(kind, List.copyOf(lines), Math.max(0, def.xp),
                Math.max(0, def.gluons), NpcTiers.name(min), min,
                def.title == null ? "" : def.title,
                def.description == null ? "" : def.description,
                List.copyOf(rewards));
    }

    public static ItemStack parseStack(String snbt) {
        if (snbt == null || snbt.isBlank()) return ItemStack.EMPTY;
        try {
            CompoundTag tag = TagParser.parseTag(snbt);
            ItemStack stack = ItemStack.of(tag);
            return stack == null ? ItemStack.EMPTY : stack;
        } catch (CommandSyntaxException | RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    /** ItemStack -> SNBT for the admin UI. */
    public static String snbt(ItemStack stack) {
        return NpcContracts.snbt(stack);
    }
}
