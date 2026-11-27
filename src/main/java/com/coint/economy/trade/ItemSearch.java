package com.coint.economy.trade;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * EMI-style item search used by the market and the ME picker.
 *
 * <pre>
 *   ae2            name / registry id contains
 *   &#64;ae2          mod id contains
 *   #ores          item tag contains (forge:ores, c:ores…)
 *   #looting       tooltip line contains
 *   *ячейка        registry id contains (same as the plain form, kept for EMI muscle memory)
 * </pre>
 *
 * <p>Several tokens are AND-ed. Entries are cached per registry id because tooltip and tag
 * lookups are too heavy to repeat on every keystroke of a large ME network.</p>
 */
public final class ItemSearch {
    private static final Map<String, Entry> CACHE = new HashMap<>();
    private static final int CACHE_LIMIT = 4096;

    private ItemSearch() {
    }

    private static final class Entry {
        final String name;
        final String id;
        final String mod;
        final String tags;
        String tooltip;

        Entry(String name, String id, String mod, String tags) {
            this.name = name;
            this.id = id;
            this.mod = mod;
            this.tags = tags;
        }
    }

    public static boolean matches(ItemStack stack, String rawQuery, Player player) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return true;
        }
        Entry entry = entry(stack);
        for (String token : query.split("\\s+")) {
            if (token.isEmpty()) {
                continue;
            }
            char kind = token.charAt(0);
            String rest = token.substring(1);
            if (rest.isEmpty() && kind != '@' && kind != '#' && kind != '*') {
                continue;
            }
            boolean ok;
            switch (kind) {
                case '@' -> ok = entry.mod.contains(rest);
                case '*' -> ok = entry.id.contains(rest);
                case '#' -> ok = entry.tags.contains(rest) || tooltip(entry, stack, player).contains(rest);
                default -> ok = entry.name.contains(token) || entry.id.contains(token);
            }
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static Entry entry(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String key = id == null ? stack.getItem().getDescriptionId() : id.toString();
        Entry cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (CACHE.size() > CACHE_LIMIT) {
            CACHE.clear();
        }
        StringBuilder tags = new StringBuilder();
        try {
            stack.getTags().forEach(tag -> tags.append(tag.location()).append(' '));
        } catch (Throwable ignored) {
        }
        Entry entry = new Entry(
                ItemNames.display(stack).toLowerCase(Locale.ROOT),
                key.toLowerCase(Locale.ROOT),
                id == null ? "" : id.getNamespace().toLowerCase(Locale.ROOT),
                tags.toString().toLowerCase(Locale.ROOT));
        CACHE.put(key, entry);
        return entry;
    }

    private static String tooltip(Entry entry, ItemStack stack, Player player) {
        if (entry.tooltip == null) {
            StringBuilder text = new StringBuilder();
            try {
                for (Component line : stack.getTooltipLines(player, TooltipFlag.Default.NORMAL)) {
                    text.append(TradeText.clean(line.getString(), 200)).append(' ');
                }
            } catch (Throwable ignored) {
            }
            entry.tooltip = text.toString().toLowerCase(Locale.ROOT);
        }
        return entry.tooltip;
    }
}
