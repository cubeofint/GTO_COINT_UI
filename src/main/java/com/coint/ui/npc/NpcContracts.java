package com.coint.ui.npc;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Contract pools for every NPC. A pool is built for the player's current era, so a revealed card
 * is always craftable: every entry is filtered through the item/fluid registry before it is used.
 */
final class NpcContracts {

    /** One required line: an item count or a fluid amount (in mB) held in any container item. */
    record Line(String itemId, String fluidId, int amount, net.minecraft.world.item.ItemStack stack) {
        Line(String itemId, String fluidId, int amount) {
            this(itemId, fluidId, amount, net.minecraft.world.item.ItemStack.EMPTY);
        }

        boolean fluid() {
            return fluidId != null && !fluidId.isBlank();
        }
    }

    /** One generated contract. */
    record Proto(String kind, List<Line> lines, int xp, int g, String tier, int tierIndex,
                 String title, String description,
                 List<net.minecraft.world.item.ItemStack> rewardItems) {
        Proto(String kind, List<Line> lines, int xp, int g, String tier, int tierIndex) {
            this(kind, lines, xp, g, tier, tierIndex, "", "", List.of());
        }
    }

    private static final String CELL = "gtceu:fluid_cell";
    private static final String UNIVERSAL_CELL = "gtceu:universal_fluid_cell";

    private NpcContracts() {}

    /* ------------------------------------------------------------- engineer */

    private record Template(String kind, String suffix, int count) {}

    private static final List<Template> ENGINEER_TEMPLATES = List.of(
            new Template("motor", "electric_motor", 8),
            new Template("pump", "electric_pump", 8),
            new Template("conveyor", "conveyor_module", 8),
            new Template("piston", "electric_piston", 4),
            new Template("arm", "robot_arm", 4),
            new Template("emitter", "emitter", 4),
            new Template("sensor", "sensor", 4),
            new Template("field_generator", "field_generator", 2),
            new Template("fluid_regulator", "fluid_regulator", 4),
            new Template("hermetic_casing", "hermetic_casing", 2));

