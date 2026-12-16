package com.coint.blocks.stargate;

import com.coint.recipes.CointRecipesMod;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Registers the GT Stargate multiblock under the {@code coint_recipes} namespace.
 *
 * <p>The definition is built from a coremod hook at the tail of {@code GTOMachines#init()}; the
 * registrate itself is attached during mod construction so the blocks get their normal ids.</p>
 */
public final class StargateRegistration {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(CointRecipesMod.MOD_ID);
    private static MultiblockMachineDefinition gate;
    private static boolean listenersRegistered;

    /** Preview shape: exactly what GTOCore's export tool produced. */
    public static final String[][] PREVIEW_PATTERN = {
            {
                    "    DDD    ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA DDD AAA",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA DDD AAA",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA D D AAA",
                    "    DDD    ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "           ",
                    "    DDD    ",
                    "           ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AA  BBB  AA",
                    "AA B   B AA",
                    "AAB     BAA",
                    "AAB     BAA",
                    "AAB     BAA",
                    "AA B   B AA",
                    "AA  BCB  AA",
                    "AAA     AAA",
                    "AA A   A AA",
                    "AAAA   AAAA",
            },
            {
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AAA     AAA",
                    "AA A   A AA",
                    "AAAA   AAAA",
            },
            {
                    "           ",
                    "           ",
                    "           ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA     AAA",
                    "           ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA     AAA",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA     AAA",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
    };

    public static final String[][] GATE_PATTERN = {
            {
                    "AAA     AAA",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA     AAA",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA     AAA",
                    "           ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "           ",
                    "           ",
                    "           ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AA       AA",
                    "AAA     AAA",
                    "AA A   A AA",
                    "AAAA   AAAA",
            },
            {
                    "AA  BBB  AA",
                    "AA B   B AA",
                    "AAB     BAA",
                    "AAB     BAA",
                    "AAB     BAA",
                    "AA B   B AA",
                    "AA  BCB  AA",
                    "AAA     AAA",
                    "AA A   A AA",
                    "AAAA   AAAA",
            },
            {
                    "           ",
                    "    DDD    ",
                    "           ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA D D AAA",
                    "    DDD    ",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA DDD AAA",
                    " A       A ",
                    " A       A ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "AAA DDD AAA",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
            {
                    "    DDD    ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
                    "           ",
            },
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
        com.coint.recipes.CointRecipesMod.init(FMLJavaModLoadingContext.get().getModEventBus());
        debug("register start");
        try {
            gate = REGISTRATE.multiblock("stargate_controller",
                            StargateMachine::new,
                            com.gregtechceu.gtceu.api.block.MetaMachineBlock::new,
                            com.gregtechceu.gtceu.api.item.MetaMachineItem::new,
                            StargateMachineBlockEntity::create)
                    .langValue("Stargate")
                    .rotationState(RotationState.NON_Y_AXIS)
                    .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                    .appearanceBlock(StargateRegistry.CASING)
                    // Ring plane contains the controller facing: width along FRONT, depth along LEFT.
                    // GTO expects the definition inside the pattern (preview locates the
                    // controller through it) plus an explicit 'any' for spaces.
                    // Pattern exported by GTOCore's Debug Structure Writer (its own axes/order).
                    .pattern(definition -> {
                        FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);
                        for (String[] aisle : GATE_PATTERN) {
                            pattern.aisle(aisle);
                        }
                        return pattern
                                .where('A', Predicates.blocks(ForgeRegistries.BLOCKS.getValue(
                                        new ResourceLocation("gtocore", "photonium_frame"))))
                                .where('B', Predicates.blocks(StargateRegistry.CASING.get()))
                                .where('C', Predicates.controller(definition))
                                .where('D', Predicates.blocks(ForgeRegistries.BLOCKS.getValue(
                                        new ResourceLocation("gtocore", "space_elevator_support"))))
                                .where(' ', Predicates.any())
                                .build();
                    })
                    .renderer(StargateRenderer::new)
                    .tooltipBuilder((stack, lines) -> {
                        lines.add(net.minecraft.network.chat.Component.translatable("coint_recipes.tooltip.stargate_controller.1"));
                        lines.add(net.minecraft.network.chat.Component.translatable("coint_recipes.tooltip.stargate_controller.2"));
                        lines.add(net.minecraft.network.chat.Component.translatable("coint_recipes.tooltip.stargate_controller.3"));
                    })
                    .register();
            debug("machine registered");
            debug("renderXEI=" + gate.isRenderXEIPreview());
            // Explicit preview exported from the real structure: the pattern-driven
            // auto preview leaves the controller block invisible.
            gate.setShapes(() -> List.of(buildPreview(gate)));
            debug("shapes installed");            try {
                debug("in machines=" + (com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES.get(gate.getId()) == gate)
                        + " inValues=" + com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES.values().contains(gate)
                        + " machines=" + com.gregtechceu.gtceu.api.registry.GTRegistries.MACHINES.keys().size());
            } catch (Throwable t) {
                debug("machine registry probe failed: " + t);
            }
        } catch (Throwable t) {
            debug("machine registration failed: " + t);
            throw t;
        }
    }

    private static MultiblockShapeInfo buildPreview(MultiblockMachineDefinition definition) {
        try {
            var builder = MultiblockShapeInfo.builder();
            for (String[] aisle : PREVIEW_PATTERN) {
                builder.aisle(aisle);
            }
            MultiblockShapeInfo shape = builder
                    .where('A', () -> ForgeRegistries.BLOCKS.getValue(
                            new ResourceLocation("gtocore", "photonium_frame")))
                    .where('B', StargateRegistry.CASING)
                    .where('C', definition, Direction.SOUTH)
                    .where('D', () -> ForgeRegistries.BLOCKS.getValue(
                            new ResourceLocation("gtocore", "space_elevator_support")))
                    .build(definition);
            debug("preview built");
            return shape;
        } catch (Throwable t) {
            debug("preview build failed: " + t);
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
