package com.coint.economy.pricecalc;

import java.util.Map;

/**
 * Client-side cache of the public minimum unit prices synced from the server.
 *
 * <p>Kept in common code so the packet handler does not need client-only classes.</p>
 */
public final class PublicPrices {
    private static volatile Map<String, Long> PRICES = Map.of();

    private PublicPrices() {
    }

    public static void apply(Map<String, Long> prices) {
        PRICES = prices == null || prices.isEmpty() ? Map.of() : Map.copyOf(prices);
    }

    public static void clear() {
        PRICES = Map.of();
    }

    /** Fixed-point gluon units for one item, 0 when the server did not publish a price. */
    public static long priceOf(String itemId) {
        if (itemId == null || itemId.isBlank()) return 0L;
        return PRICES.getOrDefault(itemId, 0L);
    }

    public static int size() {
        return PRICES.size();
    }
}
