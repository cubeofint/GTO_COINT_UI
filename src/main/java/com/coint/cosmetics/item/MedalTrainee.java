package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticRarity;
import net.minecraft.world.item.Item;

/**
 * 3D badge "Staff Medal (Trainee)" rendered with GeckoLib. Worn in the BODY category.
 */
public class MedalTrainee extends CosmeticItemBase {
    public MedalTrainee(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticCategory category() {
        // The badge floats on the player's chest, so it uses the medal anchor.
        return CosmeticCategory.MEDAL_ANCHOR;
    }

    @Override
    public CosmeticRarity rarity() {
        return CosmeticRarity.STAFF;
    }
}
