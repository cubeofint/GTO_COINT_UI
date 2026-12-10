package com.coint.cosmetics.slot;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticNames;
import com.coint.cosmetics.api.CosmeticVariants;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/**
 * The mod's cosmetic slots: one independent slot per {@link CosmeticCategory}, stored in the
 * player's persistent data (so it survives death and dimension changes) and synchronised to
 * clients with {@code S2CSyncCosmeticPacket}.
 */
public final class CosmeticSlots {
    private static final String ROOT_KEY = "coint_cosmetics";

    private CosmeticSlots() {
    }

    private static CompoundTag root(Player player) {
        CompoundTag data = player.getPersistentData();
        return data.contains(ROOT_KEY, Tag.TAG_COMPOUND) ? data.getCompound(ROOT_KEY) : new CompoundTag();
    }

    private static void saveRoot(Player player, CompoundTag root) {
        player.getPersistentData().put(ROOT_KEY, root);
    }

    public static ItemStack get(Player player, CosmeticCategory category) {
        CompoundTag root = root(player);
        return root.contains(category.id(), Tag.TAG_COMPOUND)
                ? ItemStack.of(root.getCompound(category.id()))
                : ItemStack.EMPTY;
    }

    public static void set(Player player, CosmeticCategory category, ItemStack stack) {
        CompoundTag root = root(player);
        if (stack.isEmpty()) {
            root.remove(category.id());
        } else {
            root.put(category.id(), stack.save(new CompoundTag()));
        }
        saveRoot(player, root);
    }

    /** All currently worn cosmetics, keyed by category. */
    public static Map<CosmeticCategory, ItemStack> getAll(Player player) {
        CompoundTag root = root(player);
        Map<CosmeticCategory, ItemStack> worn = new EnumMap<>(CosmeticCategory.class);
        for (CosmeticCategory category : CosmeticCategory.values()) {
            if (root.contains(category.id(), Tag.TAG_COMPOUND)) {
                worn.put(category, ItemStack.of(root.getCompound(category.id())));
            }
        }
        return worn;
    }

    public static boolean isEquipped(Player player, CosmeticCategory category) {
        return !get(player, category).isEmpty();
    }

    /**
     * Fix-up for cosmetics that moved to a different slot between versions (the New Year antlers
     * used to live in the HEAD slot before HEAD_EXTRA existed). Any worn item found in a slot that
     * no longer matches its category is moved to the right one if that slot is free.
     */
    public static void migrateSlots(Player player) {
        CompoundTag root = root(player);
        boolean changed = false;
        for (CosmeticCategory category : CosmeticCategory.values()) {
            if (!root.contains(category.id(), Tag.TAG_COMPOUND)) {
                continue;
            }
            ItemStack stack = ItemStack.of(root.getCompound(category.id()));
            if (!(stack.getItem() instanceof CosmeticItem cosmetic) || cosmetic.category() == category) {
                continue;
            }
            CosmeticCategory target = cosmetic.category();
            if (root.contains(target.id(), Tag.TAG_COMPOUND)) {
                // The real slot is already occupied: the stale entry is just dropped.
                root.remove(category.id());
            } else {
                root.put(target.id(), stack.save(new CompoundTag()));
                root.remove(category.id());
            }
            changed = true;
        }

        // Colour variants that used to be separate items (winter wings) become the palette item
        // plus a variant tag, so old worn NBT keeps working and the menu shows one card.
        for (CosmeticCategory category : CosmeticCategory.values()) {
            if (!root.contains(category.id(), Tag.TAG_COMPOUND)) {
                continue;
            }
            ItemStack stack = ItemStack.of(root.getCompound(category.id()));
            String legacyId = CosmeticVariants.idOf(stack.getItem());
            String canonical = CosmeticVariants.canonicalId(legacyId);
            if (canonical == null) {
                continue;
            }
            Item base = CosmeticMod.getCosmeticById(canonical).orElse(null);
            if (base == null) {
                continue;
            }
            ItemStack migrated = new ItemStack(base);
            CosmeticVariants.setVariant(migrated, CosmeticVariants.legacyVariantId(legacyId));
            root.put(category.id(), migrated.save(new CompoundTag()));
            changed = true;
        }

        if (changed) {
            saveRoot(player, root);
        }
    }

    /**
     * Moves the cosmetic item from the player's main hand into its category slot.
     *
     * @return true if something was equipped
     */
    public static boolean equip(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof CosmeticItem cosmetic)) {
            return false;
        }
        if (!equip(player, cosmetic.category(), held)) {
            return false;
        }
        held.shrink(1);
        return true;
    }

    /**
     * Equips an explicit cosmetic into its category slot, e.g. the one picked in the
     * {@code /cointcosmetics} menu. If the slot already holds another cosmetic it is
     * silently replaced — picking a different medal just swaps it, no manual unequip needed.
     * The slot is virtual, so the previous item is consumed (never returned or dropped).
     *
     * @return true if something was equipped
     */
    public static boolean equip(ServerPlayer player, CosmeticCategory category, ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof CosmeticItem)) {
            return false;
        }

        ItemStack previous = get(player, category);
        Component name = Component.literal(CosmeticNames.of(stack.getItem()));
        set(player, category, stack.copyWithCount(1));
        String verb = previous.isEmpty() ? "Wearing " : "Switched to ";
        player.displayClientMessage(
                Component.literal(verb + CosmeticNames.of(stack.getItem())).withStyle(ChatFormatting.GOLD),
                true);
        return true;
    }

    /**
     * Clears the cosmetic slot. The slot is virtual, so the item is consumed on unequip — it is
     * never returned to the inventory or dropped.
     *
     * @return true if something was unequipped
     */
    public static boolean unequip(ServerPlayer player, CosmeticCategory category) {
        ItemStack worn = get(player, category);
        if (worn.isEmpty()) {
            return false;
        }
        set(player, category, ItemStack.EMPTY);
        player.displayClientMessage(
                Component.literal("Took off " + CosmeticNames.of(worn.getItem())).withStyle(ChatFormatting.GRAY),
                true);
        return true;
    }

    /** Takes off every worn cosmetic. Used by sneak + right-click with an empty hand. */
    public static boolean unequip(ServerPlayer player) {
        boolean any = false;
        java.util.List<String> removed = new java.util.ArrayList<>();
        for (CosmeticCategory category : CosmeticCategory.values()) {
            ItemStack worn = get(player, category);
            if (worn.isEmpty()) continue;
            set(player, category, ItemStack.EMPTY);
            removed.add(CosmeticNames.of(worn.getItem()));
            any = true;
        }
        if (any) {
            player.displayClientMessage(
                    Component.literal("Took off " + String.join(", ", removed))
                            .withStyle(ChatFormatting.GRAY), true);
        }
        return any;
    }
}
