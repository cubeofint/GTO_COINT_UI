package com.coint.recipes;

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
 */
public final class CointRecipeTypes {
    public static final ResourceLocation PHOTONIC_WEAVING_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "photonic_weaving");
    public static final ResourceLocation SPACETIME_COMPRESSION_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "spacetime_compression");
    public static final ResourceLocation STARGATE_ASSEMBLY_ID =
            new ResourceLocation(CointRecipesMod.MOD_ID, "stargate_assembly");

    public static GTRecipeType PHOTONIC_WEAVING;
    public static GTRecipeType SPACETIME_COMPRESSION;
    public static GTRecipeType STARGATE_ASSEMBLY;

    private static boolean initialized;

    private CointRecipeTypes() {}

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

        // Force GTRecipeTypes' static init before inspecting the registries:
        // it freezes RECIPE_TYPES/RECIPE_CATEGORIES at the end.
        String group = GTRecipeTypes.MULTIBLOCK;
        boolean typesFrozen = GTRegistries.RECIPE_TYPES.isFrozen();
        boolean categoriesFrozen = GTRegistries.RECIPE_CATEGORIES.isFrozen();
        if (typesFrozen) GTRegistries.RECIPE_TYPES.unfreeze();
        if (categoriesFrozen) GTRegistries.RECIPE_CATEGORIES.unfreeze();
        try {
            PHOTONIC_WEAVING = register(PHOTONIC_WEAVING_ID,
                    () -> new ItemStack(CointRecipeBlocks.PHOTONIC_LOOM_CASING_ITEM.get()));
            SPACETIME_COMPRESSION = register(SPACETIME_COMPRESSION_ID,
                    () -> new ItemStack(CointRecipeBlocks.SPACETIME_COMPRESSION_CASING_ITEM.get()));
            STARGATE_ASSEMBLY = register(STARGATE_ASSEMBLY_ID,
                    () -> new ItemStack(CointRecipeBlocks.STARGATE_FOUNDRY_CASING_ITEM.get()));
        } finally {
            if (typesFrozen) GTRegistries.RECIPE_TYPES.freeze();
            if (categoriesFrozen) GTRegistries.RECIPE_CATEGORIES.freeze();
        }
    }

    private static GTRecipeType register(ResourceLocation id, Supplier<ItemStack> icon) {
        GTRecipeType type = new GTRecipeType(id, GTRecipeTypes.MULTIBLOCK)
                .setMaxIOSize(9, 1, 2, 0)
                .setEUIO(IO.IN)
                .setSlotOverlay(false, false, GuiTextures.SLOT)
                .setProgressBar(GuiTextures.PROGRESS_BAR_ASSEMBLER,
                        ProgressTexture.FillDirection.LEFT_TO_RIGHT)
                .setSound(GTSoundEntries.ASSEMBLER)
                .setIconSupplier(icon);
        GTRegistries.RECIPE_TYPES.register(id, type);
        return type;
    }
}
