package com.coint.blocks.stargate;

import com.coint.ui.CointUiMod;
import com.coint.blocks.core.CointBlocksMod;
import com.coint.blocks.core.ModBlocks;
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
 * Registers the Stargate multiblock under the {@code coint_blocks} namespace.
 *
 * <p>GTCEu machine definitions have to be created while the machine registry is still open, so the
 * registration runs from {@code GTOMachines#init} (mixin hook) and has a late fallback in
 * {@link StargateSetup}.</p>
 */
public final class StargateRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(CointBlocksMod.MOD_ID);
    private static MultiblockMachineDefinition gate;
    private static boolean listenersRegistered;

    private StargateRegistration() {}

    public static synchronized void registerEventListeners(IEventBus modBus) {
        if (listenersRegistered) return;
        listenersRegistered = true;
        REGISTRATE.registerEventListeners(modBus);
        CointUiMod.LOGGER.info("[Stargate] registrate listeners attached");
    }

    public static synchronized void register() {
        if (gate != null) return;
        CointUiMod.LOGGER.info("[Stargate] building multiblock definition");
        gate = REGISTRATE.multiblock("stargate", StargateMachine::new)
                .langValue("Stargate")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                .appearanceBlock(ModBlocks.STARGATE_CASING)
                .pattern(definition -> FactoryBlockPattern.start()
                        // 7 wide x 7 tall, one block deep; strings are listed bottom -> top.
                        .aisle("  CCC  ")
                        .aisle(" C   C ")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle(" C   C ")
                        .aisle("  CKC  ")
                        .where('K', Predicates.controller(definition))
                        .where('C', Predicates.blocks(ModBlocks.STARGATE_CASING.get()))
                        .build())
                .shapeInfo(definition -> MultiblockShapeInfo.builder()
                        .aisle("  CCC  ")
                        .aisle(" C   C ")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle("C     C")
                        .aisle(" C   C ")
                        .aisle("  CKC  ")
                        .where('C', ModBlocks.STARGATE_CASING)
                        .where('K', definition.get(), Direction.SOUTH)
                        .build(definition))
                .renderer(StargateRenderer::new)
                .register();
        CointUiMod.LOGGER.info("[Stargate] machine registered");
    }

    public static MultiblockMachineDefinition gate() {
        return gate;
    }
}
