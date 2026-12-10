package com.coint.blocks.stargate;

import com.coint.blocks.core.CointBlocksMod;
import com.coint.blocks.core.ModBlocks;
import com.coint.ui.CointUiMod;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import net.minecraft.core.Direction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/**
 * Registers the Stargate multiblock under the {@code coint_blocks} namespace.
 *
 * <p>GTCEu builds its machine registry during its own construction, so the definition is created
 * from {@link StargateAddon#registerMachiness()} (queued by {@code GTCommonProxyAddonMixin} right
 * before {@code GTMachines.init()}). The registrate listeners are attached lazily for that call.</p>
 */
public final class StargateRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(CointBlocksMod.MOD_ID);
    private static MultiblockMachineDefinition gate;
    private static boolean listenersRegistered;

    private StargateRegistration() {}

    /** Safe to call from any phase: attaches the registrate to the mod bus exactly once. */
    private static synchronized void ensureBus() {
        if (listenersRegistered) return;
        listenersRegistered = true;
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        REGISTRATE.registerEventListeners(bus);
        CointUiMod.LOGGER.info("[Stargate] registrate listeners attached");
    }

    public static void registerEventListeners(IEventBus modBus) {
        ensureBus();
    }

    public static synchronized void register() {
        if (gate != null) return;
        ensureBus();
        // The coremod call may run before the mod constructor; make sure the decoration
        // registry is attached so the casing block exists for the pattern.
        com.coint.blocks.core.CointBlocksMod.init(FMLJavaModLoadingContext.get().getModEventBus());
        debug("register start");
        CointUiMod.LOGGER.info("[Stargate] building multiblock definition");
        gate = REGISTRATE.multiblock("stargate_controller",
                        StargateMachine::new,
                        com.gregtechceu.gtceu.api.block.MetaMachineBlock::new,
                        com.gregtechceu.gtceu.api.item.MetaMachineItem::new,
                        com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity::createBlockEntity)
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
        debug("machine registered");
    }

    /** Appends a line to {@code config/coint_ui/stargate_debug.txt}; survives log filtering. */
    public static void debug(String message) {
        try {
            Path dir = FMLPaths.CONFIGDIR.get().resolve("coint_ui");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("stargate_debug.txt"),
                    LocalDateTime.now() + "  " + message + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // diagnostics must never break startup
        }
    }

    public static MultiblockMachineDefinition gate() {
        return gate;
    }
}
