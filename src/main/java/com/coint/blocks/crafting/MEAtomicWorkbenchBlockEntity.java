package com.coint.blocks.crafting;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import appeng.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * AE2 molecular-assembler-like endpoint for one Synthesis Horizon workbench tier.
 *
 * <p>It joins the ME network as a powered grid node, exposes
 * {@link ICraftingMachine}, accepts Workbench Patterns from adjacent AE2 Pattern
 * Providers, consumes the pushed ingredients, spends a little AE power while working
 * and inserts the crafted result directly back into the ME network storage.</p>
 */
public class MEAtomicWorkbenchBlockEntity extends BlockEntity
        implements IInWorldGridNodeHost, IActionHost, ICraftingMachine {
    private static final Logger LOGGER = LoggerFactory.getLogger("COINT:UI");

    private static final IGridNodeListener<MEAtomicWorkbenchBlockEntity> NODE_LISTENER =
            new IGridNodeListener<>() {
                @Override
                public void onSaveChanges(MEAtomicWorkbenchBlockEntity owner, IGridNode node) {
                    owner.setChanged();
                }
            };

    private final int tier;
    private final IManagedGridNode mainNode;

    private boolean nodeCreated;
    private String jobRecipeId = "";
    private int jobTicks;
    private int jobTicksTotal;
    private ItemStack jobResult = ItemStack.EMPTY;
    private ItemStack pendingOutput = ItemStack.EMPTY;
    private final List<ItemStack> heldInputs = new ArrayList<>();
    private @Nullable Direction pushDirection;

    public MEAtomicWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(CraftingRegistry.ME_WORKBENCH_BE.get(), pos, state);
        Block block = state.getBlock();
        this.tier = block instanceof MEAtomicWorkbenchBlock machine ? machine.tier() : 9;
        this.mainNode = GridHelper.createManagedNode(this, NODE_LISTENER)
                .setTagName("mainNode")
                .setInWorldNode(true)
                .setExposedOnSides(EnumSet.allOf(Direction.class))
                .setIdlePowerUsage(0.0D)
                .setVisualRepresentation(block.asItem())
                .setFlags(GridFlags.REQUIRE_CHANNEL);
    }

    public int tier() {
        return tier;
    }

    private static int ticksForTier(int tier) {
        return switch (tier) {
            case 9 -> 20;
            case 11 -> 40;
            case 13 -> 60;
            default -> 20;
        };
    }

    private boolean isBusy() {
        return !jobRecipeId.isEmpty() || !pendingOutput.isEmpty();
    }

    private void ensureNode() {
        if (nodeCreated || level == null || level.isClientSide) return;
        nodeCreated = true;
        mainNode.create(level, worldPosition);
    }

    /* --------------------------------------------------------------- crafting */

    @Override
    public PatternContainerGroup getCraftingMachineInfo() {
        Block block = getBlockState().getBlock();
        return new PatternContainerGroup(
                AEItemKey.of(block.asItem()),
                block.getName(),
                List.of(Component.translatable("coint_blocks.me_workbench.group_tier",
                        tier + "×" + tier)));
    }

    private @Nullable WorkbenchPatternDetails resolveDetails(IPatternDetails patternDetails) {
        if (patternDetails instanceof WorkbenchPatternDetails workbench) {
            return workbench;
        }
        // GTOLib may pass a parallel/copy wrapper that still references our pattern item.
        if (patternDetails == null || level == null) return null;
        try {
            AEItemKey definition = patternDetails.getDefinition();
            if (definition == null) return null;
            ItemStack stack = definition.toStack();
            String raw = WorkbenchPatternItem.getRecipeId(stack);
            if (raw == null) return null;
            var id = new net.minecraft.resources.ResourceLocation(raw);
            CraftingRecipe recipe = WorkbenchRecipeUtil.find(level, id);
            if (recipe == null) return null;
            return new WorkbenchPatternDetails(definition, id, recipe);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder, Direction where) {
        ensureNode();
        if (level == null || level.isClientSide) return false;
        if (!acceptsPlans()) {
            LOGGER.info("[COINT] ME workbench {} at {} rejected pattern: machine busy or offline",
                    tier, worldPosition);
            return false;
        }
        WorkbenchPatternDetails details = resolveDetails(patternDetails);
        if (details == null) {
            LOGGER.warn("[COINT] ME workbench {} at {} rejected unknown pattern {}",
                    tier, worldPosition, patternDetails);
            return false;
        }
        if (details.minSize() != tier) {
            LOGGER.info("[COINT] ME workbench {} at {} rejected recipe {} (needs {}x{})",
                    tier, worldPosition, details.recipeId(), details.minSize(), details.minSize());
            return false;
        }

        List<ItemStack> consumed = details.consumeInputs(inputHolder, level);
        if (consumed == null) {
            LOGGER.warn("[COINT] ME workbench {} at {} could not consume inputs for {}",
                    tier, worldPosition, details.recipeId());
            return false;
        }

        this.jobRecipeId = details.recipeId().toString();
        this.jobResult = details.resultPreview();
        this.jobTicks = 0;
        this.jobTicksTotal = ticksForTier(tier);
        this.heldInputs.clear();
        this.heldInputs.addAll(consumed);
        this.pushDirection = where;
        setChanged();
        LOGGER.info("[COINT] ME workbench {} at {} started {} -> {} ({} ticks)",
                tier, worldPosition, jobRecipeId, jobResult.getCount() + "x " + jobResult.getDisplayName().getString(),
                jobTicksTotal);
        return true;
    }

    @Override
    public boolean acceptsPlans() {
        ensureNode();
        // The provider already guarantees this machine is adjacent to an ME provider;
        // accepting while the grid node exists keeps crafting robust even if the
        // channel/power state is being recalculated during the same tick.
        return !isBusy() && (!nodeCreated || mainNode.getNode() != null);
    }

    /* --------------------------------------------------------------- ticking */

    /** Called every server tick by the block entity ticker. */
    public void serverTick() {
        if (level == null || level.isClientSide) return;
        ensureNode();

        if (!pendingOutput.isEmpty()) {
            pushPendingOutput();
            if (pendingOutput.isEmpty()) {
                setChanged();
                return;
            }
        }
        if (jobRecipeId.isEmpty()) return;

        IGrid grid = mainNode.getGrid();
        double cost = 10.0D;
        if (grid != null) {
            double extracted = grid.getEnergyService().extractAEPower(cost, Actionable.MODULATE,
                    PowerMultiplier.CONFIG);
            if (extracted + 1.0e-6D < cost) {
                return;
            }
        }

        jobTicks++;
        if (jobTicks < jobTicksTotal) {
            if ((jobTicks & 15) == 0) setChanged();
            return;
        }

        ItemStack output = jobResult.copy();
        String recipe = jobRecipeId;
        jobRecipeId = "";
        jobTicks = 0;
        jobTicksTotal = 0;
        jobResult = ItemStack.EMPTY;
        heldInputs.clear();
        pendingOutput = output;
        pushPendingOutput();
        setChanged();
        LOGGER.info("[COINT] ME workbench {} at {} finished {} -> {}{}",
                tier, worldPosition, recipe,
                output.getCount() + "x " + output.getDisplayName().getString(),
                pendingOutput.isEmpty() ? " (stored into ME)" : " (waiting for ME storage)");
    }

    /**
     * Primary output path: insert directly into the ME network storage (which also lets
     * the crafting CPU consume its expected output). If that fails, try the provider
     * side inventory and keep the stack pending for another tick.
     */
    private void pushPendingOutput() {
        if (pendingOutput.isEmpty() || level == null) return;
        ItemStack remaining = pendingOutput.copy();

        IGrid grid = mainNode.getGrid();
        if (grid != null) {
            MEStorage storage = grid.getStorageService().getInventory();
            AEItemKey key = AEItemKey.of(remaining);
            if (key != null) {
                long inserted = storage.insert(key, remaining.getCount(), Actionable.MODULATE,
                        actionSource());
                if (inserted > 0L) {
                    remaining.shrink((int) Math.min(inserted, remaining.getCount()));
                }
            }
        }
        if (!remaining.isEmpty() && pushDirection != null) {
            remaining = pushTo(remaining, pushDirection);
        }
        pendingOutput = remaining;
        if (pendingOutput.isEmpty()) pushDirection = null;
    }

    private ItemStack pushTo(ItemStack output, Direction direction) {
        if (output.isEmpty() || level == null) return output;
        BlockPos targetPos = worldPosition.relative(direction);
        BlockEntity target = level.getBlockEntity(targetPos);
        if (target == null) return output;
        var inventory = InternalInventory.wrapExternal(target, direction.getOpposite());
        if (inventory == null) return output;
        return inventory.addItems(output);
    }

    /* --------------------------------------------------------------- AE grid */

    private IActionSource actionSource() {
        return IActionSource.ofMachine(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ensureNode();
    }

    @Override
    public void setRemoved() {
        mainNode.destroy();
        super.setRemoved();
    }

    @Override
    public IGridNode getGridNode(Direction direction) {
        ensureNode();
        return mainNode.getNode();
    }

    @Override
    public IGridNode getActionableNode() {
        ensureNode();
        return mainNode.getNode();
    }

    @Override
    public AECableType getCableConnectionType(Direction direction) {
        return AECableType.SMART;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction facing) {
        if (capability == Capabilities.CRAFTING_MACHINE
                || capability == Capabilities.IN_WORLD_GRID_NODE_HOST) {
            return LazyOptional.of(() -> this).cast();
        }
        return super.getCapability(capability, facing);
    }

    /* --------------------------------------------------------------- persistence */

    /** Removes and returns everything currently held by the machine (for wrench dismantle). */
    public List<ItemStack> takeHeldItems() {
        List<ItemStack> drops = new ArrayList<>();
        for (ItemStack stack : heldInputs) {
            if (!stack.isEmpty()) drops.add(stack.copy());
        }
        if (!pendingOutput.isEmpty()) drops.add(pendingOutput.copy());
        heldInputs.clear();
        pendingOutput = ItemStack.EMPTY;
        jobRecipeId = "";
        jobTicks = 0;
        jobTicksTotal = 0;
        jobResult = ItemStack.EMPTY;
        pushDirection = null;
        setChanged();
        return drops;
    }

    public void dropHeldItems() {
        if (level == null || level.isClientSide) {
            heldInputs.clear();
            pendingOutput = ItemStack.EMPTY;
            return;
        }
        List<ItemStack> drops = takeHeldItems();
        double x = worldPosition.getX() + 0.5D;
        double y = worldPosition.getY() + 0.5D;
        double z = worldPosition.getZ() + 0.5D;
        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) Containers.dropItemStack(level, x, y, z, stack);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (nodeCreated) mainNode.saveToNBT(tag);
        if (!jobRecipeId.isEmpty()) {
            tag.putString("JobRecipe", jobRecipeId);
            tag.putInt("JobTicks", jobTicks);
            tag.putInt("JobTicksTotal", jobTicksTotal);
            if (!jobResult.isEmpty()) tag.put("JobResult", jobResult.save(new CompoundTag()));
        }
        if (!pendingOutput.isEmpty()) {
            tag.put("PendingOutput", pendingOutput.save(new CompoundTag()));
        }
        if (pushDirection != null) {
            tag.putInt("PushDirection", pushDirection.ordinal());
        }
        ListTag held = new ListTag();
        for (ItemStack stack : heldInputs) {
            if (!stack.isEmpty()) held.add(stack.save(new CompoundTag()));
        }
        tag.put("HeldInputs", held);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        mainNode.loadFromNBT(tag);
        jobRecipeId = tag.getString("JobRecipe");
        jobTicks = tag.getInt("JobTicks");
        jobTicksTotal = Math.max(1, tag.getInt("JobTicksTotal"));
        jobResult = tag.contains("JobResult", Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound("JobResult")) : ItemStack.EMPTY;
        pendingOutput = tag.contains("PendingOutput", Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound("PendingOutput")) : ItemStack.EMPTY;
        pushDirection = tag.contains("PushDirection")
                ? Direction.values()[Math.floorMod(tag.getInt("PushDirection"), Direction.values().length)]
                : null;
        heldInputs.clear();
        if (tag.contains("HeldInputs", Tag.TAG_LIST)) {
            ListTag held = tag.getList("HeldInputs", Tag.TAG_COMPOUND);
            for (int i = 0; i < held.size(); i++) {
                ItemStack stack = ItemStack.of(held.getCompound(i));
                if (!stack.isEmpty()) heldInputs.add(stack);
            }
        }
        if (jobRecipeId.isEmpty() || jobResult.isEmpty()) {
            jobRecipeId = "";
            jobTicks = 0;
            jobTicksTotal = 0;
            jobResult = ItemStack.EMPTY;
        }
    }
}
