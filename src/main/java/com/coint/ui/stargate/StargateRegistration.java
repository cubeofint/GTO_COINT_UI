package com.coint.ui.stargate;

import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import net.minecraft.core.Direction;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * Registers the Stargate multiblock.
 *
 * <p>Timing matters: GTCEu machines must be created while GTOCore initialises its own machine list,
 * so {@code GTOMachines#init} is hooked by {@link com.coint.ui.mixin.GtoMachinesInit} and calls
 * {@link #registerDuringGtoInit()} at its tail.</p>
 */
public final class StargateRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create("coint_ui");
    private static MultiblockMachineDefinition gate;
    private static boolean listenersRegistered;

    private StargateRegistration() {}

    public static synchronized void registerEventListeners(IEventBus modBus) {
        if (listenersRegistered) return;
        listenersRegistered = true;
        REGISTRATE.registerEventListeners(modBus);
    }

    public static synchronized void registerDuringGtoInit() {
        if (gate != null) return;
        gate = REGISTRATE.multiblock("stargate", StargateMachine::new)
                .langValue("Stargate")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(StargateBlocks.CASING)
                .pattern(definition -> FactoryBlockPattern.start()
                        // Front elevation as built in game (7 wide x 7 tall, one block deep),
                        // strings are listed bottom -> top:
                        //   ..CKC..      K = controller (top centre)
                        //   .C...C.
                        //   C.....C
                        //   C.....C
                        //   C.....C
                        //   .C...C.
                        //   ..CCC..
                        .aisle("  CCC  ")
                        .aisle(" C   C ")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle(" C   C ")
                        .aisle("  CKC  ")
                        .where('K', Predicates.controller(definition))
                        .where('C', Predicates.blocks(StargateBlocks.CASING.get()))
                        .build())
                .shapeInfo(definition -> MultiblockShapeInfo.builder()
                        .aisle("  CCC  ")
                        .aisle(" C   C ")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle(" C   C ")
                        .aisle("  CKC  ")
                        .where('C', StargateBlocks.CASING)
                        .where('K', definition.get(), Direction.SOUTH)
                        .build(definition))
                .renderer(StargateRenderer::new)
                .register();
    }

    public static MultiblockMachineDefinition gate() {
        return gate;
    }
}
