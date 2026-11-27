package com.coint.economy.trade;

import com.coint.economy.economy.GluonStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * One "buy order" (скупка) of a trading console: the owner wants to buy {@code remaining} items at
 * {@code price} gluons per item.
 *
 * <p>Like {@link TradeOffer}, this is pure metadata: the item is a reference, the block stores no
 * goods. {@code remaining} is the hard cap of the order — every sale decrements it, so a buyer can
 * never be filled beyond what they asked for. {@code tier} is the minimum seller era (auto-set from
 * the item era, may be raised by the owner).</p>
 */
public final class BuyOrder {
    public static final int MAX_QUANTITY = 65_536;

    private ItemStack item = ItemStack.EMPTY;
    private long price;
    private String tier = "";
    private int remaining;
    private long created;

    public BuyOrder(ItemStack item, long price, String tier, int remaining) {
        this.item = normalizeItem(item);
        this.price = clampPrice(price);
        this.tier = TradeTiers.normalize(tier);
        this.remaining = clampQuantity(remaining);
        this.created = System.currentTimeMillis();
    }

    private BuyOrder() {
    }

    public static BuyOrder load(CompoundTag tag) {
        BuyOrder order = new BuyOrder();
        order.item = normalizeItem(ItemStack.of(tag.getCompound("Item")));
        order.price = clampPrice(tag.getLong("Price"));
        order.tier = TradeTiers.normalize(tag.getString("Tier"));
        order.remaining = clampQuantity(tag.contains("Remaining") ? tag.getInt("Remaining") : 0);
        order.created = tag.getLong("Created");
        return order;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Item", item.save(new CompoundTag()));
        tag.putLong("Price", price);
        tag.putString("Tier", tier);
        tag.putInt("Remaining", remaining);
        tag.putLong("Created", created);
        return tag;
    }

    public ItemStack item() {
        return item;
    }

    /** Display stack: always one item, so the list never shows a fake stack size. */
    public ItemStack display() {
        ItemStack copy = item.copy();
        copy.setCount(1);
        return copy;
    }

    public boolean isEmpty() {
        return item.isEmpty() || price <= 0L || remaining <= 0;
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

    public int remaining() {
        return remaining;
    }

    public void setRemaining(int value) {
        remaining = clampQuantity(value);
    }

    public long created() {
        return created;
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
        return Math.max(0L, Math.min(value, GluonStore.MAX_BALANCE));
    }

    private static int clampQuantity(int value) {
        return Math.max(0, Math.min(value, MAX_QUANTITY));
    }
}
