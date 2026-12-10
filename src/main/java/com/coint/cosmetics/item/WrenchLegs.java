package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;

/**
 * Gearwright wrench: an adjustable wrench hanging from the belt at the right leg.
 * <p>
 * Uses the LEGS slot but is anchored to the torso, so it stays fixed to the belt while the
 * legs walk, instead of following a single thigh bone.
 */
public class WrenchLegs extends CosmeticItemBase {

    public WrenchLegs(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.LEGS;
    }

    @Override
    public CosmeticPlacement placement() {
        // The source model is authored next to a dummy player mannequin; those bones are stripped
        // from the shipped geo. The wrench itself sits at the left hip in feet-up space, so X moves
        // it to the right hip and Y=1.5 compensates the neck-origin torso anchor.
        // Fine tuning is done in game with /cointcosmetics debug wrench_legs.
        return new CosmeticPlacement(CosmeticAnchor.BODY,
                0.55F, 1.5F, -0.5F, 0.0F, 0.0F, 180.0F, 1.0F);
    }
}