    private static List<Proto> engineer(int era) {
        int lv = lvIndex();
        int stone = era("stone"), steam = era("steam");
        List<Proto> out = new ArrayList<>();

        // Stone age: raw building materials, fuel, clay and wood.
        for (String id : List.of("minecraft:cobblestone", "minecraft:stone", "minecraft:gravel",
                "minecraft:andesite", "minecraft:diorite", "minecraft:granite", "minecraft:tuff")) {
            add(out, era, item("stone_rock", stone, 45, 20, 256, id));
        }
        for (String id : List.of("minecraft:flint", "minecraft:coal", "minecraft:charcoal")) {
            add(out, era, item("stone_flint", stone, 55, 25,
                    "minecraft:flint".equals(id) ? 32 : 64, id));
        }
        for (String id : List.of("minecraft:clay_ball", "minecraft:sand")) {
            add(out, era, item("stone_clay", stone, 50, 25,
                    "minecraft:clay_ball".equals(id) ? 64 : 128, id));
        }
        for (String id : List.of("minecraft:oak_log", "minecraft:oak_planks",
                "minecraft:stick", "gtceu:rubber_log")) {
            add(out, era, item("stone_wood", stone, 45, 20,
                    "minecraft:stick".equals(id) ? 128 : 64, id));
        }

        // Steam age: bricks, first metals, steam casings and rubber.
        for (String id : List.of("gtceu:coke_oven_brick", "gtceu:firebrick",
                "gtceu:compressed_fireclay", "gtceu:compressed_coke_clay")) {
            add(out, era, item("steam_brick", steam, 80, 40, 16, id));
        }
        for (String id : List.of("gtceu:bronze_ingot", "gtceu:wrought_iron_ingot",
                "gtceu:tin_ingot")) {
            add(out, era, item("steam_metal", steam, 90, 45, 32, id));
        }
        add(out, era, item("steam_metal", steam, 100, 50, 16, "gtceu:steel_ingot"));
        for (String id : List.of("gtceu:bronze_machine_casing", "gtceu:bronze_brick_casing",
                "gtceu:steam_machine_casing", "gtceu:bronze_pipe_casing",
                "gtceu:steel_machine_casing")) {
            add(out, era, item("steam_casing", steam, 100, 50, 8, id));
        }
        for (String id : List.of("gtceu:bronze_gearbox", "gtceu:steel_gearbox",
                "gtceu:industrial_steam_casing")) {
            add(out, era, item("steam_casing", steam, 110, 55, 4, id));
        }
        add(out, era, item("steam_rubber", steam, 85, 40, 16, "gtceu:rubber_ingot"));
        add(out, era, item("steam_rubber", steam, 75, 35, 32, "gtceu:plant_ball"));

        for (Template template : ENGINEER_TEMPLATES) {
            for (int i = era; i >= lv; i--) {
                String tier = NpcTiers.name(i).toLowerCase(Locale.ROOT);
                if ("stone".equals(tier) || "steam".equals(tier) || "ulv".equals(tier)) continue;
                String id = "gtceu:" + tier + "_" + template.suffix();
                if (itemExists(id)) {
                    out.add(new Proto(template.kind(), List.of(new Line(id, "", template.count())),
                            100, 50, tier.toUpperCase(Locale.ROOT), i));
                    break;
                }
            }
        }

        // Applied Energistics 2: parts, buses, terminals and network blocks.
        int mv = era("mv"), hv = era("hv"), ev = era("ev"), iv = era("iv");

        add(out, era, item("ae_crystal", mv, 110, 55, 32,
                "ae2:certus_quartz_crystal", "ae2:fluix_crystal"));
        add(out, era, item("ae_crystal", mv, 120, 60, 16, "ae2:fluix_crystal"));
        add(out, era, item("ae_crystal", hv, 130, 65, 8, "ae2:charged_certus_quartz_crystal"));
        add(out, era, item("ae_crystal", mv, 110, 55, 16, "ae2:silicon"));

        add(out, era, item("ae_processor", mv, 120, 60, 8, "ae2:logic_processor"));
        add(out, era, item("ae_processor", mv, 120, 60, 8, "ae2:calculation_processor"));
        add(out, era, item("ae_processor", hv, 140, 70, 4, "ae2:engineering_processor"));
        add(out, era, item("ae_processor", mv, 110, 55, 16, "ae2:printed_silicon"));

        add(out, era, item("ae_cable", mv, 110, 55, 64, "ae2:fluix_glass_cable"));
        add(out, era, item("ae_cable", mv, 120, 60, 64, "ae2:fluix_smart_cable"));
        add(out, era, item("ae_cable", hv, 130, 65, 32, "ae2:fluix_covered_cable"));
        add(out, era, item("ae_cable", ev, 150, 75, 16, "ae2:fluix_covered_dense_cable"));

        add(out, era, item("ae_machine", hv, 140, 70, 1, "ae2:inscriber"));
        add(out, era, item("ae_machine", hv, 140, 70, 1, "ae2:charger"));
        add(out, era, item("ae_machine", ev, 150, 75, 1, "ae2:vibration_chamber"));
        add(out, era, item("ae_machine", hv, 130, 65, 1, "ae2:energy_acceptor"));

        add(out, era, item("ae_bus", hv, 130, 65, 4, "ae2:import_bus"));
        add(out, era, item("ae_bus", hv, 130, 65, 4, "ae2:export_bus"));
        add(out, era, item("ae_bus", hv, 130, 65, 4, "ae2:storage_bus"));
        add(out, era, item("ae_bus", hv, 140, 70, 2, "ae2:annihilation_plane"));
        add(out, era, item("ae_bus", hv, 140, 70, 2, "ae2:formation_plane"));

        add(out, era, item("ae_terminal", hv, 150, 75, 1, "ae2:crafting_terminal"));
        add(out, era, item("ae_terminal", hv, 150, 75, 1, "ae2:pattern_encoding_terminal"));

        add(out, era, item("ae_network", hv, 160, 80, 1, "ae2:drive"));
        add(out, era, item("ae_network", hv, 140, 70, 2, "ae2:chest"));
        add(out, era, item("ae_network", hv, 150, 75, 2, "ae2:interface"));
        add(out, era, item("ae_network", hv, 150, 75, 2, "ae2:pattern_provider"));
        add(out, era, item("ae_network", ev, 200, 100, 1, "ae2:controller"));

        add(out, era, item("ae_crafting", hv, 140, 70, 4, "ae2:crafting_unit"));
        add(out, era, item("ae_crafting", hv, 140, 70, 2, "ae2:crafting_accelerator"));
        add(out, era, item("ae_crafting", hv, 150, 75, 2, "ae2:1k_crafting_storage"));
        add(out, era, item("ae_crafting", ev, 170, 85, 1, "ae2:4k_crafting_storage"));

        add(out, era, item("ae_energy", hv, 140, 70, 2, "ae2:energy_cell"));
        add(out, era, item("ae_energy", ev, 170, 85, 1, "ae2:dense_energy_cell"));

        add(out, era, item("ae_cell", hv, 130, 65, 2, "ae2:item_cell_housing"));
        add(out, era, item("ae_cell", hv, 140, 70, 4, "ae2:cell_component_1k"));
        add(out, era, item("ae_cell", ev, 160, 80, 2, "ae2:cell_component_4k"));

        add(out, era, item("ae_spatial", ev, 200, 100, 2, "ae2:quantum_ring"));
        add(out, era, item("ae_spatial", ev, 200, 100, 1, "ae2:quantum_link"));
        add(out, era, item("ae_spatial", ev, 180, 90, 1, "ae2:spatial_io_port"));
        add(out, era, item("ae_spatial", ev, 180, 90, 2, "ae2:spatial_pylon"));

        add(out, era, item("ae_wireless", iv, 220, 110, 1, "ae2:wireless_access_point"));
        add(out, era, item("ae_wireless", iv, 220, 110, 1, "ae2:wireless_terminal"));
        add(out, era, item("ae_wireless", iv, 220, 110, 1, "ae2:wireless_crafting_terminal"));

        return out;
    }

    /* -------------------------------------------------------------- chemist */

