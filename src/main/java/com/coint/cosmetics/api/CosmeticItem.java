package com.coint.cosmetics.api;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.animatable.GeoItem;

/**
 * An item that can be worn as a cosmetic. Implement by extending
 * {@code com.coint.cosmetics.item.CosmeticItemBase}, which handles the GeckoLib item
 * rendering, tooltip and animation plumbing.
 */
public interface CosmeticItem extends Cosmetic, GeoItem {
    /**
     * Whether this cosmetic is a paid/donator item. Free by default. Paid items can still be
     * previewed by anyone in the menu, but equipping them is gated by {@code CosmeticAccess}.
     */
    default boolean isPremium() {
        return false;
    }

    /** Availability tier shown as a colored badge in the menu. FREE by default. */
    default CosmeticRarity rarity() {
        return isPremium() ? CosmeticRarity.DONATE : CosmeticRarity.FREE;
    }

    /**
     * Hides the item from the cosmetic menu grid. Used for legacy colour variants that were
     * merged into a single {@link PaletteCosmetic} item; they stay registered so old NBT and
     * battle-pass ids still resolve, and are migrated on login.
     */
    default boolean hiddenFromMenu() {
        return false;
    }

    /** True if this cosmetic exposes a settings panel (gear button when equipped). */
    default boolean hasSettings() {
        return false;
    }

    /**
     * Rotation lag in seconds for follower cosmetics (shoulder pets, drones): the model swings
     * after the player instead of snapping with the body yaw. {@code 0} = rigid attachment.
     */
    default float followLag() {
        return 0.0F;
    }

    /** Asset locations, by convention derived from the item id. */
    default CosmeticModelData modelData() {
        return CosmeticModelData.of(ForgeRegistries.ITEMS.getKey((Item) this));
    }

    /** Scale used when the item is rendered in hand / in the GUI. */
    default float guiScale() {
        return 2.5F;
    }

    /**
     * Placement for a specific palette variant id (for example a pet seat: {@code head},
     * {@code left}, {@code right}). Non-variant cosmetics just use {@link #placement()}.
     */
    default CosmeticPlacement placementForVariant(String variantId) {
        return placement();
    }

    /** Whether this cosmetic ships a {@code <texture>_glowmask.png} emissive layer. */
    default boolean hasGlowMask() {
        return false;
    }
}
