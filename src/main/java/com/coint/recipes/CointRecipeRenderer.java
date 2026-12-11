package com.coint.recipes;

import com.gregtechceu.gtceu.client.renderer.machine.WorkableCasingMachineRenderer;
import net.minecraft.resources.ResourceLocation;

/** GT casing + animated front overlay for the COINT machines. */
public class CointRecipeRenderer extends WorkableCasingMachineRenderer {
    public CointRecipeRenderer(ResourceLocation baseCasing, ResourceLocation overlayDir) {
        super(baseCasing, overlayDir, false);
    }
}
