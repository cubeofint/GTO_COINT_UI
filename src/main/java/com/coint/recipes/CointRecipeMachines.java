package com.coint.recipes;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.MultiblockShapeInfo;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * GT-style multiblocks: visible casing/frame/glass structure + a normal GT controller.
 * No GeckoLib/BER and no hidden shell: the structure is the machine.
 */
public final class CointRecipeMachines {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(CointRecipesMod.MOD_ID);

    private static MultiblockMachineDefinition photonicLoom;
    private static MultiblockMachineDefinition spacetimeCompressionChamber;
    private static MultiblockMachineDefinition stargateFoundry;
    private static boolean listenersRegistered;

    private CointRecipeMachines() {}

    public static synchronized void registerEventListeners(IEventBus modBus) {
        if (listenersRegistered) return;
        listenersRegistered = true;
        REGISTRATE.registerEventListeners(modBus);
    }

    /** Called from the coremod hook at the tail of {@code GTOMachines#init()}. */
    public static synchronized void register() {
        if (photonicLoom != null) return;

        // Register the Stargate before GTOCore/GTCEu freeze GTRegistries.MACHINES.
        // The late coremod hook runs after the freeze, so the definition would be
        // missing from EMI's multiblock catalogue.
        try {
            com.coint.blocks.stargate.StargateRegistration.register();
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.error("[COINT] early Stargate registration failed", t);
        }

        photonicLoom = REGISTRATE.multiblock("photonic_loom",
                        CointRecipeMachine::new,
                        MetaMachineBlock::new,
                        MetaMachineItem::new,
                        CointRecipeMachineBlockEntity::create)
                .langValue("Photonic Loom")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(CointRecipeTypes.PHOTONIC_WEAVING != null ? CointRecipeTypes.PHOTONIC_WEAVING : GTRecipeTypes.ASSEMBLER_RECIPES)
                .appearanceBlock(CointRecipeBlocks.PHOTONIC_LOOM_CASING)
                .pattern(CointRecipeMachines::photonicLoomPattern)
                .renderer(() -> new CointRecipeRenderer(
                        new ResourceLocation("coint_recipes", "block/photonic_loom_casing/all"),
                        new ResourceLocation("coint_recipes", "block/machines/photonic_loom"),
                        CointRecipeBlocks.PHOTONIC_LOOM_CASING))
                .register();
        photonicLoom.setShapes(() -> List.of(buildShape(
                photonicLoom, CointRecipePatterns.PHOTONIC_LOOM,
                Map.of(
                        'A', () -> block("gtocore", "graviton_field_constraint_casing"),
                        'B', CointRecipeBlocks.PHOTONIC_LOOM_CASING,
                        'C', () -> block("gtceu", "fusion_coil"),
                        'G', () -> block("gtceu", "fusion_glass"),
                        'E', CointRecipeBlocks.PHOTONIC_LOOM_CASING,
                        'M', CointRecipeBlocks.PHOTONIC_LOOM_CASING,
                        'I', CointRecipeBlocks.PHOTONIC_LOOM_CASING,
                        'O', CointRecipeBlocks.PHOTONIC_LOOM_CASING),
                'K')));

        spacetimeCompressionChamber = REGISTRATE.multiblock("spacetime_compression_chamber",
                        CointRecipeMachine::new,
                        MetaMachineBlock::new,
                        MetaMachineItem::new,
                        CointRecipeMachineBlockEntity::create)
                .langValue("Spacetime Compression Chamber")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(CointRecipeTypes.SPACETIME_COMPRESSION != null ? CointRecipeTypes.SPACETIME_COMPRESSION : GTRecipeTypes.ASSEMBLER_RECIPES)
                .appearanceBlock(CointRecipeBlocks.SPACETIME_COMPRESSION_CASING)
                .pattern(CointRecipeMachines::spacetimeCompressionPattern)
                .renderer(() -> new CointRecipeRenderer(
                        new ResourceLocation("coint_recipes", "block/spacetime_compression_casing/all"),
                        new ResourceLocation("coint_recipes", "block/machines/spacetime_compression_chamber"),
                        CointRecipeBlocks.SPACETIME_COMPRESSION_CASING))
                .register();
        spacetimeCompressionChamber.setShapes(() -> List.of(buildShape(
                spacetimeCompressionChamber, CointRecipePatterns.SPACETIME_COMPRESSION,
                Map.of(
                        '#', CointRecipeBlocks.SPACETIME_COMPRESSION_CASING,
                        'F', () -> block("gtocore", "graviton_field_constraint_casing"),
                        'G', () -> block("gtocore", "chaos_infinity_glass"),
                        'K', () -> block("gtocore", "eternity_coil_block"),
                        'E', CointRecipeBlocks.SPACETIME_COMPRESSION_CASING,
                        'M', CointRecipeBlocks.SPACETIME_COMPRESSION_CASING),
                'C')));

        stargateFoundry = REGISTRATE.multiblock("stargate_foundry",
                        CointRecipeMachine::new,
                        MetaMachineBlock::new,
                        MetaMachineItem::new,
                        CointRecipeMachineBlockEntity::create)
                .langValue("Stargate Foundry")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(CointRecipeTypes.STARGATE_ASSEMBLY != null ? CointRecipeTypes.STARGATE_ASSEMBLY : GTRecipeTypes.ASSEMBLER_RECIPES)
                .appearanceBlock(CointRecipeBlocks.STARGATE_FOUNDRY_CASING)
                .pattern(CointRecipeMachines::stargateFoundryPattern)
                .renderer(() -> new CointRecipeRenderer(
                        new ResourceLocation("coint_recipes", "block/stargate_foundry_casing/all"),
                        new ResourceLocation("coint_recipes", "block/machines/stargate_foundry"),
                        CointRecipeBlocks.STARGATE_FOUNDRY_CASING))
                .register();
        stargateFoundry.setShapes(() -> List.of(buildShape(
                stargateFoundry, CointRecipePatterns.STARGATE_FOUNDRY,
                Map.of(
                        'F', () -> block("gtocore", "photonium_frame"),
                        'B', CointRecipeBlocks.STARGATE_FOUNDRY_CASING,
                        'G', () -> block("gtocore", "infinity_glass"),
                        'D', () -> block("gtocore", "space_elevator_support"),
                        'E', CointRecipeBlocks.STARGATE_FOUNDRY_CASING,
                        'M', CointRecipeBlocks.STARGATE_FOUNDRY_CASING),
                'C')));
    }

