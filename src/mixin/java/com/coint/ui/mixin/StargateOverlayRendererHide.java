package com.coint.ui.mixin;

import com.coint.blocks.stargate.StargateRenderHooks;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.client.renderer.machine.OverlayTieredMachineRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Same as {@link StargateMachineRendererHide}, for hatches that use the tiered overlay renderer. */
@Mixin(value = OverlayTieredMachineRenderer.class, remap = false)
public class StargateOverlayRendererHide {

    @Inject(method = "renderMachine", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void coint$hideStargateParts(List<BakedQuad> quads, MachineDefinition definition,
                                         MetaMachine machine, Direction frontFacing, Direction side,
                                         RandomSource random, Direction modelFacing, ModelState rotation,
                                         CallbackInfo ci) {
        if (StargateRenderHooks.shouldHide(machine)) {
            ci.cancel();
        }
    }
}
