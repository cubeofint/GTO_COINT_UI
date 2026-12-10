package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;

/**
 * Hamster respirator — a two-filter gas mask for the head slot.
 * <p>
 * Assets follow the item-id convention: {@code geo/respirator_homyak.geo.json},
 * {@code textures/models/respirator_homyak.png}.
 * <p>
 * The geo is authored in player feet-up space (y 23.2–28.5) with the mask facing −Z (the
 * player's front), so it needs the standard 1.5-block drop to the head pivot, no yaw, and the
 * usual 180° Z roll that cancels the entity renderer's flip. The model is authored 7.7 px
 * off-centre and 3.4 px behind the face plane, hence the X offset that recentres it and the
 * negative Z offset that brings it onto the face.
 */
public class RespiratorHomyak extends CosmeticItemBase {

    public RespiratorHomyak(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.HEAD_FACE;
    }

    @Override
    public CosmeticPlacement placement() {
        return new CosmeticPlacement(CosmeticAnchor.HEAD,
                7.73F * CosmeticPlacement.PIXEL, 1.5F, -0.53F,
                0.0F, 0.0F, 180.0F, 1.0F);
    }
}
