package com.coint.economy.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * The trading console: a player-owned access point to the server trade network, linked to the
 * owner's ME network. The block stores no goods — right-click opens the ModernUI terminal, and
 * every trade happens directly between two ME networks.
 */
public class ExchangerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ExchangerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ExchangerBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        return List.of(new ItemStack(TradeRegistry.EXCHANGER_ITEM.get()));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(TradeRegistry.EXCHANGER_ITEM.get());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        // A console is strictly player-owned: block every automation installer so a second
        // terminal cannot be planted through routers / deployers / formation planes.
        if (!(placer instanceof ServerPlayer serverPlacer)
                || serverPlacer.getServer() == null
                || serverPlacer.getServer().getPlayerList()
                        .getPlayer(serverPlacer.getUUID()) != serverPlacer) {
            level.destroyBlock(pos, false);
            return;
        }
        Player player = serverPlacer;
        if (player instanceof ServerPlayer serverPlayer
                && TradeTiers.playerTier(serverPlayer) < TradeTiers.minConsoleTier()) {
            Notices.error(serverPlayer, "Торгомат доступен с эпохи "
                    + TradeTiers.name(TradeTiers.minConsoleTier()) + ".");
            level.destroyBlock(pos, !player.isCreative());
            return;
        }
        if (player instanceof ServerPlayer serverPlayer
                && hasConsole(serverPlayer.getServer(), serverPlayer.getUUID())) {
            Notices.error(serverPlayer, "У тебя уже есть торгомат. Один игрок — один терминал.");
            level.destroyBlock(pos, !player.isCreative());
            return;
        }
        if (level.getBlockEntity(pos) instanceof ExchangerBlockEntity console) {
            console.setOwner(player);
        }
    }

    /** True while the player's registered console still exists (stale records are cleaned). */
    private static boolean hasConsole(net.minecraft.server.MinecraftServer server,
                                      java.util.UUID owner) {
        if (server == null || owner == null) {
            return false;
        }
        ConsoleRegistry registry = ConsoleRegistry.get(server.overworld());
        ConsoleRegistry.Entry entry = registry.consoleOf(owner);
        if (entry == null) {
            return false;
        }
        net.minecraft.server.level.ServerLevel level = server.getLevel(
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.DIMENSION, entry.dimension()));
        if (level == null) {
            return false;
        }
        if (!level.hasChunkAt(entry.pos())) {
            return true;   // cannot verify, assume it still stands
        }
        if (level.getBlockEntity(entry.pos()) instanceof ExchangerBlockEntity) {
            return true;
        }
        registry.unregister(owner, entry.pos());
        return false;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof ExchangerBlockEntity console
                && player instanceof ServerPlayer serverPlayer) {
            if (console.getOwnerUuid() != null
                    && console.getOwnerUuid().equals(serverPlayer.getUUID())
                    && TradeTiers.playerTier(serverPlayer) < TradeTiers.minConsoleTier()) {
                Notices.error(serverPlayer, "Торгомат доступен с эпохи "
                        + TradeTiers.name(TradeTiers.minConsoleTier()) + ".");
                return InteractionResult.CONSUME;
            }
            S2COpenTerminalPacket.refresh(serverPlayer, console);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState oldState, Level level, BlockPos pos, BlockState newState,
                         boolean moving) {
        if (!oldState.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof ExchangerBlockEntity console) {
            console.forgetConsole();
        }
        super.onRemove(oldState, level, pos, newState, moving);
    }
}
