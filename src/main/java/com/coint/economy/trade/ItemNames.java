package com.coint.economy.trade;

import net.minecraft.world.item.ItemStack;

import java.util.regex.Pattern;

/**
 * Display names without GregTech colour keys.
 *
 * <p>GTOCore bakes codes like {@code $6HV§r} into item names ({@code Генератор поля ($6HVSr)}).
 * Vanilla tooltips render them, but plain text (terminal rows, chat, search) shows the raw keys.
 * This strips both GTOCore {@code $x} keys and vanilla {@code §x} codes.</p>
 */
public final class ItemNames {
    private static final Pattern GT_KEY = Pattern.compile("\\$[0-9a-fk-orA-FK-OR]");
    private static final Pattern VANILLA_KEY = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    /** GTOCore closes a coloured span with {@code Sr}; only strip it before a closing bracket. */
    private static final Pattern GT_RESET = Pattern.compile("(?<=[A-Za-z0-9])Sr(?=\\))");

    private ItemNames() {
    }

    public static String display(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        String raw = stack.getHoverName().getString();
        String clean = GT_KEY.matcher(raw).replaceAll("");
        clean = VANILLA_KEY.matcher(clean).replaceAll("");
        clean = GT_RESET.matcher(clean).replaceAll("");
        clean = clean.replace("  ", " ").trim();
        clean = TradeText.clean(clean, 120);
        return clean.isEmpty() ? TradeText.clean(raw, 120) : clean;
    }

    /** Same, but as a component for chat/notifications. */
    public static net.minecraft.network.chat.Component component(ItemStack stack) {
        return net.minecraft.network.chat.Component.literal(display(stack));
    }
}
