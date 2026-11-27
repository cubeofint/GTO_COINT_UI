package com.coint.economy.economy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Two-layer item price registry.
 *
 * <ul>
 *   <li><b>manual</b> — set by an admin via {@code /cointeconomy price set}; always wins;</li>
 *   <li><b>computed</b> — imported from CointCore's recipe-tree calculator (flat test mode or
 *       real {@code computed_prices.json}).</li>
 * </ul>
 *
 * <p>Lookups stay O(1) and lock-free: the exchange window and the API can call
 * {@link #priceOf} on the server thread without touching the disk.</p>
 */
public final class PriceRegistry {
    public static final String SOURCE_MANUAL = "MAN";
    public static final String SOURCE_COMPUTED = "CMP";
    public static final String SOURCE_FLAT = "FLAT";

    private static final Map<String, Long> MANUAL = new ConcurrentHashMap<>();
    private static final Map<String, Long> COMPUTED = new ConcurrentHashMap<>();
    private static final Map<String, String> RECIPES = new ConcurrentHashMap<>();
    /** Stable display order from the price source (keeps curated test lists readable). */
    private static final Map<String, Integer> ORDER = new ConcurrentHashMap<>();

    private static volatile String computedSource = SOURCE_COMPUTED;
    private static volatile long computedAt;

    private PriceRegistry() {}

    /** Gluons for one item; manual price if present, else the computed one, else 0. */
    public static long priceOf(String itemId) {
        if (itemId == null || itemId.isBlank()) return 0L;
        Long manual = MANUAL.get(itemId);
        if (manual != null) return manual;
        return COMPUTED.getOrDefault(itemId, 0L);
    }

    public static boolean isManual(String itemId) {
        return itemId != null && MANUAL.containsKey(itemId);
    }

    /** MAN when overridden, otherwise the source of the last computed import. */
    public static String sourceOf(String itemId) {
        if (itemId == null) return "";
        if (MANUAL.containsKey(itemId)) return SOURCE_MANUAL;
        return COMPUTED.containsKey(itemId) ? computedSource : "";
    }

    public static String recipeOf(String itemId) {
        return itemId == null ? "" : RECIPES.getOrDefault(itemId, "");
    }

    /** Admin override (command / future price editor). */
    public static void set(String itemId, long price, String source) {
        if (itemId == null || itemId.isBlank()) return;
        MANUAL.put(itemId, Math.max(0L, Math.min(price, GluonStore.MAX_BALANCE)));
    }

    /** Drops the manual override; the computed price becomes visible again. */
    public static boolean remove(String itemId) {
        if (itemId == null) return false;
        return MANUAL.remove(itemId) != null;
    }

    public static void clearManual() {
        MANUAL.clear();
    }

    /** Replaces the whole computed layer atomically enough for readers. */
    public static void replaceComputed(Map<String, Long> prices, Map<String, String> recipes, String source) {
        COMPUTED.clear();
        RECIPES.clear();
        if (prices != null) {
            for (Map.Entry<String, Long> e : prices.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                COMPUTED.put(e.getKey(), Math.max(0L, Math.min(e.getValue(), GluonStore.MAX_BALANCE)));
            }
        }
        if (recipes != null) {
            for (Map.Entry<String, String> e : recipes.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) RECIPES.put(e.getKey(), e.getValue());
            }
        }
        computedSource = source == null || source.isBlank() ? SOURCE_COMPUTED : source;
        computedAt = System.currentTimeMillis();
    }

    public static void clearComputed() {
        COMPUTED.clear();
        RECIPES.clear();
        ORDER.clear();
        computedAt = 0L;
    }

    /** Optional display order for equal-price lists (flat test mode). */
    public static void setOrder(List<String> ids) {
        ORDER.clear();
        if (ids == null) return;
        int i = 0;
        for (String id : ids) {
            if (id != null) ORDER.put(id, i++);
        }
    }

    public static String computedSource() {
        return computedSource;
    }

    public static long computedAt() {
        return computedAt;
    }

    public static int manualCount() {
        return MANUAL.size();
    }

    public static int computedCount() {
        return COMPUTED.size();
    }

    /** Unique priced item count (manual overrides included once). */
    public static int size() {
        Set<String> ids = new HashSet<>(COMPUTED.keySet());
        ids.addAll(MANUAL.keySet());
        return ids.size();
    }

    /** Union with manual overrides applied, sorted by item id. Kept for API compatibility. */
    public static Map<String, Long> all() {
        Map<String, Long> out = new TreeMap<>(COMPUTED);
        out.putAll(MANUAL);
        return out;
    }

    /**
     * Dashboard list: manual overrides first (alphabetical), then computed prices descending
     * so the most valuable items are visible without scrolling.
     */
    public static List<PriceEntry> entries(int limit) {
        List<PriceEntry> out = new ArrayList<>();

        List<PriceEntry> manual = new ArrayList<>(MANUAL.size());
        for (Map.Entry<String, Long> e : MANUAL.entrySet()) {
            manual.add(new PriceEntry(e.getKey(), e.getValue(), SOURCE_MANUAL, ""));
        }
        manual.sort(Comparator.comparing(PriceEntry::itemId));
        out.addAll(manual);

        List<PriceEntry> computed = new ArrayList<>(COMPUTED.size());
        for (Map.Entry<String, Long> e : COMPUTED.entrySet()) {
            if (MANUAL.containsKey(e.getKey())) continue;
            computed.add(new PriceEntry(e.getKey(), e.getValue(), computedSource,
                    RECIPES.getOrDefault(e.getKey(), "")));
        }
        computed.sort(Comparator.comparingLong(PriceEntry::price).reversed()
                .thenComparingInt(e -> ORDER.getOrDefault(e.itemId(), Integer.MAX_VALUE))
                .thenComparing(PriceEntry::itemId));
        out.addAll(computed);

        if (limit > 0 && out.size() > limit) return new ArrayList<>(out.subList(0, limit));
        return out;
    }

    /** Drops both layers. Used by tests / full reset. */
    public static void clear() {
        MANUAL.clear();
        clearComputed();
    }
}
