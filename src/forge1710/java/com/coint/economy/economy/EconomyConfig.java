package com.coint.economy.economy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.coint.ui.CointUiMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Runtime settings for the economy, stored in {@code config/coint_economy/settings.json}.
 *
 * <p>
 * {@code priceMode} selects where item prices come from:
 * </p>
 * <ul>
 * <li>{@code flat} — every known item costs exactly {@code flatPrice} gluons (test mode);</li>
 * <li>{@code computed} — prices imported from
 * {@code config/coint_economy/pricecalc/computed_prices.json}.</li>
 * </ul>
 *
 * <p>
 * Prices and balances are fixed-point milli-gluons internally; {@code flatPrice} is written
 * as a displayed gluon amount ({@code 1} = one gluon) and multiplied by
 * {@link GluonMath#UNITS_PER_GLUON} on import.
 * </p>
 *
 * <p>
 * Manual prices set with {@code /cointeconomy price set} always win over both.
 * </p>
 */
public final class EconomyConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    private static volatile boolean flatMode = true;
    private static volatile double flatPrice = 1D;
    private static volatile int autoReloadSeconds = 30;

    /** GregTech progression tiers used by the trading exchanger, low to high. */
    public static final List<String> DEFAULT_TRADE_TIERS = List.of(
        "stone",
        "steam",
        "ulv",
        "lv",
        "mv",
        "hv",
        "ev",
        "iv",
        "luv",
        "zpm",
        "uv",
        "uhv",
        "uev",
        "uiv",
        "uxv",
        "opv",
        "max");
    private static volatile List<String> tradeTiers = DEFAULT_TRADE_TIERS;
    private static volatile String tradeTierPrefix = "coint_economy.progression.";
    private static volatile boolean tradeOwnersCanSetTier = true;
    private static volatile boolean tradeOperatorsMaxTier = true;
    /** Temporary pack bridge: derive the era from the scoreboard team when no node matches. */
    private static volatile boolean tradeTiersFromTeam = true;
    /** Buyer-side discounts reduce the seller's income, so they are off unless enabled. */
    private static volatile boolean tradeTierDiscounts = false;
    private static volatile int[] tradeDiscounts = { 0, 3300, 6600, 7500, 8000, 8500, 9000 };

    private EconomyConfig() {}

    private static Path file() {
        return CointUiMod.configDir()
            .resolve("coint_economy")
            .resolve("settings.json");
    }

    public static synchronized void load() {
        Path file = file();
        try {
            Path dir = file.getParent();
            if (dir != null) Files.createDirectories(dir);
            if (!Files.exists(file)) {
                save();
                return;
            }
            JsonObject o = new JsonParser().parse(Files.readString(file))
                .getAsJsonObject();
            if (o.has("priceMode")) {
                flatMode = !"computed".equalsIgnoreCase(
                    o.get("priceMode")
                        .getAsString());
            }
            if (o.has("flatPrice")) {
                flatPrice = Math.max(
                    0D,
                    Math.min(
                        o.get("flatPrice")
                            .getAsDouble(),
                        GluonStore.MAX_GLUONS));
            }
            if (o.has("autoReloadSeconds")) {
                autoReloadSeconds = Math.max(
                    5,
                    o.get("autoReloadSeconds")
                        .getAsInt());
            }
            if (o.has("tradeTiers") && o.get("tradeTiers")
                .isJsonArray()) {
                List<String> tiers = new ArrayList<>();
                o.getAsJsonArray("tradeTiers")
                    .forEach(e -> {
                        String id = e.getAsString()
                            .trim()
                            .toLowerCase(Locale.ROOT);
                        if (!id.isEmpty()) tiers.add(id);
                    });
                if (!tiers.isEmpty()) tradeTiers = List.copyOf(tiers);
            }
            // Older settings files predate the STONE era: keep them working without a manual edit.
            if (!tradeTiers.contains("stone")) {
                List<String> tiers = new ArrayList<>(tradeTiers);
                tiers.add(0, "stone");
                tradeTiers = List.copyOf(tiers);
            }
            if (o.has("tradeTierPermissionPrefix")) {
                tradeTierPrefix = o.get("tradeTierPermissionPrefix")
                    .getAsString();
            }
            if (o.has("tradeOwnersCanSetTier")) {
                tradeOwnersCanSetTier = o.get("tradeOwnersCanSetTier")
                    .getAsBoolean();
            }
            if (o.has("tradeOperatorsHaveMaxTier")) {
                tradeOperatorsMaxTier = o.get("tradeOperatorsHaveMaxTier")
                    .getAsBoolean();
            }
            if (o.has("tradeTiersFromTeam")) {
                tradeTiersFromTeam = o.get("tradeTiersFromTeam")
                    .getAsBoolean();
            }
            if (o.has("tradeTierDiscounts")) {
                tradeTierDiscounts = o.get("tradeTierDiscounts")
                    .getAsBoolean();
            }
            if (o.has("tradeDiscounts") && o.get("tradeDiscounts")
                .isJsonArray()) {
                List<Integer> values = new ArrayList<>();
                o.getAsJsonArray("tradeDiscounts")
                    .forEach(e -> values.add(e.getAsInt()));
                if (!values.isEmpty()) {
                    tradeDiscounts = values.stream()
                        .mapToInt(Integer::intValue)
                        .toArray();
                }
            }
        } catch (Throwable ignored) {
            // keep defaults; a broken config must never take the server down
        }
    }

    public static synchronized void save() {
        Path file = file();
        try {
            Path dir = file.getParent();
            if (dir != null) Files.createDirectories(dir);
            JsonObject o = new JsonObject();
            o.addProperty("priceMode", flatMode ? "flat" : "computed");
            o.addProperty("flatPrice", flatPrice);
            o.addProperty("autoReloadSeconds", autoReloadSeconds);

            JsonArray tiers = new JsonArray();
            tradeTiers.forEach(tier -> tiers.add(new com.google.gson.JsonPrimitive(tier)));
            o.add("tradeTiers", tiers);
            o.addProperty("tradeTierPermissionPrefix", tradeTierPrefix);
            o.addProperty("tradeOwnersCanSetTier", tradeOwnersCanSetTier);
            o.addProperty("tradeOperatorsHaveMaxTier", tradeOperatorsMaxTier);
            o.addProperty("tradeTiersFromTeam", tradeTiersFromTeam);
            JsonArray discounts = new JsonArray();
            o.addProperty("tradeTierDiscounts", tradeTierDiscounts);
            for (int value : tradeDiscounts) discounts.add(new com.google.gson.JsonPrimitive(value));
            o.add("tradeDiscounts", discounts);
            Files.writeString(file, GSON.toJson(o));
        } catch (Throwable ignored) {}
    }

    public static boolean flatMode() {
        return flatMode;
    }

    public static void setFlatMode(boolean value) {
        flatMode = value;
    }

    /** Test-mode price of one item, in displayed gluons. */
    public static double flatPrice() {
        return flatPrice;
    }

    public static void setFlatPrice(double value) {
        flatPrice = Math.max(0D, Math.min(value, GluonStore.MAX_GLUONS));
    }

    public static int autoReloadSeconds() {
        return autoReloadSeconds;
    }

    /* ----------------------------------------------------------- trading */

    public static List<String> tradeTiers() {
        return tradeTiers;
    }

    public static String tradeTierPermissionPrefix() {
        return tradeTierPrefix == null ? "" : tradeTierPrefix;
    }

    public static boolean tradeOwnersCanSetTier() {
        return tradeOwnersCanSetTier;
    }

    public static boolean tradeTiersFromTeam() {
        return tradeTiersFromTeam;
    }

    public static boolean tradeOperatorsHaveMaxTier() {
        return tradeOperatorsMaxTier;
    }

    /** Discount in basis points for each tier step above the required one (index 0 = none). */
    public static boolean tradeTierDiscounts() {
        return tradeTierDiscounts;
    }

    public static int tradeDiscount(int tierDistance) {
        if (tierDistance <= 0) return 0;
        int index = Math.min(tierDistance, tradeDiscounts.length - 1);
        return Math.max(0, Math.min(10000, tradeDiscounts[index]));
    }

    /** Writes the current values back to disk (used by the commands). */
    public static synchronized void persist() {
        save();
    }
}
