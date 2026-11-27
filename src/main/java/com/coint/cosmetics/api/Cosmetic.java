package com.coint.cosmetics.api;

/**
 * A wearable cosmetic. The category decides which slot it occupies and where it is drawn;
 * the placement decides the exact offset inside that category.
 */
public interface Cosmetic {
    CosmeticCategory category();

    /** Per-cosmetic placement override. Defaults to the category's placement. */
    default CosmeticPlacement placement() {
        return category().defaultPlacement();
    }
}
