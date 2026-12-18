package com.coint.economy.trade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Controller of the 2×3×1 Trading Automaton multiblock (5× MV machine hull + this controller on
 * the middle-left front cell). The block entity is the player-owned access point to the server
 * trade network, linked to the owner's ME network. Right-click opens the ModernUI terminal when
 * the structure is complete; every trade happens directly between two ME networks.
 */
public class ExchangerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** True while the 5 MV hull blocks around the controller form the complete 2×3×1 machine. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    private static volatile Block cachedMvHull;

    public ExchangerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH).setValue(FORMED, false));
    }

    /** The GTCEu MV machine hull used as the five casing blocks of the automaton. */
    public static Block mvHull() {
        Block block = cachedMvHull;
        if (block == null) {
            block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("gtceu", "mv_machine_casing"));
            cachedMvHull = block;
        }
        return block;
    }

    /** Checks the CC/KC/CC footprint seen from the front (controller = middle-left cell). */
    public static boolean structureFormed(BlockGetter level, BlockPos pos, BlockState state) {
        Block hull = mvHull();
        if (level == null || hull == null || state == null || !state.hasProperty(FACING)) return false;
        Direction facing = state.getValue(FACING);
        Direction right = facing.getCounterClockWise();
        return level.getBlockState(pos.above()).is(hull)
                && level.getBlockState(pos.above().relative(right)).is(hull)
                && level.getBlockState(pos.relative(right)).is(hull)
                && level.getBlockState(pos.below()).is(hull)
                && level.getBlockState(pos.below().relative(right)).is(hull);
    }

    /**
     * Client-side visual guard used by the casing render mixin: true when this MV casing block
     * is one of the five blocks of an assembled trading machine and must be drawn invisible
     * (the GeckoLib terminal model replaces it). The block itself stays untouched so WAILA,
     * collision and breaking still see the real casing.
     */
    public static boolean isHiddenCasingVisual(BlockGetter level, BlockPos pos, BlockState state) {
        if (level == null || pos == null || state == null) return false;
        Block hull = mvHull();
        if (hull == null || !state.is(hull)) return false;
        // Only the exact five casings of the formed CC/KC/CC footprint are hidden. A nearby
        // formed controller must not hide unrelated casings placed around the machine.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos controllerPos = pos.offset(dx, dy, dz);
                    BlockState controllerState = level.getBlockState(controllerPos);
                    if (!(controllerState.getBlock() instanceof ExchangerBlock)) continue;
                    if (!controllerState.hasProperty(FORMED) || !controllerState.getValue(FORMED)) continue;
                    Direction facing = controllerState.getValue(FACING);
                    Direction right = facing.getCounterClockWise();
                    boolean inFootprint = pos.equals(controllerPos.above())
                            || pos.equals(controllerPos.above().relative(right))
                            || pos.equals(controllerPos.relative(right))
                            || pos.equals(controllerPos.below())
                            || pos.equals(controllerPos.below().relative(right));
                    if (inFootprint && structureFormed(level, controllerPos, controllerState)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isFormedController(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ExchangerBlock
                && state.hasProperty(FORMED)
                && state.getValue(FORMED)
                && structureFormed(level, pos, state);
    }

    /** Recomputes the FORMED block state (no-op when unchanged or on the client). */
    public static void refreshFormed(Level level, BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide || state == null) return;
        if (!(state.getBlock() instanceof ExchangerBlock) || !state.hasProperty(FORMED)) return;
        boolean formed = structureFormed(level, pos, state);
        if (state.getValue(FORMED) != formed) {
            level.setBlock(pos, state.setValue(FORMED, formed), Block.UPDATE_ALL);
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (lvl, pos, st, be) -> {
            if (!(be instanceof ExchangerBlockEntity console)) return;
            long time = lvl.getGameTime();
            // Integrity is already re-checked immediately on neighbour changes / placement, so
            // the periodic safety check can run once every 2 seconds instead of every 8 ticks.
            // syncDisplay is also staggered to once per second (the old `(time & 19) == 0`
            // bitmask fired every 8 ticks together with the integrity check and scanned ME
            // storage / sent block updates too often).
            if (time % 40L == 20L) {
                refreshFormed(lvl, pos, lvl.getBlockState(pos));
            }
            if (time % 20L == 0L) {
                console.syncDisplay();
            }
        };
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide) refreshFormed(level, pos, state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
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
        refreshFormed(level, pos, level.getBlockState(pos));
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
            if (state.hasProperty(FORMED) && !state.getValue(FORMED)) {
                if (structureFormed(level, pos, state)) {
                    refreshFormed(level, pos, state);
                } else {
                    serverPlayer.displayClientMessage(Component.literal(
                                    "Не собран: нужны 5 × Корпус машины (MV) gtceu:mv_machine_casing (2×3).")
                            .withStyle(ChatFormatting.GOLD), true);
                    return InteractionResult.CONSUME;
                }
            }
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
        if (!oldState.is(newState.getBlock()) && level.isClientSide) {
            // The controller renderer no longer runs after a break: rebuild nearby sections so
            // the casing visuals come back immediately.
            final BlockPos removedPos = pos.immutable();
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.coint.economy.trade.client.ExchangerClientHooks
                            .markSectionsDirty(removedPos));
        }
        super.onRemove(oldState, level, pos, newState, moving);
    }
}