    private static List<Proto> chemist(int era) {
        List<Proto> out = new ArrayList<>();
        int lv = era("lv"), mv = era("mv"), hv = era("hv"), ev = era("ev"), iv = era("iv");
        int stone = era("stone"), steam = era("steam");

        // Stone age: clay, sand, aggregate and basic kiln fuel.
        for (String id : List.of("minecraft:clay_ball", "minecraft:sand",
                "minecraft:gravel", "minecraft:flint")) {
            int amount = switch (id) {
                case "minecraft:clay_ball" -> 64;
                case "minecraft:flint" -> 32;
                default -> 128;
            };
            add(out, era, item("stone_clay", stone, 50, 25, amount, id));
        }
        for (String id : List.of("minecraft:coal", "minecraft:charcoal", "gtceu:plant_ball")) {
            add(out, era, item("stone_fuel", stone, 55, 25,
                    "gtceu:plant_ball".equals(id) ? 16 : 64, id));
        }

        // Steam age: refractory mix and first rubber.
        for (String id : List.of("gtceu:compressed_fireclay", "gtceu:compressed_coke_clay",
                "gtceu:firebrick", "gtceu:coke_oven_brick")) {
            add(out, era, item("steam_refractory", steam, 85, 40, 16, id));
        }
        add(out, era, item("steam_rubber", steam, 85, 40, 16, "gtceu:rubber_ingot"));
        add(out, era, item("steam_rubber", steam, 75, 35, 32, "gtceu:plant_ball"));

        // Gases.
        // Air is trivially pumpable from the atmosphere: cheap tier, never a special order.
        add(out, era, fluid("chem_gas", lv, 50, 25, 4000, "air"));
        add(out, era, fluid("chem_gas", lv, 100, 50, 4000, "chlorine"));
        add(out, era, fluid("chem_gas", lv, 100, 50, 8000, "oxygen"));
        add(out, era, fluid("chem_gas", lv, 100, 50, 8000, "hydrogen"));
        add(out, era, fluid("chem_gas", lv, 100, 50, 4000, "nitrogen"));
        add(out, era, fluid("chem_gas", mv, 110, 55, 4000, "helium"));
        add(out, era, fluid("chem_gas", mv, 110, 55, 4000, "argon"));

        // Acids.
        add(out, era, fluid("chem_acid", lv, 120, 60, 2000, "sulfuric_acid"));
        add(out, era, fluid("chem_acid", lv, 120, 60, 2000, "hydrochloric_acid"));
        add(out, era, fluid("chem_acid", mv, 130, 65, 2000, "phosphoric_acid"));
        add(out, era, fluid("chem_acid", hv, 150, 75, 2000, "nitric_acid"));
        add(out, era, fluid("chem_acid", hv, 160, 80, 2000, "hydrofluoric_acid"));

        // Bases / salts (dusts).
        add(out, era, item("chem_base", lv, 110, 55, 32, "gtceu:sodium_hydroxide_dust"));
        add(out, era, item("chem_base", lv, 110, 55, 32, "gtceu:calcium_hydroxide_dust"));
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:potassium_hydroxide_dust"));
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:ammonium_chloride_dust"));
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:lithium_chloride_dust"));

        // Solvents.
        add(out, era, fluid("chem_solvent", mv, 120, 60, 2000, "acetone"));
        add(out, era, fluid("chem_solvent", mv, 120, 60, 2000, "benzene"));
        add(out, era, fluid("chem_solvent", mv, 120, 60, 2000, "toluene"));
        add(out, era, fluid("chem_solvent", hv, 130, 65, 2000, "phenol"));
        add(out, era, fluid("chem_solvent", hv, 130, 65, 2000, "glycerol"));

        // Polymers.
        add(out, era, fluid("chem_polymer", lv, 130, 65, 2000, "polyethylene"));
        add(out, era, fluid("chem_polymer", mv, 140, 70, 2000, "polyvinyl_chloride"));
        add(out, era, fluid("chem_polymer", hv, 160, 80, 2000, "epoxy"));
        add(out, era, fluid("chem_polymer", hv, 160, 80, 2000, "silicone_rubber"));
        add(out, era, fluid("chem_polymer", ev, 170, 85, 2000, "reinforced_epoxy_resin"));

        // Waste disposal pays less but needs no production.
        add(out, era, fluid("chem_waste", lv, 90, 45, 4000, "diluted_sulfuric_acid"));
        add(out, era, fluid("chem_waste", lv, 90, 45, 4000, "diluted_hydrochloric_acid"));
        add(out, era, fluid("chem_waste", ev, 180, 90, 2000, "acidic_osmium_solution"));
        add(out, era, fluid("chem_waste", ev, 180, 90, 2000, "acidic_iridium_solution"));

        // Rare reagents: small amount, triple pay.
        add(out, era, fluid("chem_special", hv, 260, 130, 1000, "titanium_tetrachloride"));
        add(out, era, fluid("chem_special", ev, 260, 130, 1000, "iridium_chloride"));
        add(out, era, fluid("chem_special", iv, 300, 150, 1000, "fluoroantimonic_acid"));

        // More gases, acids and solvents for daily variety.
        add(out, era, fluid("chem_gas", mv, 110, 55, 4000, "fluorine"));
        add(out, era, fluid("chem_gas", mv, 110, 55, 4000, "methane"));
        add(out, era, fluid("chem_gas", hv, 120, 60, 4000, "carbon_dioxide"));
        add(out, era, fluid("chem_gas", hv, 120, 60, 4000, "carbon_monoxide"));
        add(out, era, fluid("chem_acid", mv, 130, 65, 2000, "acetic_acid"));
        add(out, era, fluid("chem_acid", mv, 130, 65, 2000, "formic_acid"));
        add(out, era, fluid("chem_acid", hv, 150, 75, 2000, "hypochlorous_acid"));
        add(out, era, fluid("chem_solvent", hv, 130, 65, 2000, "dimethylbenzene"));
        add(out, era, fluid("chem_solvent", hv, 130, 65, 2000, "ethylbenzene"));
        add(out, era, fluid("chem_solvent", hv, 140, 70, 2000, "nitrobenzene"));
        add(out, era, fluid("chem_solvent", hv, 140, 70, 2000, "chlorobenzene"));
        add(out, era, fluid("chem_polymer", hv, 170, 85, 2000, "polytetrafluoroethylene"));
        add(out, era, fluid("chem_polymer", ev, 190, 95, 2000, "polybenzimidazole"));
        add(out, era, fluid("chem_polymer", mv, 150, 75, 2000, "polyvinyl_butyral"));

        // More salts.
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:calcium_chloride_dust"));
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:magnesium_chloride_dust"));
        add(out, era, item("chem_base", hv, 130, 65, 32, "gtceu:iron_ii_chloride_dust"));
        add(out, era, item("chem_base", hv, 130, 65, 32, "gtceu:iron_iii_chloride_dust"));
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:sodium_bicarbonate_dust"));
        add(out, era, item("chem_base", mv, 120, 60, 32, "gtceu:potassium_sulfate_dust"));

        // Reaction mixtures: two or three components in one delivery.
        add(out, era, multi("chem_mix", mv, 180, 90,
                fluidLine(1000, "sulfuric_acid"),
                line(32, "gtceu:sodium_hydroxide_dust")));
        add(out, era, multi("chem_mix", mv, 190, 95,
                fluidLine(1000, "acetone"),
                fluidLine(1000, "phenol")));
        add(out, era, multi("chem_mix", hv, 200, 100,
                fluidLine(1000, "ethylene"),
                fluidLine(1000, "chlorine")));
        add(out, era, multi("chem_mix", hv, 210, 105,
                fluidLine(2000, "nitric_acid"),
                line(16, "gtceu:calcium_hydroxide_dust"),
                line(16, "gtceu:ammonium_chloride_dust")));
        return out;
    }

