package com.coint.ui.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * EMI's overlay tick runs on every client tick and asks {@code EmiScreenManager.isDisabled()}.
 * GTOLib (GregTech Odyssey) replaces that method with a check for Ad Astra's planets menu, but it
 * dereferences the player's container menu without a null check. Whenever there is no client
 * player (disconnect / reconnect / world swap) that throws a {@link NullPointerException} from a
 * client-tick handler and the game dies with "Unexpected error".
 *
 * <p>The mixin is a pure safety net: with a null player EMI is not usable anyway, so reporting
 * "disabled" is the correct answer. If GTOLib's own overwrite ever makes this injection
 * impossible, the mixin config uses {@code defaultRequire: 0} and is simply skipped.</p>
 */
@Mixin(targets = "dev.emi.emi.screen.EmiScreenManager", remap = false)
public class EmiScreenManagerNullGuard {
    @Inject(method = "isDisabled", at = @At("HEAD"), cancellable = true, remap = false)
    private static void coint$guardNullPlayer(CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().player == null) {
            cir.setReturnValue(true);
        }
    }
}
