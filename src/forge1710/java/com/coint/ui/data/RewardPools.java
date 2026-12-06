package com.coint.ui.data;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;

import net.minecraft.item.ItemStack;

import com.coint.ui.CointUiMod;
import com.coint.ui.forge.LegacyItems;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Reward pools read from in-game chests by /cointbp create_free | create_prem.
 * Stored globally in config/coint_ui_rewards.json as SNBT strings (keeps enchantments / NBT).
 * Slot index + 1 == battle-pass tier (1..144).
 *
 * <p>
 * A slot is a {@link BpReward}: a real item stack or a virtual gluon payout
 * ({@code /cointbp set_gluons free|prem <tier> <amount>}).
 * </p>
 */
public final class RewardPools {

    public static final int SIZE = 144;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    private static File configFile() {
        return CointUiMod.configDir()
            .resolve("coint_ui_rewards.json")
            .toFile();
    }

    private static final BpReward[] FREE = empty();
    private static final BpReward[] PREM = empty();
    private static boolean configured = false;

    private RewardPools() {}

    private static BpReward[] empty() {
        BpReward[] a = new BpReward[SIZE];
        for (int i = 0; i < SIZE; i++) a[i] = BpReward.empty();
        return a;
    }

    public static boolean isConfigured() {
        return configured;
    }

    /**
     * Highest tier the current pools actually define (1..{@link #SIZE}). The battle pass never
     * goes past it: no empty placeholder tiers and no XP after the last reward.
     */
    public static int maxTier() {
        if (!configured) return 50; // untouched pools keep the old default pass length
        int max = 0;
        for (int i = 0; i < SIZE; i++) {
            if (!FREE[i].isEmpty() || !PREM[i].isEmpty()) max = i + 1;
        }
        return max < 1 ? 50 : max;
    }

    public static BpReward reward(int tier, boolean premium) {
        if (tier < 1 || tier > maxTier()) return BpReward.empty();
        return configured ? (premium ? premium(tier) : free(tier)) : BpRewards.reward(tier, premium);
    }

    public static BpReward free(int tier) {
        return (tier >= 1 && tier <= SIZE) ? FREE[tier - 1] : BpReward.empty();
    }

    public static BpReward premium(int tier) {
        return (tier >= 1 && tier <= SIZE) ? PREM[tier - 1] : BpReward.empty();
    }

    /**
     * Replaces the item slots from a chest. Money slots survive a chest rebuild unless the chest
     * has a real item in that slot; clearing money is explicit via {@code set_gluons ... 0}.
     */
    public static void setFree(ItemStack[] src) {
        copyInto(FREE, src);
        configured = true;
        save();
    }

    public static void setPremium(ItemStack[] src) {
        copyInto(PREM, src);
        configured = true;
        save();
    }

    private static void copyInto(BpReward[] dst, ItemStack[] src) {
        for (int i = 0; i < SIZE; i++) {
            ItemStack st = (src != null && i < src.length) ? src[i] : null;
            if (!LegacyItems.empty(st)) {
                dst[i] = BpReward.item(st);
            } else if (!dst[i].isGluons()) {
                dst[i] = BpReward.empty();
            }
        }
    }

    /**
     * Sets (or clears, with {@code units <= 0}) a virtual money slot.
     *
     * @param units milli-gluons
     */
    public static void setGluons(boolean premium, int tier, long units) {
        if (tier < 1 || tier > SIZE) return;
        BpReward[] pool = premium ? PREM : FREE;
        pool[tier - 1] = units > 0L ? BpReward.gluons(units) : BpReward.empty();
        configured = true;
        save();
    }

    /** How many slots of a track are money slots (used by the chest command output). */
    public static int gluonSlots(boolean premium) {
        BpReward[] pool = premium ? PREM : FREE;
        int n = 0;
        for (BpReward r : pool) if (r.isGluons()) n++;
        return n;
    }

    public static void load() {
        configured = false;
        java.util.Arrays.fill(FREE, BpReward.empty());
        java.util.Arrays.fill(PREM, BpReward.empty());
        if (!configFile().exists()) return;
        try (FileReader r = new FileReader(configFile())) {
            JsonObject obj = new JsonParser().parse(r)
                .getAsJsonObject();
            configured = obj.has("configured") && obj.get("configured")
                .getAsBoolean();
            readArray(obj.getAsJsonArray("free"), FREE);
            readArray(obj.getAsJsonArray("premium"), PREM);
        } catch (Exception ignored) {
            // keep defaults
        }
    }

    private static void readArray(JsonArray arr, BpReward[] dst) {
        if (arr == null) return;
        for (int i = 0; i < SIZE && i < arr.size(); i++) {
            JsonElement e = arr.get(i);
            if (e == null || e.isJsonNull()) {
                dst[i] = BpReward.empty();
                continue;
            }
            try {
                dst[i] = BpReward.parse(e.getAsString());
            } catch (Exception ignored) {
                dst[i] = BpReward.empty();
            }
        }
    }

    public static void save() {
        try {
            if (!configFile().getParentFile()
                .exists())
                configFile().getParentFile()
                    .mkdirs();
            JsonObject obj = new JsonObject();
            obj.addProperty("configured", configured);
            obj.add("free", writeArray(FREE));
            obj.add("premium", writeArray(PREM));
            try (FileWriter w = new FileWriter(configFile())) {
                GSON.toJson(obj, w);
            }
        } catch (Exception ignored) {
            // read-only config dir
        }
    }

    private static JsonArray writeArray(BpReward[] src) {
        JsonArray arr = new JsonArray();
        for (BpReward reward : src) {
            String snbt = reward == null ? null : reward.snbt();
            if (snbt == null) {
                arr.add(JsonNull.INSTANCE);
            } else {
                arr.add(new com.google.gson.JsonPrimitive(snbt));
            }
        }
        return arr;
    }

    public static String filePath() {
        return configFile().getAbsolutePath();
    }
}