    /* ------------------------------------------------------------ geologist */

    private static List<Proto> geologist(int era) {
        List<Proto> out = new ArrayList<>();
        int lv = era("lv"), mv = era("mv"), hv = era("hv"), ev = era("ev"), iv = era("iv");
        int luv = era("luv"), zpm = era("zpm");
        int stone = era("stone"), steam = era("steam");

        // Stone age: basic surface ore, rock, gravel/sand and clay.
        for (String id : List.of("minecraft:raw_iron", "minecraft:raw_copper")) {
            add(out, era, item("geo_common", stone, 60, 30, 64, id));
        }
        add(out, era, item("geo_common", stone, 55, 25, 128, "minecraft:coal"));
        for (String id : List.of("minecraft:cobblestone", "minecraft:stone",
                "minecraft:gravel", "minecraft:sand")) {
            add(out, era, item("geo_bulk", stone, 50, 25, 1024, id));
        }
        add(out, era, item("geo_bulk", stone, 55, 25, 256, "minecraft:clay_ball"));
        for (String id : List.of("minecraft:flint")) {
            add(out, era, item("geo_stone", stone, 50, 25, 64, id));
        }

        // Steam age: tin/cassiterite ore and first bronze/steel metallurgy.
        for (String id : List.of("gtceu:raw_tin", "gtceu:raw_cassiterite",
                "gtceu:raw_galena", "gtceu:raw_magnetite")) {
            add(out, era, item("geo_common", steam, 90, 45, 256, id));
        }
        add(out, era, item("geo_alloy", steam, 90, 45, 32, "gtceu:bronze_ingot"));
        add(out, era, item("geo_alloy", steam, 95, 45, 32, "gtceu:steel_ingot"));
        add(out, era, item("geo_alloy", steam, 90, 45, 32, "gtceu:wrought_iron_ingot"));
        add(out, era, item("geo_alloy", steam, 85, 40, 32, "gtceu:tin_ingot"));
        add(out, era, item("geo_gem", steam, 90, 45, 32, "minecraft:amethyst_shard"));

        // Common ore: 512 items = 8 stacks, still fits any inventory.
        for (String id : List.of("gtceu:raw_tin", "gtceu:raw_cassiterite", "gtceu:raw_galena",
                "gtceu:raw_magnetite", "gtceu:raw_pyrite", "gtceu:raw_silver")) {
            add(out, era, item("geo_common", lv, 100, 50, 512, id));
        }
        // Bulk: 1024 items = 16 stacks. The hard cap is the inventory itself.
        for (String id : List.of("gtceu:raw_tin", "gtceu:raw_cassiterite", "gtceu:raw_magnetite",
                "gtceu:raw_galena", "minecraft:raw_iron", "minecraft:raw_copper")) {
            add(out, era, item("geo_bulk", lv, 140, 70, 1024, id));
        }
        add(out, era, item("geo_bulk", lv, 90, 45, 1024, "gtceu:raw_coal"));

        // More raw ores: the deck keeps rotating them day to day.
        for (String id : List.of("gtceu:raw_lead", "gtceu:raw_nickel", "gtceu:raw_cobalt",
                "gtceu:raw_bauxite", "gtceu:raw_sphalerite", "gtceu:raw_pentlandite",
                "gtceu:raw_chalcopyrite", "gtceu:raw_garnierite", "gtceu:raw_stibnite",
                "gtceu:raw_tetrahedrite", "gtceu:raw_malachite", "gtceu:raw_barite")) {
            add(out, era, item("geo_common", lv, 100, 50, 512, id));
        }
        for (String id : List.of("gtceu:raw_lead", "gtceu:raw_nickel", "gtceu:raw_bauxite",
                "gtceu:raw_sphalerite", "gtceu:raw_pentlandite", "gtceu:raw_chalcopyrite")) {
            add(out, era, item("geo_bulk", lv, 140, 70, 1024, id));
        }

        // Rock: cheap bulk filler, available from the stone age onward.
        for (String id : List.of("minecraft:granite", "minecraft:diorite", "minecraft:andesite",
                "minecraft:deepslate", "minecraft:basalt", "minecraft:blackstone",
                "minecraft:tuff", "minecraft:calcite", "gtceu:marble",
                "gtceu:black_granite", "gtceu:red_granite", "minecraft:dripstone_block",
                "minecraft:smooth_basalt")) {
            add(out, era, item("geo_stone", stone, 55, 25, 1024, id));
        }

        // Rare ore: 8-24 items, triple pay.
        add(out, era, item("geo_rare", hv, 300, 150, 16,
                "gtceu:raw_pitchblende", "gtceu:raw_uranium"));
        add(out, era, item("geo_rare", hv, 300, 150, 16, "gtceu:raw_sheldonite"));
        add(out, era, item("geo_rare", hv, 300, 150, 16, "gtceu:raw_monazite"));
        add(out, era, item("geo_rare", hv, 300, 150, 24, "gtceu:raw_tungstate"));
        add(out, era, item("geo_rare", iv, 320, 160, 12,
                "gtceu:raw_naquadah", "gtceu:raw_naquadria"));

        // Gems: small counts, moderate pay.
        add(out, era, item("geo_gem", lv, 130, 65, 64, "minecraft:quartz"));
        add(out, era, item("geo_gem", lv, 140, 70, 32, "minecraft:amethyst_shard"));
        add(out, era, item("geo_gem", mv, 150, 75, 32, "minecraft:emerald"));
        add(out, era, item("geo_gem", mv, 160, 80, 32, "minecraft:diamond"));
        add(out, era, item("geo_gem", hv, 170, 85, 16, "gtceu:ruby_gem"));
        add(out, era, item("geo_gem", hv, 170, 85, 16, "gtceu:sapphire_gem"));
        add(out, era, item("geo_gem", hv, 170, 85, 16, "gtceu:green_sapphire_gem"));
        add(out, era, item("geo_gem", ev, 190, 95, 8, "gtceu:monazite_gem"));

        // Alloys - the metallurgy branch. 32 ingots = half a stack.
        add(out, era, item("geo_alloy", lv, 130, 65, 32, "gtceu:invar_ingot"));
        add(out, era, item("geo_alloy", lv, 130, 65, 32, "gtceu:electrum_ingot"));
        add(out, era, item("geo_alloy", mv, 140, 70, 32, "gtceu:sterling_silver_ingot"));
        add(out, era, item("geo_alloy", mv, 140, 70, 32, "gtceu:black_bronze_ingot"));
        add(out, era, item("geo_alloy", mv, 140, 70, 32, "gtceu:cupronickel_ingot"));
        add(out, era, item("geo_alloy", mv, 140, 70, 32, "gtceu:kanthal_ingot"));
        add(out, era, item("geo_alloy", mv, 150, 75, 32, "gtceu:cobalt_brass_ingot"));
        add(out, era, item("geo_alloy", hv, 150, 75, 32, "gtceu:nichrome_ingot"));
        add(out, era, item("geo_alloy", hv, 150, 75, 32, "gtceu:tungsten_carbide_ingot"));
        add(out, era, item("geo_alloy", hv, 150, 75, 32, "gtceu:vanadium_steel_ingot"));
        add(out, era, item("geo_alloy", hv, 160, 80, 32, "gtceu:stainless_steel_ingot"));
        add(out, era, item("geo_alloy", hv, 170, 85, 32, "gtceu:titanium_ingot"));
        add(out, era, item("geo_alloy", ev, 180, 90, 32, "gtceu:tungsten_steel_ingot"));
        add(out, era, item("geo_alloy", ev, 180, 90, 32, "gtceu:hsla_steel_ingot"));
        add(out, era, item("geo_alloy", iv, 200, 100, 16,
                "gtceu:hsse_ingot", "gtceu:hssg_ingot"));
        add(out, era, item("geo_alloy", iv, 200, 100, 16, "gtceu:ultimet_ingot"));
        add(out, era, item("geo_alloy", iv, 200, 100, 16, "gtceu:vanadium_gallium_ingot"));
        add(out, era, item("geo_alloy", luv, 220, 110, 16, "gtceu:tritanium_ingot"));
        add(out, era, item("geo_alloy", zpm, 240, 120, 16, "gtceu:naquadah_alloy_ingot"));
        add(out, era, item("geo_alloy", lv, 140, 70, 32, "gtceu:red_alloy_ingot"));
        add(out, era, item("geo_alloy", lv, 140, 70, 32, "gtceu:blue_alloy_ingot"));
        add(out, era, item("geo_alloy", mv, 150, 75, 32, "gtceu:magnalium_ingot"));
        add(out, era, item("geo_alloy", mv, 150, 75, 32, "gtceu:beryllium_ingot"));
        add(out, era, item("geo_alloy", mv, 140, 70, 32, "gtceu:annealed_copper_ingot"));
        add(out, era, item("geo_alloy", hv, 160, 80, 32, "gtceu:nickel_zinc_ferrite_ingot"));

        // Mixed ore set: three lines at once.
        add(out, era, multi("geo_set", lv, 170, 85,
                line(128, "gtceu:raw_tin", "gtceu:raw_cassiterite"),
                line(128, "gtceu:raw_galena", "gtceu:raw_lead"),
                line(128, "gtceu:raw_magnetite", "minecraft:raw_iron")));
        add(out, era, multi("geo_set", mv, 180, 90,
                line(128, "gtceu:raw_silver", "gtceu:raw_galena"),
                line(128, "gtceu:raw_pyrite", "gtceu:raw_magnetite"),
                line(128, "gtceu:raw_zinc", "minecraft:raw_copper", "gtceu:raw_galena")));
        add(out, era, multi("geo_set", lv, 170, 85,
                line(128, "gtceu:raw_lead"),
                line(128, "gtceu:raw_nickel"),
                line(128, "gtceu:raw_cobalt")));
        add(out, era, multi("geo_set", mv, 190, 95,
                line(128, "gtceu:raw_bauxite"),
                line(128, "gtceu:raw_sphalerite"),
                line(128, "gtceu:raw_pentlandite")));
        add(out, era, multi("geo_set", mv, 170, 85,
                line(32, "minecraft:diamond"),
                line(32, "minecraft:emerald"),
                line(64, "minecraft:amethyst_shard")));

        return out;
    }

