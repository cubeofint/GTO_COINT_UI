package com.coint.cosmetics.api;

/**
 * Common-side flag that tells client animatables that the cosmetic menu is rendering its
 * preview player. Kept out of client-only classes so item controllers can read it safely.
 */
public final class CosmeticPreviewState {
    public static volatile boolean PREVIEWING;

    private CosmeticPreviewState() {
    }
}
