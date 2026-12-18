package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;

/**
 * COINT info visor — a head-mounted HUD/goggle display.
 * <p>
 * Assets follow the item-id convention: {@code geo/coint_visor.geo.json},
 * {@code textures/models/coint_visor.png}. The placement is taken from the Blockbench
 * display settings ({@code head.translation = [0, -8.75, 0]}, which are in 1/16-block pixels).
 */
public class CointVisor extends CosmeticItemBase {

    public CointVisor(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        // Dedicated visor slot: can be worn together with horns, halo, crowns, ears and respirator.
        return CosmeticCategory.HEAD_VISOR;
    }

    /**
     * From COI_Visor_DS.json: head display translation [0, -8.75, 0] (in 1/16-block pixels).
     * Rolled 180 degrees around Z: the nose notch must be at the bottom, not on the forehead.
     * Y stays 0 — rotating 180 around Y sent the visor to the back of the head.
     * Scale 0.6 = 40% smaller than the raw export. The DS offset alone left the model a full
     * block ABOVE the head after the Z roll. Larger correction moves it DOWN: +1.0 was at the
     * neck, +0.2 was above the eyes, so +0.65 sits on the eyes.
     */
    @Override
    public CosmeticPlacement placement() {
        return new CosmeticPlacement(CosmeticAnchor.HEAD,
                0.0F, (-8.75F * CosmeticPlacement.PIXEL) + 0.65F, 0.0F,
                0.0F, 0.0F, 180.0F, 0.6F);
    }
}