    /* ---------------------------------------------------------------- witch */

    private static List<Proto> witch(int era) {
        List<Proto> out = new ArrayList<>();
        int lv = era("lv"), mv = era("mv"), hv = era("hv"), ev = era("ev");
        int stone = era("stone"), steam = era("steam");

        // Stone/steam age: wild petals, forest gathering and glowing minerals.
        for (String color : List.of("white", "red", "yellow", "blue", "purple", "green",
                "pink", "light_blue", "orange", "magenta")) {
            add(out, era, item("witch_petal", stone, 55, 25, 16, "botania:" + color + "_petal"));
        }
        for (String color : List.of("white", "red", "yellow", "blue", "purple", "green")) {
            add(out, era, item("witch_petal", steam, 75, 35, 32, "botania:" + color + "_petal"));
        }
        for (String id : List.of("minecraft:oak_log", "minecraft:glow_berries",
                "minecraft:vine", "minecraft:lily_pad")) {
            int amount = switch (id) {
                case "minecraft:oak_log", "minecraft:vine" -> 64;
                default -> 32;
            };
            add(out, era, item("witch_gather", stone, 50, 25, amount, id));
        }
        for (String id : List.of("minecraft:lapis_lazuli", "minecraft:redstone",
                "minecraft:amethyst_shard")) {
            add(out, era, item("witch_minerals", stone, 65, 30,
                    "minecraft:redstone".equals(id) ? 64 : 32, id));
        }
        add(out, era, item("witch_minerals", steam, 85, 40, 32, "minecraft:glowstone_dust"));

        /* --- Botania --- */
        add(out, era, item("witch_mana", lv, 130, 65, 32, "botania:manasteel_ingot"));
        add(out, era, item("witch_mana", lv, 100, 50, 64, "botania:mana_powder"));
        add(out, era, item("witch_mana", lv, 110, 55, 32, "botania:mana_string"));
        add(out, era, item("witch_mana", mv, 130, 65, 16, "botania:mana_pearl"));
        add(out, era, item("witch_mana", mv, 140, 70, 16, "botania:mana_diamond"));
        add(out, era, item("witch_mana", mv, 140, 70, 16, "botania:manaweave_cloth"));

        // Living materials: bulk, easy to gather.
        add(out, era, item("witch_living", lv, 100, 50, 256, "botania:livingwood"));
        add(out, era, item("witch_living", lv, 100, 50, 256, "botania:livingrock"));
        add(out, era, item("witch_living", mv, 130, 65, 128, "botania:dreamwood"));

        // Petals.
        for (String color : List.of("white", "red", "yellow", "blue", "purple", "green",
                "pink", "light_blue", "orange", "magenta")) {
            add(out, era, item("witch_petal", lv, 90, 45, 64, "botania:" + color + "_petal"));
        }
        add(out, era, multi("witch_petal", lv, 150, 75,
                line(32, "botania:white_petal"),
                line(32, "botania:red_petal"),
                line(32, "botania:yellow_petal")));

        // Runes.
        for (String rune : List.of("rune_water", "rune_fire", "rune_earth", "rune_air")) {
            add(out, era, item("witch_rune", mv, 150, 75, 8, "botania:" + rune));
        }
        for (String rune : List.of("rune_spring", "rune_summer", "rune_autumn", "rune_winter")) {
            add(out, era, item("witch_rune", mv, 160, 80, 4, "botania:" + rune));
        }
        for (String rune : List.of("rune_mana", "rune_lust", "rune_gluttony", "rune_greed",
                "rune_sloth", "rune_wrath", "rune_envy", "rune_pride")) {
            add(out, era, item("witch_rune", mv, 170, 85, 4, "botania:" + rune));
        }
        add(out, era, multi("witch_rune", mv, 190, 95,
                line(4, "botania:rune_water"),
                line(4, "botania:rune_fire"),
                line(4, "botania:rune_earth")));

        // High-tier Botania.
        add(out, era, item("witch_terrasteel", hv, 220, 110, 4, "botania:terrasteel_ingot"));
        add(out, era, item("witch_terrasteel", hv, 200, 100, 8, "botania:elementium_ingot"));
        add(out, era, item("witch_gaia", ev, 320, 160, 2, "botania:life_essence"));
        add(out, era, item("witch_gaia", mv, 200, 100, 4, "botania:black_lotus"));

        /* --- Ars Nouveau --- */
        add(out, era, item("witch_source", lv, 120, 60, 32, "ars_nouveau:source_gem"));
        add(out, era, item("witch_source", lv, 110, 55, 32, "ars_nouveau:magebloom"));
        add(out, era, item("witch_source", lv, 110, 55, 32, "ars_nouveau:magebloom_fiber"));
        add(out, era, item("witch_source", mv, 140, 70, 16, "ars_nouveau:experience_gem"));

        // Glyphs.
        add(out, era, item("witch_glyph", lv, 120, 60, 32, "ars_nouveau:blank_parchment"));
        add(out, era, item("witch_glyph", lv, 130, 65, 16, "ars_nouveau:blank_glyph"));
        for (String glyph : List.of("glyph_projectile", "glyph_amplify", "glyph_aoe",
                "glyph_harm", "glyph_break", "glyph_light")) {
            add(out, era, item("witch_glyph", mv, 160, 80, 8, "ars_nouveau:" + glyph));
        }

        // Wilden trophies and familiar tokens.
        for (String trophy : List.of("wilden_horn", "wilden_spike", "wilden_wing")) {
            add(out, era, item("witch_wilden", mv, 150, 75, 8, "ars_nouveau:" + trophy));
        }
        add(out, era, multi("witch_wilden", mv, 220, 110,
                line(8, "ars_nouveau:wilden_horn"),
                line(8, "ars_nouveau:wilden_spike"),
                line(8, "ars_nouveau:wilden_wing")));
        add(out, era, item("witch_familiar", mv, 170, 85, 4, "ars_nouveau:whirlisprig_shards"));
        add(out, era, item("witch_familiar", mv, 170, 85, 4, "ars_nouveau:drygmy_shard"));
        add(out, era, item("witch_familiar", mv, 170, 85, 4, "ars_nouveau:starbuncle_shards"));
        add(out, era, item("witch_familiar", mv, 170, 85, 4, "ars_nouveau:wixie_shards"));

        // Essences.
        for (String essence : List.of("air_essence", "fire_essence", "earth_essence",
                "water_essence")) {
            add(out, era, item("witch_essence", mv, 140, 70, 16, "ars_nouveau:" + essence));
        }
        for (String essence : List.of("abjuration_essence", "conjuration_essence",
                "manipulation_essence")) {
            add(out, era, item("witch_essence", hv, 170, 85, 8, "ars_nouveau:" + essence));
        }
        add(out, era, multi("witch_essence", mv, 190, 95,
                line(8, "ars_nouveau:air_essence"),
                line(8, "ars_nouveau:fire_essence"),
                line(8, "ars_nouveau:water_essence")));

        // Source blocks and tomes.
        add(out, era, item("witch_source", mv, 150, 75, 16, "ars_nouveau:source_gem_block"));
        add(out, era, item("witch_tome", lv, 200, 100, 1, "ars_nouveau:novice_spell_book"));
        add(out, era, item("witch_tome", mv, 260, 130, 1, "ars_nouveau:apprentice_spell_book"));
        add(out, era, item("witch_tome", ev, 400, 200, 1, "ars_nouveau:archmage_spell_book"));

        // Magic infrastructure.
        add(out, era, item("witch_arcane", hv, 300, 150, 2, "ars_nouveau:enchanting_apparatus"));
        add(out, era, item("witch_arcane", ev, 320, 160, 1, "ars_nouveau:arcane_core"));

        // More Botania resources.
        add(out, era, item("witch_mana", lv, 120, 60, 64, "botania:manasteel_nugget"));
        add(out, era, item("witch_mana", hv, 180, 90, 16, "botania:terrasteel_nugget"));
        add(out, era, item("witch_mana", hv, 160, 80, 32, "botania:elementium_nugget"));
        add(out, era, item("witch_mana", mv, 120, 60, 16, "botania:mana_cookie"));
        add(out, era, item("witch_living", lv, 100, 50, 64, "botania:livingwood_twig"));
        add(out, era, item("witch_living", mv, 120, 60, 32, "botania:dreamwood_twig"));
        add(out, era, item("witch_living", mv, 120, 60, 16, "botania:redstone_root"));

        // More petal and rune sets.
        add(out, era, multi("witch_petal", lv, 150, 75,
                line(32, "botania:blue_petal"),
                line(32, "botania:purple_petal"),
                line(32, "botania:green_petal")));
        add(out, era, multi("witch_petal", lv, 150, 75,
                line(32, "botania:pink_petal"),
                line(32, "botania:orange_petal"),
                line(32, "botania:magenta_petal")));
        add(out, era, multi("witch_petal", mv, 170, 85,
                line(32, "botania:black_petal"),
                line(32, "botania:light_blue_petal"),
                line(32, "botania:gray_petal")));
        add(out, era, multi("witch_rune", mv, 200, 100,
                line(4, "botania:rune_spring"),
                line(4, "botania:rune_summer"),
                line(4, "botania:rune_autumn")));
        add(out, era, multi("witch_rune", hv, 220, 110,
                line(2, "botania:rune_mana"),
                line(2, "botania:rune_wrath"),
                line(2, "botania:rune_pride")));

        // Botania relics.
        add(out, era, item("witch_relic", hv, 280, 140, 1, "botania:overgrowth_seed"));
        add(out, era, item("witch_relic", mv, 200, 100, 4, "botania:black_lotus"));

        // More Ars Nouveau.
        add(out, era, item("witch_source", mv, 140, 70, 4, "ars_nouveau:jar_of_light"));
        add(out, era, item("witch_source", mv, 150, 75, 8, "ars_nouveau:greater_experience_gem"));
        add(out, era, item("witch_familiar", mv, 160, 80, 4, "ars_nouveau:summon_focus"));
        add(out, era, item("witch_familiar", mv, 130, 65, 16, "ars_nouveau:blank_thread"));
        add(out, era, item("witch_wilden", hv, 180, 90, 1, "ars_nouveau:wilden_tribute"));
        add(out, era, item("witch_tome", mv, 260, 130, 1, "ars_nouveau:caster_tome"));
        add(out, era, item("witch_glyph", mv, 160, 80, 8, "ars_nouveau:glyph_cut"));
        add(out, era, item("witch_glyph", mv, 160, 80, 8, "ars_nouveau:glyph_crush"));
        add(out, era, item("witch_glyph", hv, 180, 90, 4, "ars_nouveau:glyph_explosion"));
        add(out, era, item("witch_glyph", mv, 170, 85, 4, "ars_nouveau:glyph_blink"));
        add(out, era, item("witch_glyph", mv, 160, 80, 8, "ars_nouveau:glyph_bounce"));
        add(out, era, item("witch_glyph", hv, 180, 90, 4, "ars_nouveau:glyph_delay"));

        return out;
    }

