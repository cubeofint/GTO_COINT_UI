package com.coint.blocks.stargate;

import com.coint.blocks.core.CointBlocksMod;
import com.coint.blocks.core.ModBlocks;
import com.coint.ui.CointUiMod;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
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
 * Registers the GT Stargate multiblock under the {@code coint_blocks} namespace.
 *
 * <p>The definition is built from a coremod hook at the tail of {@code GTOMachines#init()}; the
 * registrate itself is attached during mod construction so the blocks get their normal ids.</p>
 */
public final class StargateRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(CointBlocksMod.MOD_ID);
    private static MultiblockMachineDefinition gate;
    private static boolean listenersRegistered;

    /** Ring layout of the real build: 7 wide along the controller's facing, 7 tall, 1 deep. */
    public static final String[] GATE_PATTERN = {
            "  CCC  ",   // bottom
            " C   C ",
            "C     C",
            "C     C",
            "C     C",
            " C   C ",
            "  CKC  ",   // top: controller in the centre
    };

    private StargateRegistration() {}

    public static synchronized void registerEventListeners(IEventBus modBus) {
        if (listenersRegistered) return;
        listenersRegistered = true;
        REGISTRATE.registerEventListeners(modBus);
        CointUiMod.LOGGER.info("[Stargate] registrate listeners attached");
        debug("registrate listeners attached");
    }

    private static void ensureBus() {
        if (!listenersRegistered) {
            registerEventListeners(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }

    public static synchronized void register() {
        if (gate != null) return;
        ensureBus();
        // Make sure the decoration registry is attached even if the hook runs before the mod
        // constructor (coremod executes during GTOCore init).
        com.coint.blocks.core.CointBlocksMod.init(FMLJavaModLoadingContext.get().getModEventBus());
        debug("register start");
        try {
            gate = REGISTRATE.multiblock("stargate_controller",
                            StargateMachine::new,
                            com.gregtechceu.gtceu.api.block.MetaMachineBlock::new,
                            com.gregtechceu.gtceu.api.item.MetaMachineItem::new,
                            com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity::createBlockEntity)
                    .langValue("Stargate")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                    .appearanceBlock(ModBlocks.STARGATE_CASING)
                    // Ring plane contains the controller facing: width along FRONT, depth along LEFT.
                    .pattern(definition -> FactoryBlockPattern.start(
                                    RelativeDirection.FRONT, RelativeDirection.UP, RelativeDirection.LEFT)
                            .aisle(GATE_PATTERN)
                            .where('K', Predicates.controller(definition))
                            // Any ring cell may hold an energy hatch instead of the hull.
                            .where('C', Predicates.blocks(ModBlocks.STARGATE_CASING.get())
                                    .or(Predicates.abilities(PartAbility.INPUT_ENERGY)))
                            .build())
                    .shapeInfo(definition -> MultiblockShapeInfo.builder()
                            .aisle(GATE_PATTERN)
                            .where('C', ModBlocks.STARGATE_CASING)
                            .where('K', definition.get(), Direction.SOUTH)
                            .build(definition))
                    .renderer(StargateRenderer::new)
                    .register();
            debug("machine registered");
        } catch (Throwable t) {
            debug("machine registration failed: " + t);
            throw t;
        }
    }

    public static MultiblockMachineDefinition gate() {
        return gate;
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
}
