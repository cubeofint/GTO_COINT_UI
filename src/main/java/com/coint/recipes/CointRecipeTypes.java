package com.coint.recipes;

import com.coint.ui.CointUiMod;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.GTSoundEntries;
import com.lowdragmc.lowdraglib.gui.texture.ProgressTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * The three COINT multiblock recipe families.
 *
 * <p>Each type gets its own default {@link com.gregtechceu.gtceu.api.recipe.category.GTRecipeCategory},
 * so EMI shows three separate categories instead of dumping everything into the
 * vanilla assembler page.</p>
 *
 * <p>GTCEu freezes its recipe-type registry at the end of {@code GTRecipeTypes.init()},
 * and unfreezing later throws. The types are therefore registered from a mixin at the
 * head of that method; icons are attached later, during COINT mod construction.</p>
 */
public final class CointRecipeTypes {
    public static final ResourceLocation PHOTONIC_WEAVING_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "photonic_weaving");
    public static final ResourceLocation SPACETIME_COMPRESSION_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "spacetime_compression");
    public static final ResourceLocation STARGATE_ASSEMBLY_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "stargate_assembly");
    public static final ResourceLocation INFUSION_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "infusion");

    public static GTRecipeType PHOTONIC_WEAVING;
    public static GTRecipeType SPACETIME_COMPRESSION;
    public static GTRecipeType STARGATE_ASSEMBLY;
    public static GTRecipeType INFUSION;

    private static boolean registered;
    private static boolean iconsAttached;

    private CointRecipeTypes() {}

    /** Called from {@code GTRecipeTypes.init()} before GTCEu freezes its registries. */
    public static synchronized void registerEarly() {
        if (registered) return;
        registered = true;
        try {
            PHOTONIC_WEAVING = register(PHOTONIC_WEAVING_ID);
            SPACETIME_COMPRESSION = register(SPACETIME_COMPRESSION_ID);
            STARGATE_ASSEMBLY = register(STARGATE_ASSEMBLY_ID);
            INFUSION = registerInfusion(INFUSION_ID);
            CointUiMod.LOGGER.info("[COINT] registered recipe types: photonic_weaving, spacetime_compression, stargate_assembly, infusion");
        } catch (Throwable t) {
            CointUiMod.LOGGER.error("[COINT] failed to register custom recipe types", t);
        }
    }

    /** Called from COINT mod construction; the registries are already frozen here. */
    public static synchronized void init() {
        if (!registered) {
            // Should not happen: the GTRecipeTypes mixin registers before this.
            // Do not try to unfreeze - GTCEu forbids it in this phase.
            CointUiMod.LOGGER.error("[COINT] recipe types were not registered before GTCEu froze the registry");
            return;
        }
        attachIcons();
    }

    public static synchronized void attachIcons() {
        if (iconsAttached || PHOTONIC_WEAVING == null) return;
        iconsAttached = true;
        PHOTONIC_WEAVING.setIconSupplier(
                () -> new ItemStack(CointRecipeBlocks.PHOTONIC_LOOM_CASING_ITEM.get()));
        SPACETIME_COMPRESSION.setIconSupplier(
                () -> new ItemStack(CointRecipeBlocks.SPACETIME_COMPRESSION_CASING_ITEM.get()));
        STARGATE_ASSEMBLY.setIconSupplier(
                () -> new ItemStack(CointRecipeBlocks.STARGATE_FOUNDRY_CASING_ITEM.get()));
        if (INFUSION != null) {
            INFUSION.setIconSupplier(() -> {
                var definition = CointRecipeMachines.infusionChamber();
                return definition != null ? definition.asStack() : ItemStack.EMPTY;
            });
        }
    }

    private static GTRecipeType register(ResourceLocation id) {
        // GTOCore's recipe pipeline casts every registered type to
        // com.gtolib.api.recipe.RecipeType. Use that subclass directly; it also
        // provides the builder(String, Object...) method the CointCore JSON
        // loader looks for.
        GTRecipeType type = new com.gtolib.api.recipe.RecipeType(id, GTRecipeTypes.MULTIBLOCK)
                .setMaxIOSize(9, 1, 2, 0)
                .setMaxTooltips(9)
                .setEUIO(IO.IN)
                .setSlotOverlay(false, false, GuiTextures.SLOT)
                .setProgressBar(GuiTextures.PROGRESS_BAR_ASSEMBLER,
                        ProgressTexture.FillDirection.LEFT_TO_RIGHT)
                .setSound(GTSoundEntries.ASSEMBLER);
        GTRegistries.RECIPE_TYPES.register(id, type);
        return type;
    }

    private static GTRecipeType registerInfusion(ResourceLocation id) {
        // Mana-infusion recipes take up to four item ingredients (the Ars central
        // input plus up to three pedestal items) and produce one item; no EU is
        // involved. GTOCore's mana infuser uses the bath progress bar/sound.
        GTRecipeType type = new com.gtolib.api.recipe.RecipeType(id, GTRecipeTypes.MULTIBLOCK)
                .setMaxIOSize(9, 1, 0, 0)
                .setMaxTooltips(9)
                .setEUIO(IO.IN)
                .setSlotOverlay(false, false, GuiTextures.SLOT)
                .setProgressBar(GuiTextures.PROGRESS_BAR_BATH,
                        ProgressTexture.FillDirection.LEFT_TO_RIGHT)
                .setSound(GTSoundEntries.BATH);
        GTRegistries.RECIPE_TYPES.register(id, type);
        return type;
    }
}