    /* --------------------------------------------------------------- pools */

    /** Code-defined pool, used as a seed for JSON and as a fallback when the file is broken. */
    static List<Proto> builtinOffers(NpcKind kind, int era) {
        int start = Math.max(0, era);
        return switch (kind) {
            case CHEMIST -> chemist(start);
            case GEOLOGIST -> geologist(start);
            case WITCH -> witch(start);
            case ENGINEER -> engineer(start);
        };
    }

    /** Materialises every built-in variant for the first-run {@code contracts.json}. */
    static List<ContractDef> seedContracts() {
        List<ContractDef> out = new ArrayList<>();
        int lv = lvIndex();
        int max = era("max");
        if (max < lv + 8) max = lv + 12;
        java.util.Set<String> seen = new java.util.HashSet<>();
        int index = 0;
        for (NpcKind kind : NpcKind.values()) {
            int first = Math.max(0, era("stone"));
            for (int e = first; e <= max; e++) {
                for (Proto proto : builtinOffers(kind, e)) {
                    String sig = kind.id() + "|" + signature(proto);
                    if (!seen.add(sig)) continue;
                    ContractDef def = toContractDef(kind, proto,
                            "builtin_" + kind.id().toLowerCase(java.util.Locale.ROOT) + "_" + (index++));
                    if (def != null) out.add(def);
                }
            }
        }
        return out;
    }

