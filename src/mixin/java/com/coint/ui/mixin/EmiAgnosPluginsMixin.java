package com.coint.ui.mixin;

import com.coint.ui.emi.WorkbenchEmiPlugin;
import dev.emi.emi.platform.EmiAgnos;
import dev.emi.emi.registry.EmiPluginContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Append the workbench plugin to EMI's final plugin list. EMI returns an
 * immutable list, so build a mutable copy and replace the return value.
 */
@Mixin(value = EmiAgnos.class, remap = false)
public class EmiAgnosPluginsMixin {

    @Inject(method = "getPlugins", at = @At("RETURN"), cancellable = true, remap = false)
    private static void coint$addWorkbenchPlugin(CallbackInfoReturnable<List<EmiPluginContainer>> cir) {
        List<EmiPluginContainer> original = cir.getReturnValue();
        if (original == null) return;
        for (EmiPluginContainer plugin : original) {
            if ("coint_ui".equals(plugin.id())) return;
        }
        List<EmiPluginContainer> plugins = new ArrayList<>(original);
        plugins.add(new EmiPluginContainer(new WorkbenchEmiPlugin(), "coint_ui"));
        cir.setReturnValue(plugins);
    }
}
