package com.coint.ui.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Replaces the vanilla Mojang splash with the COINT loading screen.
 *
 * <p>Forge builds its first overlay through {@code NoVizFallback.loadingOverlay} whenever
 * {@code earlyWindowControl} is off (the config the GTO pack ships with). Wrapping the returned
 * supplier is the least invasive seam: no accessors into {@link LoadingOverlay}'s private fields
 * are needed, and if Forge ever changes the class the mixin is simply skipped
 * ({@code defaultRequire: 0}).</p>
 *
 * <p>The replacement class lives in the main source set (Java 25) while mixins are compiled at
 * Java 17, so the factory is resolved reflectively instead of being linked directly.</p>
 */
@Mixin(targets = "net.minecraftforge.client.loading.NoVizFallback", remap = false)
public class LoadingOverlayHook {
    @Inject(method = "loadingOverlay", at = @At("RETURN"), cancellable = true, remap = false)
    private static void coint$replaceLoadingOverlay(Supplier<?> minecraft, Supplier<?> reload,
                                                    Consumer<Optional<Throwable>> onFinish,
                                                    boolean fadeIn,
                                                    CallbackInfoReturnable<Supplier<LoadingOverlay>> cir) {
        try {
            Class<?> factory = Class.forName("com.coint.ui.client.menu.CointLoadingOverlay");
            Object supplier = factory
                    .getMethod("supplier", Supplier.class, Supplier.class, Consumer.class, boolean.class)
                    .invoke(null, minecraft, reload, onFinish, fadeIn);
            if (supplier != null) {
                @SuppressWarnings("unchecked")
                Supplier<LoadingOverlay> typed = (Supplier<LoadingOverlay>) supplier;
                cir.setReturnValue(typed);
            }
        } catch (Throwable ignored) {
            // keep the vanilla splash
        }
    }
}
