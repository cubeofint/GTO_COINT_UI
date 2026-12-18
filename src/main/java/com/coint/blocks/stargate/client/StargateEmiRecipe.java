package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateRegistration;
import com.coint.blocks.stargate.StargateRegistry;
import com.gregtechceu.gtceu.integration.emi.multipage.MultiblockInfoEmiCategory;
import com.lowdragmc.lowdraglib.emi.ModularEmiRecipe;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;

/**
 * EMI page for the Stargate preview, placed in GTCEu's "Multiblock Info" category.
 * Same layout as the trading machine preview with a 3D model / blocks toggle and layer stepping.
 */
public final class StargateEmiRecipe extends ModularEmiRecipe<WidgetGroup> {
    public StargateEmiRecipe() {
        super(StargatePreviewWidget::new);
        try {
            var gate = StargateRegistration.gate();
            if (gate != null) {
                EmiStack controller = EmiStack.of(gate.asStack());
                outputs.add(controller);
                catalysts.add(controller);
            }
            catalysts.add(EmiStack.of(new net.minecraft.world.item.ItemStack(StargateRegistry.CASING.get())));
        } catch (Throwable ignored) {
            // registry not ready: page still shows up in the category list
        }
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return MultiblockInfoEmiCategory.CATEGORY;
    }

    @Override
    public ResourceLocation getId() {
        return new ResourceLocation("coint_recipes", "stargate_multiblock_preview");
    }
}
