package com.coint.blocks.stargate;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import net.minecraft.client.Minecraft;

/** Client-side gate on GTCEu machine renderers: hide the parts of an assembled Stargate. */
public final class StargateRenderHooks {

    private StargateRenderHooks() {}

    public static boolean shouldHide(MetaMachine machine) {
        if (!(machine instanceof MultiblockPartMachine part)) return false;
        if (machine.getLevel() == null || machine.getLevel() != Minecraft.getInstance().level) {
            return false;
        }
        for (IMultiController controller : part.getControllers()) {
            if (controller != null && controller.self() instanceof StargateMachine gate && gate.isFormed()) {
                return true;
            }
        }
        return false;
    }
}
