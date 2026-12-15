package com.coint.recipes;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.registry.registrate.GTRegistrate;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * GT-style multiblocks: visible casing/frame/glass structure + a normal GT controller.
 * No GeckoLib/BER and no hidden shell: the structure is the machine.
 */
public final class CointRecipeMachines {
    public static final GTRegistrate REGISTRATE = GTRegistrate.create(CointRecipesMod.MOD_ID);

    private static MultiblockMachineDefinition photonicLoom;
    private static MultiblockMachineDefinition spacetimeCompressionChamber;
    private static MultiblockMachineDefinition stargateFoundry;
    private static MultiblockMachineDefinition infusionChamber;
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
                .tooltips(
                        Component.translatable("coint_recipes.tooltip.photonic_loom.1"),
                        Component.translatable("coint_recipes.tooltip.photonic_loom.2"),
                        Component.translatable("coint_recipes.tooltip.photonic_loom.3"))
                .register();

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
                .tooltips(
                        Component.translatable("coint_recipes.tooltip.spacetime_compression_chamber.1"),
                        Component.translatable("coint_recipes.tooltip.spacetime_compression_chamber.2"),
                        Component.translatable("coint_recipes.tooltip.spacetime_compression_chamber.3"))
                .register();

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
                .tooltips(
                        Component.translatable("coint_recipes.tooltip.stargate_foundry.1"),
                        Component.translatable("coint_recipes.tooltip.stargate_foundry.2"),
                        Component.translatable("coint_recipes.tooltip.stargate_foundry.3"))
                .register();

        infusionChamber = REGISTRATE.multiblock("infusion_chamber",
                        CointManaMultiblockMachine::new,
                        MetaMachineBlock::new,
                        MetaMachineItem::new,
                        CointRecipeMachineBlockEntity::create)
                .langValue("Advanced Imbuement Chamber")
                .rotationState(RotationState.NON_Y_AXIS)
                .recipeType(CointRecipeTypes.INFUSION != null ? CointRecipeTypes.INFUSION : GTRecipeTypes.ASSEMBLER_RECIPES)
                .appearanceBlock(CointRecipeMachines::infusionCasing)
                .pattern(CointRecipeMachines::infusionChamberPattern)
                .renderer(() -> new CointRecipeRenderer(
                        new ResourceLocation("gtocore", "block/casings/spell_prism_casing"),
                        new ResourceLocation("gtceu", "block/multiblock/gcym/large_centrifuge"),
                        CointRecipeMachines::infusionCasing))
                .tooltips(
                        Component.translatable("coint_recipes.tooltip.infusion_chamber.1"),
                        Component.translatable("coint_recipes.tooltip.infusion_chamber.2"),
                        Component.translatable("coint_recipes.tooltip.infusion_chamber.3"))
                .register();
    }

    private static Block infusionCasing() {
        return block("gtocore", "spell_prism_casing");
    }

    private static BlockPattern infusionChamberPattern(MultiblockMachineDefinition definition) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);
        for (String[] aisle : CointRecipePatterns.INFUSION_CHAMBER) pattern.aisle(aisle);

        Block casing = infusionCasing();
        Block glass = block("botania", "elf_glass");
        Block wood = block("gtocore", "infused_gold_reinforced_wooden_casing");

        List<PartAbility> hatchAbilities = new ArrayList<>();
        hatchAbilities.add(PartAbility.IMPORT_ITEMS);
        hatchAbilities.add(PartAbility.EXPORT_ITEMS);
        hatchAbilities.add(PartAbility.PARALLEL_HATCH);
        // All mana inputs register GTOPartAbility.INPUT_MANA (regular tiers and
        // wireless variants). GTO item buses use their own ability instances.
        addGtoAbility(hatchAbilities, "INPUT_MANA");
        addGtoAbility(hatchAbilities, "ITEMS_INPUT_BUS");
        addGtoAbility(hatchAbilities, "ITEMS_OUTPUT_BUS");

        TraceabilityPredicate hatches = Predicates.blocks(casing)
                .or(Predicates.abilities(hatchAbilities.toArray(new PartAbility[0])));

        return pattern
                .where('C', Predicates.blocks(casing))
                .where('G', Predicates.blocks(glass))
                .where('W', Predicates.blocks(wood))
                .where('X', Predicates.any())
                .where('K', Predicates.controller(definition))
                .where('H', hatches)
                .build();
    }

    /** Resolves a GTOCore-only PartAbility field without adding GTOCore to the compile classpath. */
    private static void addGtoAbility(List<PartAbility> out, String fieldName) {
        try {
            Class<?> holder = Class.forName("com.gtocore.api.machine.part.GTOPartAbility");
            Field field = holder.getField(fieldName);
            Object value = field.get(null);
            if (value instanceof PartAbility ability) out.add(ability);
        } catch (Throwable ignored) {
            // Optional integration: another GTOCore build may not expose this ability.
        }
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
                .where('B', casing(casing))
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
                .where('#', casing(casing))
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
        Block glass = block("gtocore", "chaos_infinity_glass");
        Block legacyGlass = block("gtocore", "infinity_glass");
        Block support = block("gtocore", "space_elevator_support");

        return pattern
                .where('F', Predicates.blocks(photonium))
                .where('B', casing(casing))
                .where('G', Predicates.blocks(glass).or(Predicates.blocks(legacyGlass)))
                .where('D', Predicates.blocks(support))
                .where('E', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.INPUT_ENERGY)))
                .where('M', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.MAINTENANCE)))
                .where('C', Predicates.controller(definition))
                .where('.', Predicates.any())
                .build();
    }

    /**
     * Any casing block can be swapped for an item/fluid/energy/maintenance part,
     * including AE2 pattern buffers and stocking hatches (they register the same
     * import/export abilities).
     */
    private static TraceabilityPredicate casing(Block casing) {
        return Predicates.blocks(casing).or(Predicates.abilities(
                PartAbility.IMPORT_ITEMS,
                PartAbility.EXPORT_ITEMS,
                PartAbility.IMPORT_FLUIDS,
                PartAbility.EXPORT_FLUIDS,
                PartAbility.INPUT_ENERGY,
                PartAbility.SUBSTATION_INPUT_ENERGY,
                PartAbility.INPUT_LASER,
                PartAbility.MAINTENANCE));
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

    public static MultiblockMachineDefinition infusionChamber() {
        return infusionChamber;
    }
}