    /** New stone/steam built-ins; merged into an existing contracts.json on first run after the update. */
    static List<ContractDef> seedEarlyContracts() {
        List<ContractDef> out = new ArrayList<>();
        int stone = Math.max(0, era("stone"));
        int steam = Math.max(stone, era("steam"));
        java.util.Set<String> seen = new java.util.HashSet<>();
        int index = 0;
        for (NpcKind kind : NpcKind.values()) {
            for (int e = stone; e <= steam; e++) {
                for (Proto proto : builtinOffers(kind, e)) {
                    if (proto.tierIndex() > steam) continue;
                    String sig = kind.id() + "|" + signature(proto);
                    if (!seen.add(sig)) continue;
                    ContractDef def = toContractDef(kind, proto,
                            "builtin_" + kind.id().toLowerCase(java.util.Locale.ROOT)
                                    + "_early_" + (index++));
                    if (def != null) out.add(def);
                }
            }
        }
        return out;
    }

    private static ContractDef toContractDef(NpcKind kind, Proto proto, String id) {
        ContractDef def = new ContractDef();
        def.id = id;
        def.npc = kind.id();
        def.kind = proto.kind();
        def.origin = "SYSTEM";
        def.minEra = proto.tier();
        def.xp = proto.xp();
        def.gluons = proto.g();
        for (Line line : proto.lines()) {
            ContractDef.Requirement req = new ContractDef.Requirement();
            req.amount = line.amount();
            if (line.fluid()) {
                req.fluid = line.fluidId();
            } else {
                Item item = ForgeRegistries.ITEMS.getValue(
                        new ResourceLocation(line.itemId()));
                if (item == null || item == Items.AIR) continue;
                req.stack = snbt(new ItemStack(item, 1));
            }
            def.requirements.add(req);
        }
        return def.requirements.isEmpty() ? null : def;
    }

