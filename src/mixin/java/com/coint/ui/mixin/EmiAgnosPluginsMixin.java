package com.coint.ui.mixin;

import com.coint.ui.emi.WorkbenchEmiPlugin;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.platform.EmiAgnos;
import dev.emi.emi.registry.EmiPluginContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Append the workbench plugin to EMI's final plugin list. Targeting the public
 * getPlugins() bridge is safer than the Forge-specific implementation, which
 * GTOLib also mixes into.
 */
@Mixin(value = EmiAgnos.class, remap = false)
public class EmiAgnosPluginsMixin {

    @Inject(method = "getPlugins", at = @At("RETURN"), remap = false)
    private static void coint$addWorkbenchPlugin(CallbackInfoReturnable<List<EmiPluginContainer>> cir) {
        List<EmiPluginContainer> plugins = cir.getReturnValue();
        if (plugins == null) return;
        for (EmiPluginContainer plugin : plugins) {
            if ("coint_ui".equals(plugin.id())) return;
        }
        plugins.add(new EmiPluginContainer(new WorkbenchEmiPlugin(), "coint_ui"));
    }
}
