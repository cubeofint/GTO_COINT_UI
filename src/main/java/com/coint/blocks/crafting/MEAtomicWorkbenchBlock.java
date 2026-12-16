package com.coint.blocks.crafting;

import appeng.util.InteractionUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** AE2-connected automatic crafting version of one Synthesis Horizon workbench tier. */
public class MEAtomicWorkbenchBlock extends BaseEntityBlock {
    private final int tier;
    private final String id;

    public MEAtomicWorkbenchBlock(int tier, String id, Properties properties) {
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MEAtomicWorkbenchBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != CraftingRegistry.ME_WORKBENCH_BE.get()) return null;
        return (lvl, pos, st, be) -> {
            if (be instanceof MEAtomicWorkbenchBlockEntity machine) {
                machine.serverTick();
            }
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack tool = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && InteractionUtil.canWrenchDisassemble(tool)) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!player.mayInteract(level, pos)) return InteractionResult.FAIL;
            if (level instanceof ServerLevel serverLevel) {
                List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, serverLevel, pos,
                        level.getBlockEntity(pos), player, tool));
                if (level.getBlockEntity(pos) instanceof MEAtomicWorkbenchBlockEntity machine) {
                    drops.addAll(machine.takeHeldItems());
                }
                for (ItemStack stack : drops) {
                    if (!stack.isEmpty()) {
                        player.getInventory().placeItemBackInInventory(stack);
                    }
                }
                state.getBlock().playerWillDestroy(level, pos, state, player);
                level.removeBlock(pos, false);
                level.levelEvent(2001, pos, Block.getId(state));
            }
            return InteractionResult.CONSUME;
        }
        return super.use(state, level, pos, player, hand, hit);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (InteractionUtil.canWrenchDisassemble(player.getMainHandItem())) {
            return 1.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        return List.of(new ItemStack(state.getBlock().asItem()));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(state.getBlock().asItem());
    }

    @Override
    public void onRemove(BlockState oldState, Level level, BlockPos pos, BlockState newState,
                         boolean moving) {
        if (!oldState.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof MEAtomicWorkbenchBlockEntity machine) {
            machine.dropHeldItems();
        }
        super.onRemove(oldState, level, pos, newState, moving);
    }
}
