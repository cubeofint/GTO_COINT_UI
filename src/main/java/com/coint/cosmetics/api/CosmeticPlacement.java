package com.coint.cosmetics.api;

/**
 * Where and how a cosmetic model is drawn on the player.
 *
 * @param anchor   player model part the offset is relative to
 * @param offsetX  blocks to the player's left
 * @param offsetY  blocks down
 * @param offsetZ  blocks forward (negative is in front of the body)
 * @param rotation rotation in degrees, applied X then Y then Z
 * @param scale    uniform scale of the model
 */
public record CosmeticPlacement(CosmeticAnchor anchor,
                                float offsetX, float offsetY, float offsetZ,
                                float rotationX, float rotationY, float rotationZ,
                                float scale) {

    public static final float PIXEL = 1.0F / 16.0F;

    /** No attachment, drawn at the player's feet. */
    public static final CosmeticPlacement NONE = new CosmeticPlacement(CosmeticAnchor.NONE, 0, 0, 0, 0, 0, 0, 1);
}
