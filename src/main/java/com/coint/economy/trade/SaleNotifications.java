package com.coint.economy.trade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sales that happened while the seller was offline.
 *
 * <p>When a lot is bought the seller gets a toast immediately if online; otherwise the sale is
 * queued here and delivered on the next login, so a busy shop never silently prints money.</p>
 */
public final class SaleNotifications extends SavedData {
    private static final String NAME = "coint_economy_sales";
    private static final int MAX_PER_SELLER = 32;

    public record Sale(ItemStack item, int amount, long total, String buyer, long time) {
    }

    private final Map<UUID, List<Sale>> pending = new HashMap<>();

    public static SaleNotifications get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                SaleNotifications::load, SaleNotifications::new, NAME);
    }

    private static SaleNotifications load(CompoundTag tag) {
        SaleNotifications data = new SaleNotifications();
        ListTag list = tag.getList("Pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            if (!row.hasUUID("Seller")) {
                continue;
            }
            UUID seller = row.getUUID("Seller");
            ListTag sales = row.getList("Sales", Tag.TAG_COMPOUND);
            List<Sale> queue = new ArrayList<>();
            for (int j = 0; j < sales.size(); j++) {
                CompoundTag sale = sales.getCompound(j);
                queue.add(new Sale(ItemStack.of(sale.getCompound("Item")),
                        sale.getInt("Amount"), sale.getLong("Total"),
                        sale.getString("Buyer"), sale.getLong("Time")));
            }
            if (!queue.isEmpty()) {
                data.pending.put(seller, queue);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        pending.forEach((seller, queue) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("Seller", seller);
            ListTag sales = new ListTag();
            for (Sale sale : queue) {
                CompoundTag entry = new CompoundTag();
                entry.put("Item", sale.item().save(new CompoundTag()));
                entry.putInt("Amount", sale.amount());
                entry.putLong("Total", sale.total());
                entry.putString("Buyer", sale.buyer());
                entry.putLong("Time", sale.time());
                sales.add(entry);
            }
            row.put("Sales", sales);
            list.add(row);
        });
        tag.put("Pending", list);
        return tag;
    }

    public void push(UUID seller, ItemStack item, int amount, long total, String buyer) {
        if (seller == null || item == null || item.isEmpty()) {
            return;
        }
        List<Sale> queue = pending.computeIfAbsent(seller, id -> new ArrayList<>());
        queue.add(new Sale(item.copyWithCount(1), amount, total, buyer == null ? "" : buyer,
                System.currentTimeMillis()));
        while (queue.size() > MAX_PER_SELLER) {
            queue.remove(0);
        }
        setDirty();
    }

    /** Returns and clears everything queued for this seller. */
    public List<Sale> drain(UUID seller) {
        List<Sale> queue = pending.remove(seller);
        if (queue == null) {
            return List.of();
        }
        setDirty();
        return queue;
    }
}
