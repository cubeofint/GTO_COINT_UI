package com.coint.cosmetics.api;

/**
 * Availability tier of a cosmetic, shown as a colored badge in the menu.
 * Colors: STAFF = orange, FREE = light green, DONATE = purple.
 */
public enum CosmeticRarity {
    STAFF(0xFFFFA500),
    FREE(0xFF9ACD32),
    DONATE(0xFFA259FF);

    private final int color;

    CosmeticRarity(int color) {
        this.color = color;
    }

    public int color() {
        return this.color;
    }
}
