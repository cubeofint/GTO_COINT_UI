package com.coint.blocks.crafting;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.EncodedPatternItem;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Encoded AE2 pattern for one Synthesis Horizon workbench recipe.
 *
 * <p>Crafted from an AE2 Blank Pattern + Logic Processor. Shift-right-click with the
 * pattern to open the recipe selector; the chosen recipe is stored in NBT and the
 * pattern is accepted by AE2 Pattern Providers, which dispatch it to the matching
 * ME Auto-Workbench tier.</p>
 */
public class WorkbenchPatternItem extends EncodedPatternItem {
    public static final String TAG_RECIPE = "cointRecipe";

    public WorkbenchPatternItem(Properties properties) {
        super(properties);
    }

    public ItemStack encode(ResourceLocation recipeId) {
        ItemStack stack = new ItemStack(this);
        encode(stack, recipeId);
        return stack;
    }

    public void encode(ItemStack stack, ResourceLocation recipeId) {
        if (stack == null || stack.isEmpty() || stack.getItem() != this) return;
        stack.getOrCreateTag().putString(TAG_RECIPE, recipeId.toString());
    }

    public static @Nullable String getRecipeId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof WorkbenchPatternItem)) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_RECIPE, Tag.TAG_STRING)) return null;
        String id = tag.getString(TAG_RECIPE);
        return id.isEmpty() ? null : id;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            WorkbenchPatternNetwork.openSelectorOnServer(serverPlayer, level, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            WorkbenchPatternNetwork.openSelectorOnServer(serverPlayer, level, stack);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public @Nullable IPatternDetails decode(ItemStack stack, Level level, boolean tryRecovery) {
        if (stack == null || stack.isEmpty() || stack.getItem() != this) return null;
        String raw = getRecipeId(stack);
        if (raw == null) return null;
        ResourceLocation id;
        try {
            id = new ResourceLocation(raw);
        } catch (Throwable t) {
            return null;
        }
        return decodeRecipe(AEItemKey.of(stack), id, level);
    }

    @Override
    public @Nullable IPatternDetails decode(AEItemKey what, Level level) {
        if (what == null || !what.hasTag()) return null;
        CompoundTag tag = what.getTag();
        if (tag == null || !tag.contains(TAG_RECIPE, Tag.TAG_STRING)) return null;
        String raw = tag.getString(TAG_RECIPE);
        if (raw.isEmpty()) return null;
        ResourceLocation id;
        try {
            id = new ResourceLocation(raw);
        } catch (Throwable t) {
            return null;
        }
        return decodeRecipe(what, id, level);
    }

    private static @Nullable IPatternDetails decodeRecipe(AEItemKey definition, ResourceLocation id,
                                                          Level level) {
        try {
            CraftingRecipe recipe = WorkbenchRecipeUtil.find(level, id);
            if (recipe == null) return null;
            return new WorkbenchPatternDetails(definition, id, recipe);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("coint_blocks.workbench_pattern.hint")
                .withStyle(ChatFormatting.GRAY));
        String raw = getRecipeId(stack);
        if (raw == null) {
            tooltip.add(Component.translatable("coint_blocks.workbench_pattern.empty")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        IPatternDetails details = decode(stack, level, false);
        if (details instanceof WorkbenchPatternDetails workbench) {
            ItemStack result = workbench.resultPreview();
            tooltip.add(Component.translatable("coint_blocks.workbench_pattern.output",
                    result.getCount(), result.getDisplayName()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("coint_blocks.workbench_pattern.tier",
                    workbench.minSize() + "\u00d7" + workbench.minSize())
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("coint_blocks.workbench_pattern.invalid")
                    .withStyle(ChatFormatting.RED));
        }
    }
}
