package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * Base class for cosmetic items: a single GeckoLib animatable instance with the asset convention
 * from {@link com.coint.cosmetics.api.CosmeticModelData} and the standard equip/unequip tooltip.
 * <p>
 * A new cosmetic only needs to extend this class and override
 * {@link com.coint.cosmetics.api.Cosmetic#category()} (plus optionally
 * {@link com.coint.cosmetics.api.Cosmetic#placement()} and
 * {@link com.coint.cosmetics.api.CosmeticItem#modelData()}).
 */
public abstract class CosmeticItemBase extends Item implements CosmeticItem {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final boolean premium;

    protected CosmeticItemBase(Properties properties) {
        this(properties, false);
    }

    protected CosmeticItemBase(Properties properties, boolean premium) {
        super(properties);
        this.premium = premium;
        // Makes animations/data work for a single shared item instance
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override
    public boolean isPremium() {
        return this.premium;
    }

    /** True while the wearer is running/flying fast; drives the "run" animation clips. */
    private boolean wearerMoving;

    /**
     * Called by {@code GeoCosmeticRenderer} every frame with the entity wearing this cosmetic,
     * so shared item animatables can react to the wearer's state (walking, flying, ...).
     */
    public void updateWearer(LivingEntity wearer) {
        this.wearerMoving = wearer instanceof Player player
                && (player.isSprinting()
                || player.getDeltaMovement().horizontalDistanceSqr() > 0.0095D);
    }

    /** Whether the current wearer is moving fast enough for a "run" animation. */
    protected boolean isWearerMoving() {
        return this.wearerMoving;
    }

    // No BEWLR here on purpose: item stacks (inventory, EMI, NEI) use a plain 2D item icon
    // from models/item/<id>.json. The 3D cosmetic itself is still rendered on the player by
    // CosmeticLayer + GeoCosmeticRenderer — the worn model is completely unaffected.

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("coint_cosmetics.tooltip.menu").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // No animations by default; override in the item if needed.
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    /** Keep animations running while the cosmetics GUI pauses the singleplayer world. */
    @Override
    public boolean shouldPlayAnimsWhileGamePaused() {
        return true;
    }
}
