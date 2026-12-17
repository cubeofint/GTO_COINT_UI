package com.coint.ui.cases;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One virtual case. Pools are data-only: the case itself is never an item and cannot be traded
 * or duplicated. Counts live in the player's NBT until the website API is connected.
 */
public final class CaseDefinition {
    /** Default target share of the mystical category, percent. */
    public static final double DEFAULT_MYSTICAL_PCT = 1.5D;
    /** Default target share of the legendary category, percent. */
    public static final double DEFAULT_LEGENDARY_PCT = 8.0D;

    public String id = "";
    public String name = "";
    public String grade = "common";
    public String icon = "";
    /** Optional PNG in assets/coint_ui/textures/gui/cases/<image>.png for the card art. */
    public String image = "";
    /** Card is hidden from the menu but still usable by commands. */
    public boolean hidden = false;
    /** Custom display order; negative means "use the canonical roster order". */
    public int order = -1;
    public int rolls = 1;
    /** Hard pity every 10th opening; editable per case in the graphical editor. */
    public boolean guarantee = true;
    /** Manual target share of the mystical category (percent); editable in the case editor. */
    public double mysticalPct = DEFAULT_MYSTICAL_PCT;
    /** Manual target share of the legendary category (percent); editable in the case editor. */
    public double legendaryPct = DEFAULT_LEGENDARY_PCT;
    public List<Reward> pool = new ArrayList<>();

    public static final class Reward {
        public String item = "";
        /** Optional SNBT of the full stack (shulker contents, custom name, enchants...). */
        public String nbt = "";
        public int min = 1;
        public int max = 1;
        public int weight = 1;
        /** Optional explicit tier (common / rare / legendary); empty means derive from chance. */
        public String rarity = "";
        /** Reward kind: item (default), cosmetic or privilege. */
        public String kind = "";
        /** LuckPerms group / privilege key for kind=privilege (e.g. quantum). */
        public String privilege = "";
        /** Privilege duration in days; 0 = permanent. Used for kind=privilege. */
        public int days = 30;

        public Reward copy() {
            Reward out = new Reward();
            out.item = item;
            out.nbt = nbt;
            out.min = min;
            out.max = max;
            out.weight = weight;
            out.rarity = rarity;
            out.kind = kind;
            out.privilege = privilege;
            out.days = days;
            return out;
        }
    }

    public int totalWeight() {
        int total = 0;
        for (Reward reward : pool) {
            if (reward != null && reward.weight > 0) total += reward.weight;
        }
        return total;
    }

    public Reward pick(Random random) {
        int total = totalWeight();
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (Reward reward : pool) {
            if (reward == null || reward.weight <= 0) continue;
            roll -= reward.weight;
            if (roll < 0) return reward;
        }
        return pool.isEmpty() ? null : pool.get(pool.size() - 1);
    }

    public int amountFor(Reward reward, Random random) {
        int min = Math.max(1, Math.min(reward.min, reward.max));
        int max = Math.max(min, reward.max);
        return min == max ? min : min + random.nextInt(max - min + 1);
    }

    public boolean usable() {
        return id != null && !id.isBlank() && name != null && !name.isBlank()
                && pool != null;
    }
}
