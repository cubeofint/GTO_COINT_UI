package com.coint.cosmetics.item;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticModelData;
import net.minecraft.resources.ResourceLocation;

/**
 * Thermal / engineer visor variation. Reuses the {@code coint_visor} geometry and placement
 * (head, -8.75px, rotated 180°, scale 0.6) but has its own texture.
 */
public class CointThermovisor extends CointVisor {

    public CointThermovisor(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticModelData modelData() {
        return new CosmeticModelData(
                new ResourceLocation(CosmeticMod.MOD_ID, "geo/coint_visor.geo.json"),
                new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/coint_thermovisor.png"),
                new ResourceLocation(CosmeticMod.MOD_ID, "animations/coint_visor.animation.json"));
    }
}
