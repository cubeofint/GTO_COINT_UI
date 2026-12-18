package com.coint.cosmetics.api;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * Human-readable cosmetic names with a hardcoded fallback. Some modpacks (e.g. GTO) fail to
 * load newly-added lang entries, so translatable keys alone are not reliable for cosmetic names.
 */
public final class CosmeticNames {
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("medal_trainee", "Staff Medal (Trainee)"),
            Map.entry("medal_admin", "Staff Medal (Admin)"),
            Map.entry("medal_moderator", "Staff Medal (Moderator)"),
            Map.entry("medal_helper", "Staff Medal (Helper)"),
            Map.entry("medal_curator", "Staff Medal (Curator)"),
            Map.entry("medal_glmod", "Staff Medal (Head Moderator)"),
            Map.entry("snow_aura", "Snowfall Aura"),
            Map.entry("demon_horns", "Demon Horns"),
            Map.entry("halo", "Halo"),
            Map.entry("ice_crown", "Ice Crown"),
            Map.entry("royal_crown", "Golden Crown"),
            Map.entry("fire_aura", "Fire Aura"),
            Map.entry("spark_aura", "Spark Aura"),
            Map.entry("winter_wings", "Winter Wings"),
            Map.entry("winter_wings_krasnoe_i_beloe", "Winter Wings — Red & White"),
            Map.entry("winter_wings_black_and_teal", "Winter Wings — Black & Teal"),
            Map.entry("valkyrie_wings", "Valkyrie Wings"),
            Map.entry("chris_antlers", "New Year Antlers"),
            Map.entry("robot_valera", "Valera-1"),
            Map.entry("wrench_legs", "Gearwright Wrench"),
            Map.entry("winter_fox", "Winter Fox"),
            Map.entry("drakosha", "Drakosha"),
            Map.entry("ryzhik", "Ryzhik"),
            Map.entry("barsik", "Barsik"),
            Map.entry("dymok", "Musya"),
            Map.entry("vaska", "Vaska"),
            Map.entry("ugolek", "Dymok"),
            Map.entry("snezhok", "Snezhok"),
            Map.entry("fox_ears", "Fox Ears"),
            Map.entry("fox_tail", "Fox Tail"),
            Map.entry("white_winter_scarf", "White Winter Scarf"),
            Map.entry("coint_visor", "Engineer Visor"),
            Map.entry("coint_thermovisor", "Thermal Visor"),
            Map.entry("respirator_homyak", "Hamster Respirator"),
            Map.entry("drone_backpack", "Drone Backpack"));

    private CosmeticNames() {
    }

    /** Display name of a cosmetic item, with fallback if the lang entry is missing. */
    public static String of(Item item) {
        String id = ForgeRegistries.ITEMS.getKey(item).getPath();
        net.minecraft.network.chat.Component translated = net.minecraft.network.chat.Component
                .translatable("item.coint_cosmetics." + id);
        String value = translated.getString();
        if (value.equals("item.coint_cosmetics." + id)) {
            return NAMES.getOrDefault(id, id);
        }
        return value;
    }
}
