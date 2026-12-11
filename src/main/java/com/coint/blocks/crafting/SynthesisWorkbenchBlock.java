package com.coint.blocks.crafting;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * A single 1x1x1 workbench block. The crafting grid is transient and belongs to the
 * player's menu, like a vanilla crafting table: closing the screen puts the items back.
 */
public class SynthesisWorkbenchBlock extends Block {
    private final int tier;
    private final String id;

    public SynthesisWorkbenchBlock(int tier, String id, Properties properties) {
        super(properties);
        this.tier = tier;
        this.id = id;
    }

    public int tier() {
        return tier;
    }

    public String id() {
        return id;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            MenuProvider provider = new net.minecraft.world.SimpleMenuProvider(
                    (windowId, inventory, p) -> new SynthesisWorkbenchMenu(windowId, inventory, tier, pos),
                    Component.translatable("container.coint_blocks." + id));
            NetworkHooks.openScreen(serverPlayer, provider,
                    data -> {
                        data.writeVarInt(tier);
                        data.writeBlockPos(pos);
                    });
        }
        return InteractionResult.CONSUME;
    }
}
