package com.coint.ui.playerinfo;

import java.util.Collection;
import java.util.Locale;

/** Paid tiers of the project; the card paints the nickname subtitle in the tier accent colour. */
public enum Privilege {
    SINGULARITY("Singularity", 0xFF22D3EE, 60),
    FUSION("Fusion", 0xFFF43F5E, 50),
    QUANTUM("Quantum", 0xFFA855F7, 40),
    PLUTONIUM("Plutonium", 0xFF4A9EFF, 30),
    URANIUM("Uranium", 0xFFE8B84B, 20),
    THORIUM("Thorium", 0xFF35D07F, 10),
    PREMIUM("Premium", 0xFFE8C36A, 5),
    PLAYER("Игрок", 0xFF7C8AA1, 0);

    public final String label;
    public final int color;
    public final int weight;

    Privilege(String label, int color, int weight) {
        this.label = label;
        this.color = color;
        this.weight = weight;
    }

    /** LuckPerms group name to tier; unknown groups fall back to the free tier. */
    public static Privilege of(String group) {
        if (group == null) return PLAYER;
        String key = group.toLowerCase(Locale.ROOT);
        if (key.startsWith("group.")) key = key.substring(6);
        for (Privilege value : values()) {
            if (value.name().toLowerCase(Locale.ROOT).equals(key)) return value;
        }
        return switch (key) {
            case "vip", "donor", "premium_plus" -> PREMIUM;
            case "player", "default", "member" -> PLAYER;
            default -> PLAYER;
        };
    }

    /** Highest tier among the given groups. */
    public static Privilege best(Collection<String> groups) {
        Privilege best = PLAYER;
        if (groups == null) return best;
        for (String group : groups) {
            Privilege value = of(group);
            if (value.weight > best.weight) best = value;
        }
        return best;
    }
}
