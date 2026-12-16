package com.coint.blocks.crafting;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Block item for an ME Auto-Workbench with tier/setup tooltip. */
public class MEAtomicWorkbenchItem extends BlockItem {
    private final int tier;

    public MEAtomicWorkbenchItem(Block block, Properties properties, int tier) {
        super(block, properties);
        this.tier = tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("coint_blocks.me_workbench.tooltip.1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("coint_blocks.me_workbench.tooltip.2",
                tier + "×" + tier).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("coint_blocks.me_workbench.tooltip.3")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("coint_blocks.me_workbench.tooltip.4")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("coint_blocks.me_workbench.tooltip.5")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
