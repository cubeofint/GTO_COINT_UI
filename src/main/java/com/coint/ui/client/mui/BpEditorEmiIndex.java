package com.coint.ui.client.mui;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * Cached item index for the battle-pass editor picker.
 *
 * <p>Uses EMI's index when available (so modded stacks and variants match what players see in
 * EMI), otherwise falls back to the Forge item registry. Query matching follows EMI's basic
 * syntax: space-separated AND tokens, {@code @mod}, {@code #tag}, {@code *id} and plain text.</p>
 */
final class BpEditorEmiIndex {
    record Entry(ItemStack stack, String id, String name, String mod) {}

    private static List<Entry> cache;
    private static boolean loading;

    private BpEditorEmiIndex() {}

    static synchronized List<Entry> entries() {
        if (cache != null) return cache;
        if (loading) return List.of();
        loading = true;
        try {
            LinkedHashMap<String, ItemStack> unique = new LinkedHashMap<>();
            try {
                List<dev.emi.emi.api.stack.EmiStack> stacks =
                        dev.emi.emi.api.EmiApi.getIndexStacks();
                if (stacks != null) {
                    for (dev.emi.emi.api.stack.EmiStack emi : stacks) {
                        if (emi == null || emi.isEmpty()) continue;
                        ItemStack stack = emi.getItemStack();
                        if (stack == null || stack.isEmpty() || stack.getItem() == Items.AIR) continue;
                        unique.putIfAbsent(key(stack), stack.copyWithCount(1));
                    }
                }
            } catch (Throwable ignored) {
                // EMI not present / not ready: registry fallback below
            }
            if (unique.isEmpty()) {
                for (Item item : ForgeRegistries.ITEMS.getValues()) {
                    ItemStack stack = new ItemStack(item);
                    if (stack.isEmpty() || stack.getItem() == Items.AIR) continue;
                    unique.putIfAbsent(key(stack), stack);
                }
            }
            List<Entry> list = new ArrayList<>(unique.size());
            for (ItemStack stack : unique.values()) {
                ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
                String idText = id == null ? "unknown" : id.toString();
                String name = clean(stack.getHoverName().getString()).toLowerCase(Locale.ROOT);
                String mod = id == null ? "" : id.getNamespace().toLowerCase(Locale.ROOT);
                list.add(new Entry(stack, idText.toLowerCase(Locale.ROOT), name, mod));
            }
            list.sort(Comparator.comparing(Entry::id));
            cache = list;
            return cache;
        } finally {
            loading = false;
        }
    }

    static List<Entry> search(String query, int limit) {
        List<Entry> all = entries();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return all.size() > limit ? all.subList(0, limit) : all;
        String[] tokens = q.split("\\s+");
        List<Entry> out = new ArrayList<>();
        for (Entry e : all) {
            boolean ok = true;
            for (String token : tokens) {
                if (token.isEmpty()) continue;
                if (token.startsWith("@")) {
                    if (!e.mod().contains(token.substring(1))) { ok = false; break; }
                } else if (token.startsWith("#")) {
                    String tagNeedle = token.substring(1);
                    if (!hasTag(e.stack(), tagNeedle)) { ok = false; break; }
                } else if (token.startsWith("*")) {
                    if (!e.id().contains(token.substring(1))) { ok = false; break; }
                } else if (!e.name().contains(token) && !e.id().contains(token)
                        && !e.mod().contains(token)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                out.add(e);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    private static boolean hasTag(ItemStack stack, String needle) {
        if (needle.isEmpty()) return true;
        try {
            return stack.getTags().anyMatch(tag ->
                    tag.location().toString().toLowerCase(Locale.ROOT).contains(needle));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String key(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String nbt = stack.getTag() == null ? "" : stack.getTag().toString();
        return (id == null ? "unknown" : id.toString()) + '|' + nbt;
    }

    static String clean(String text) {
        return text == null ? "" : text.replaceAll("(?i)\u00a7[0-9a-fk-orx]", "");
    }
}
