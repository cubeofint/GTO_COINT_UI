package com.coint.blocks.drill;

import com.coint.blocks.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/** GeckoLib block entity for the electric drill: idle frame-0 pose until activated by an OP. */
public class ElectricDrillBlockEntity extends BlockEntity implements GeoAnimatable {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation BORE = RawAnimation.begin().thenLoop("bore");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public ElectricDrillBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ELECTRIC_DRILL_BE.get(), pos, state);
    }

    public static ElectricDrillBlockEntity create(BlockPos pos, BlockState state) {
        return new ElectricDrillBlockEntity(pos, state);
    }

    public boolean isActive() {
        BlockState state = getBlockState();
        return state.hasProperty(ElectricDrillBlock.ACTIVE) && state.getValue(ElectricDrillBlock.ACTIVE);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "drill", 0, this::drillState));
    }

    private PlayState drillState(AnimationState<ElectricDrillBlockEntity> state) {
        return state.setAndContinue(isActive() ? BORE : IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object object) {
        return level == null ? 0D : level.getGameTime();
    }
}