    private static MultiblockShapeInfo buildShape(MultiblockMachineDefinition definition,
                                                  String[][] pattern,
                                                  Map<Character, Supplier<? extends Block>> blocks,
                                                  char controller) {
        var builder = MultiblockShapeInfo.builder();
        for (String[] aisle : pattern) {
            builder.aisle(aisle);
        }
        for (var entry : blocks.entrySet()) {
            builder.where(entry.getKey(), entry.getValue());
        }
        builder.where(controller, definition, Direction.SOUTH);
        return builder.build(definition);
    }

    private static BlockPattern photonicLoomPattern(MultiblockMachineDefinition definition) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);
        for (String[] aisle : CointRecipePatterns.PHOTONIC_LOOM) pattern.aisle(aisle);

        Block casing = CointRecipeBlocks.PHOTONIC_LOOM_CASING.get();
        Block graviton = block("gtocore", "graviton_field_constraint_casing");
        Block coil = block("gtceu", "fusion_coil");
        Block glass = block("gtceu", "fusion_glass");

        return pattern
                .where('A', Predicates.blocks(graviton))
                .where('B', Predicates.blocks(casing))
                .where('C', Predicates.blocks(coil))
                .where('G', Predicates.blocks(glass))
                .where('K', Predicates.controller(definition))
                .where('E', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.INPUT_ENERGY)))
                .where('M', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.MAINTENANCE)))
                .where('F', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)))
                .where('I', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.IMPORT_ITEMS)))
                .where('O', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.EXPORT_ITEMS)))
                .where(' ', Predicates.any())
                .build();
    }

    private static BlockPattern spacetimeCompressionPattern(MultiblockMachineDefinition definition) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);
        for (String[] aisle : CointRecipePatterns.SPACETIME_COMPRESSION) pattern.aisle(aisle);

        Block casing = CointRecipeBlocks.SPACETIME_COMPRESSION_CASING.get();
        Block graviton = block("gtocore", "graviton_field_constraint_casing");
        Block glass = block("gtocore", "chaos_infinity_glass");
        Block coil = block("gtocore", "eternity_coil_block");

        return pattern
                .where('#', Predicates.blocks(casing))
                .where('F', Predicates.blocks(graviton))
                .where('C', Predicates.controller(definition))
                .where('G', Predicates.blocks(glass))
                .where('K', Predicates.blocks(coil))
                .where('E', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.INPUT_ENERGY)))
                .where('M', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.MAINTENANCE)))
                .where('.', Predicates.any())
                .build();
    }

    private static BlockPattern stargateFoundryPattern(MultiblockMachineDefinition definition) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);
        for (String[] aisle : CointRecipePatterns.STARGATE_FOUNDRY) pattern.aisle(aisle);

        Block casing = CointRecipeBlocks.STARGATE_FOUNDRY_CASING.get();
        Block photonium = block("gtocore", "photonium_frame");
        Block glass = block("gtocore", "infinity_glass");
        Block support = block("gtocore", "space_elevator_support");

        return pattern
                .where('F', Predicates.blocks(photonium))
                .where('B', Predicates.blocks(casing))
                .where('G', Predicates.blocks(glass))
                .where('D', Predicates.blocks(support))
                .where('E', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.INPUT_ENERGY)))
                .where('M', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.MAINTENANCE)))
                .where('C', Predicates.controller(definition))
                .where('.', Predicates.any())
                .build();
    }

    private static Block block(String modId, String path) {
        return Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(new ResourceLocation(modId, path)),
                modId + ":" + path);
    }

    public static MultiblockMachineDefinition photonicLoom() {
        return photonicLoom;
    }

    public static MultiblockMachineDefinition spacetimeCompressionChamber() {
        return spacetimeCompressionChamber;
    }

    public static MultiblockMachineDefinition stargateFoundry() {
        return stargateFoundry;
    }
}
