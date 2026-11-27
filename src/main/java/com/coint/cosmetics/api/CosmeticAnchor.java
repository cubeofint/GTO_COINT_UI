package com.coint.cosmetics.api;

/**
 * Player model part a cosmetic is attached to.
 * <p>
 * The offset in {@link CosmeticPlacement} is applied in this part's local space, where
 * +X = player's left, +Y = down and -Z = forward.
 */
public enum CosmeticAnchor {
    /** Top of the head (origin at the neck). */
    HEAD,
    /** Torso (origin at the neck). */
    BODY,
    /** Not attached to a body part; rendered at the player's position (auras, pets). */
    NONE
}
