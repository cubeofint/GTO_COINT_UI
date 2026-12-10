package com.coint.blocks.stargate;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * GT machine block entity that also drives the GeckoLib gate model.
 *
 * <p>Idle holds the first animation keyframe (the assembled gate); the animation only runs when
 * the gate is activated for a jump.</p>
 */
public class StargateMachineBlockEntity extends MetaMachineBlockEntity implements GeoAnimatable {
    private static final RawAnimation IDLE = RawAnimation.begin()
            .thenLoop("animation.stargate.idle");
    private static final RawAnimation ACTIVATE = RawAnimation.begin()
            .thenPlay("animation.stargate.activate")
            .thenLoop("animation.stargate.idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private AnimationController<StargateMachineBlockEntity> controller;
    private boolean activated;

    protected StargateMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static StargateMachineBlockEntity create(BlockEntityType<?> type, BlockPos pos,
                                                    BlockState state) {
        return new StargateMachineBlockEntity(type, pos, state);
    }

    public boolean isGateFormed() {
        return metaMachine instanceof StargateMachine gate && gate.isFormed();
    }

    /** Starts the dial animation; called when a jump is triggered (planet menu). */
    public void playActivation() {
        activated = true;
        if (controller != null) controller.forceAnimationReset();
    }

    public void stopActivation() {
        activated = false;
        if (controller != null) controller.forceAnimationReset();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controller = new AnimationController<>(this, "gate", 0, this::gateState);
        controllers.add(controller);
    }

    private PlayState gateState(AnimationState<StargateMachineBlockEntity> state) {
        if (!isGateFormed()) return PlayState.STOP;
        // Idle holds the assembled pose (first keyframe of the activation clip).
        return state.setAndContinue(activated ? ACTIVATE : IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object object) {
        return level == null ? 0 : level.getGameTime();
    }
}
