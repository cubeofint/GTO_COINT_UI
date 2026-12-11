package com.coint.blocks.stargate;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableCasingMachineRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.List;

/** Controller renderer: disappears once the gate is assembled (the model layer takes over). */
public class StargateRenderer extends WorkableCasingMachineRenderer {

    public StargateRenderer() {
        super(new ResourceLocation("coint_recipes", "block/stargate/controller_base"),
                new ResourceLocation("coint_recipes", "block/machines/stargate_controller"), false);
    }

    @Override
    public void renderMachine(List<BakedQuad> quads, MachineDefinition definition, MetaMachine machine,
                              Direction frontFacing, Direction side, RandomSource random,
                              Direction modelFacing, ModelState rotation) {
        if (machine instanceof StargateMachine gate && gate.isFormed()) {
            return;
        }
        super.renderMachine(quads, definition, machine, frontFacing, side, random, modelFacing, rotation);
    }
}
