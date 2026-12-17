package com.coint.economy.trade.client;

import com.coint.economy.trade.TradeRegistry;
import com.gregtechceu.gtceu.integration.emi.multipage.MultiblockInfoEmiCategory;
import com.lowdragmc.lowdraglib.emi.ModularEmiRecipe;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;

/**
 * EMI page for the Trading Automaton preview, placed in GTCEu's "Multiblock Info" category.
 */
public final class TradeMachineEmiRecipe extends ModularEmiRecipe<WidgetGroup> {
    public TradeMachineEmiRecipe() {
        super(TradeMachinePreviewWidget::new);
        try {
            EmiStack controller = EmiStack.of(TradeRegistry.EXCHANGER_ITEM.get());
            outputs.add(controller);
            catalysts.add(controller);
            catalysts.add(EmiStack.of(TradeRegistry.TRADE_TOKEN.get()));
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
        return new ResourceLocation("coint_economy", "trade_machine_preview");
    }
}