    private static String signature(Proto proto) {
        StringBuilder sb = new StringBuilder();
        for (Line line : proto.lines()) {
            sb.append('|').append(line.itemId()).append(':')
                    .append(line.fluidId() == null ? "" : line.fluidId()).append(':')
                    .append(line.amount());
        }
        return sb.toString();
    }

    /** ItemStack -> SNBT, the format used by the editable JSON file. */
    static String snbt(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        stack.save(tag);
        return tag.toString();
    }

    /* ------------------------------------------------------------- helpers */

    private static void add(List<Proto> out, int era, Proto proto) {
        if (proto != null && proto.tierIndex() <= era) out.add(proto);
    }

    private static Proto item(String kind, int era, int xp, int g, int amount, String... ids) {
        for (String id : ids) {
            if (itemExists(id)) {
                return new Proto(kind, List.of(new Line(id, "", amount)), xp, g,
                        NpcTiers.name(era), era);
            }
        }
        return null;
    }

    private static Proto fluid(String kind, int era, int xp, int g, int mb, String fluidId) {
        String cell = cellFor(mb);
        String id = "gtceu:" + fluidId;
        if (cell == null || !fluidExists(id)) return null;
        return new Proto(kind, List.of(new Line(cell, id, mb)), xp, g,
                NpcTiers.name(era), era);
    }

    private static Line line(int amount, String... ids) {
        for (String id : ids) {
            if (itemExists(id)) return new Line(id, "", amount);
        }
        return null;
    }

    /** Fluid line for a multi-ingredient contract; {@code mb} is measured in mB. */
    private static Line fluidLine(int mb, String fluidId) {
        String cell = cellFor(mb);
        String id = "gtceu:" + fluidId;
        if (cell == null || !fluidExists(id)) return null;
        return new Line(cell, id, mb);
    }

    private static Proto multi(String kind, int era, int xp, int g, Line... lines) {
        List<Line> ok = new ArrayList<>();
        for (Line line : lines) {
            if (line == null) return null;
            ok.add(line);
        }
        return new Proto(kind, List.copyOf(ok), xp, g, NpcTiers.name(era), era);
    }

    /** Best display container for a fluid contract; any container item is accepted on turn-in. */
    static String cellFor(int mb) {
        if (mb > 1000 && itemExists(UNIVERSAL_CELL)) return UNIVERSAL_CELL;
        if (itemExists(CELL)) return CELL;
        return itemExists(UNIVERSAL_CELL) ? UNIVERSAL_CELL : null;
    }

    static boolean itemExists(String id) {
        if (id == null || id.isBlank()) return false;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item != null && item != Items.AIR;
    }

    static boolean fluidExists(String id) {
        if (id == null || id.isBlank()) return false;
        ResourceLocation key = new ResourceLocation(id);
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(key);
        // The fluid registry is defaulted: unknown ids resolve to minecraft:empty.
        return fluid != null && key.equals(ForgeRegistries.FLUIDS.getKey(fluid));
    }

    private static int era(String name) {
        int index = NpcTiers.index(name);
        return index < 0 ? lvIndex() : index;
    }

    private static int lvIndex() {
        int lv = NpcTiers.index("lv");
        return lv < 0 ? 0 : lv;
    }
}
