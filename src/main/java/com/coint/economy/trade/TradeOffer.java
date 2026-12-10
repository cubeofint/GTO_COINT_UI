package com.coint.economy.trade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * One catalog entry of a trading console.
 *
 * <p>An offer is pure metadata: the item is a <b>reference</b> to something the owner's ME network
 * stores, never a stack inside the block. {@code price} is gluons per single item, {@code limit}
 * caps how many items one purchase may take (0 = only the ME stock limits it).</p>
 */
public final class TradeOffer {
    public static final int DEFAULT_LIMIT = 256;

    private ItemStack item = ItemStack.EMPTY;
    private long price;
    private String tier = "";
    private int limit = DEFAULT_LIMIT;

    public TradeOffer(ItemStack item, long price, String tier, int limit) {
        this.item = normalizeItem(item);
        this.price = clampPrice(price);
        this.tier = TradeTiers.normalize(tier);
        this.limit = clampLimit(limit);
    }

    private TradeOffer() {
    }

    public static TradeOffer load(CompoundTag tag) {
        TradeOffer offer = new TradeOffer();
        offer.item = normalizeItem(ItemStack.of(tag.getCompound("Item")));
        offer.price = clampPrice(tag.getLong("Price"));
        offer.tier = TradeTiers.normalize(tag.getString("Tier"));
        offer.limit = clampLimit(tag.contains("Limit") ? tag.getInt("Limit") : DEFAULT_LIMIT);
        return offer;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Item", item.save(new CompoundTag()));
        tag.putLong("Price", price);
        tag.putString("Tier", tier);
        tag.putInt("Limit", limit);
        return tag;
    }

    public ItemStack item() {
        return item;
    }

    /** Display stack: always one item, so the catalog never shows a fake stack size. */
    public ItemStack display() {
        ItemStack copy = item.copy();
        copy.setCount(1);
        return copy;
    }

    public boolean isEmpty() {
        return item.isEmpty() || price <= 0L;
    }

    public long price() {
        return price;
    }

    public void setPrice(long value) {
        price = clampPrice(value);
    }

    public String tier() {
        return tier == null ? "" : tier;
    }

    public void setTier(String value) {
        tier = TradeTiers.normalize(value);
    }

    /** Cycles the tier: none -> first configured tier -> ... -> last -> none. */
    public void cycleTier(int direction) {
        java.util.List<String> tiers = com.coint.economy.economy.EconomyConfig.tradeTiers();
        if (tiers.isEmpty()) {
            tier = "";
            return;
        }
        int current = TradeTiers.index(tier);
        int slots = tiers.size() + 1;
        int next = Math.floorMod(current + 1 + (direction < 0 ? -1 : 1), slots);
        tier = next == 0 ? "" : tiers.get(next - 1);
    }

    public int limit() {
        return limit;
    }

    public void setLimit(int value) {
        limit = clampLimit(value);
    }

    public String tierLabel() {
        return tier.isBlank() ? "БЕЗ ТИРА" : tier.toUpperCase(Locale.ROOT);
    }

    public boolean sameItem(ItemStack stack) {
        return !item.isEmpty() && !stack.isEmpty() && ItemStack.isSameItemSameTags(item, stack);
    }

    private static ItemStack normalizeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        copy.setCount(1);
        return copy;
    }

    private static long clampPrice(long value) {
        return Math.max(0L, Math.min(value, com.coint.economy.economy.GluonStore.MAX_BALANCE));
    }

    private static int clampLimit(int value) {
        if (value <= 0) {
            return 0;
        }
        return Math.min(value, 65_536);
    }
}
