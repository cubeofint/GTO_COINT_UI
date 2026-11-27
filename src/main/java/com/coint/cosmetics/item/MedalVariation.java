package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticModelData;
import com.coint.cosmetics.api.CosmeticRarity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Staff medal variant. Uses the exact same geometry/UV/animation as {@link MedalTrainee};
 * only the texture (named after this item's registry id) differs between ranks.
 */
public class MedalVariation extends CosmeticItemBase {
    public MedalVariation(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.MEDAL_ANCHOR;
    }

    @Override
    public CosmeticRarity rarity() {
        return CosmeticRarity.STAFF;
    }

    @Override
    public CosmeticModelData modelData() {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey((Item) this);
        String path = id.getPath();
        return new CosmeticModelData(
                new ResourceLocation(id.getNamespace(), "geo/medal_trainee.geo.json"),
                new ResourceLocation(id.getNamespace(), "textures/models/" + path + "_v2.png"),
                new ResourceLocation(id.getNamespace(), "animations/medal_trainee.animation.json"));
    }
}
