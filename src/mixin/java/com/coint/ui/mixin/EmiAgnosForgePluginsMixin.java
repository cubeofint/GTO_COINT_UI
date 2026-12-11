package com.coint.ui.mixin;

import com.coint.ui.emi.WorkbenchEmiPlugin;
import dev.emi.emi.platform.forge.EmiAgnosForge;
import dev.emi.emi.registry.EmiPluginContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * EMI's Forge scanner did not pick up our @EmiEntrypoint class from the
 * multi-mod jar. Append the workbench plugin explicitly. The annotation on
 * WorkbenchEmiPlugin stays for other EMI builds; the id check avoids duplicates.
 */
@Mixin(value = EmiAgnosForge.class, remap = false)
public class EmiAgnosForgePluginsMixin {

    @Inject(method = "getPluginsAgnos", at = @At("RETURN"), remap = false)
    private void coint$addWorkbenchPlugin(CallbackInfoReturnable<List<EmiPluginContainer>> cir) {
        List<EmiPluginContainer> plugins = cir.getReturnValue();
        if (plugins == null) return;
        for (EmiPluginContainer plugin : plugins) {
            if ("coint_ui".equals(plugin.id())) return;
        }
        plugins.add(new EmiPluginContainer(new WorkbenchEmiPlugin(), "coint_ui"));
    }
}
