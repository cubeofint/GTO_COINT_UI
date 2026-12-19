package com.coint.ui.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Permanent achievements.
 *
 * <p>There are two kinds: the classic three-tier lifetime counters ({@link Category#PATH}) and
 * one-off trials ({@link Category#TRIALS}) that unlock exactly once. Counters and the award list
 * live in {@code coint_ach}; the per-chunk death map is kept next to them for the "grave" trial.</p>
 */
public final class Achievements {
    public enum Category { PATH, TRIALS, SHAME }

    public record Def(String id, Category category, Quests.Metric metric,
                      int bronze, int silver, int gold, int platinum, int legend,
                      int oneShotXp, boolean oneShot, boolean hidden) {
        /** Classic five-tier achievement: bronze, silver, gold, platinum, legend. */
        public Def(String id, Quests.Metric metric, int bronze, int silver, int gold,
                   int platinum, int legend) {
            this(id, Category.PATH, metric, bronze, silver, gold, platinum, legend,
                    0, false, false);
        }

        /** One-off trial with a single threshold and one XP reward. */
        public Def(String id, Category category, Quests.Metric metric, int target, int xp) {
            this(id, category, metric, target, target, target, 0, 0, xp, true, false);
        }

        /** Hidden achievement: not listed until the player earns at least its first tier. */
        public Def(String id, Category category, Quests.Metric metric,
                   int bronze, int silver, int gold, int platinum, int legend,
                   boolean hidden) {
            this(id, category, metric, bronze, silver, gold, platinum, legend,
                    0, false, hidden);
        }

        /** Hidden one-off trial. */
        public Def(String id, Category category, Quests.Metric metric, int target, int xp,
                   boolean hidden) {
            this(id, category, metric, target, target, target, 0, 0, xp, true, hidden);
        }
    }

    public record Entry(String id, int value, int tier) {}

    // Lifetime tiers stay a bonus on top of the season grind: 16 300 XP for all five tiers of one def.
    public static final int[] XP = {200, 600, 1500, 4000, 10000};
    // bronze, silver, gold, platinum, legend

    private static final String KEY = "coint_ach";

    public static final List<Def> ALL = List.of(
            // ---- path: lifetime counters, five tiers ----
            new Def("a_blocks", Quests.Metric.BLOCKS, 50000, 500000, 5000000, 50000000, 500000000),
            new Def("a_ores", Quests.Metric.ORES, 10000, 100000, 1000000, 10000000, 100000000),
            new Def("a_depth", Quests.Metric.DEPTH, 36000, 360000, 1800000, 9000000, 36000000),
            new Def("a_run", Quests.Metric.RUN, 100000, 1000000, 10000000, 100000000, 1000000000),
            new Def("a_kills", Quests.Metric.KILLS, 500, 5000, 50000, 500000, 2500000),
            new Def("a_hostile", Quests.Metric.HOSTILE, 250, 2500, 25000, 250000, 2500000),
            new Def("a_boss", Quests.Metric.BOSS, 5, 25, 250, 2500, 25000),
            new Def("a_craft", Quests.Metric.CRAFT, 1000, 10000, 100000, 1000000, 10000000),
            new Def("a_ingots", Quests.Metric.INGOTS, 1000, 10000, 100000, 1000000, 10000000),
            new Def("a_fish", Quests.Metric.FISH, 100, 1000, 10000, 100000, 500000),
            new Def("a_chests", Quests.Metric.CHESTS, 100, 1000, 10000, 100000, 500000),
            new Def("a_food", Quests.Metric.FOOD, 500, 5000, 50000, 500000, 2500000),

            new Def("a_potions", Quests.Metric.POTIONS, 500, 5000, 50000, 500000, 2500000),
            new Def("a_tame", Quests.Metric.TAME, 50, 500, 5000, 50000, 250000),
            new Def("a_trade", Quests.Metric.TRADE, 1000, 10000, 100000, 1000000, 5000000),
            new Def("a_repair", Quests.Metric.REPAIR, 500, 5000, 50000, 500000, 2500000),
            new Def("a_mounted", Quests.Metric.MOUNTED, 100000, 1000000, 10000000, 100000000, 1000000000),
            new Def("a_nether", Quests.Metric.NETHER_TIME, 36000, 360000, 3600000, 36000000, 360000000),
            new Def("a_diamond", Quests.Metric.DIAMOND, 500, 5000, 50000, 500000, 5000000),
            new Def("a_gt_ores", Quests.Metric.GT_ORES, 25000, 250000, 2500000, 25000000, 250000000),
            new Def("a_machines", Quests.Metric.MACHINES, 25, 250, 2500, 25000, 100000),
            new Def("a_plates", Quests.Metric.PLATES, 5000, 50000, 500000, 5000000, 25000000),
            new Def("a_wood", Quests.Metric.WOOD, 50000, 500000, 5000000, 50000000, 500000000),
            new Def("a_placed", Quests.Metric.PLACED, 25000, 250000, 2500000, 25000000, 100000000),
            new Def("a_contracts", Quests.Metric.CONTRACTS, 25, 50, 100, 250, 500),

            // ---- trials: one-off lifetime goals ----
            new Def("t_methuselah", Category.TRIALS, Quests.Metric.PLAY_TIME, 18_000_000, 2500),
            new Def("t_deaths", Category.TRIALS, Quests.Metric.DEATHS, 10_000, 1500),
            new Def("t_iron_ass", Category.TRIALS, Quests.Metric.NO_DEATH_TIME, 360_000, 4000),
            new Def("t_icarus", Category.TRIALS, Quests.Metric.DEATH_FALL, 1_000, 1500),
            new Def("t_drowned", Category.TRIALS, Quests.Metric.DEATH_DROWN, 100, 1500),
            new Def("t_lava", Category.TRIALS, Quests.Metric.DEATH_LAVA, 100, 1500),
            new Def("t_graduate", Category.TRIALS, Quests.Metric.GRADUATED, 1, 8000)
    );

    private Achievements() {}

    private static CompoundTag root(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(KEY, Tag.TAG_COMPOUND)) all.put(KEY, new CompoundTag());
        return all.getCompound(KEY);
    }

    private static void save(Player player, CompoundTag tag) {
        player.getPersistentData().put(KEY, tag);
    }

    /** Adds lifetime progress and pays out every newly reached tier. */
    public static void add(ServerPlayer player, Quests.Metric metric, int amount) {
        if (amount <= 0) return;
        CompoundTag t = root(player);
        CompoundTag values = t.getCompound("v");
        values.putInt(metric.name(), values.getInt(metric.name()) + amount);
        t.put("v", values);
        check(player, t, values, metric);
    }

    /** Sets a counter (used to reset the death streak). */
    public static void set(ServerPlayer player, Quests.Metric metric, int value) {
        CompoundTag t = root(player);
        CompoundTag values = t.getCompound("v");
        values.putInt(metric.name(), value);
        t.put("v", values);
        check(player, t, values, metric);
    }

    /** Raises a counter only (per-chunk death record). */
    public static void setMax(ServerPlayer player, Quests.Metric metric, int value) {
        CompoundTag t = root(player);
        if (value <= t.getCompound("v").getInt(metric.name())) return;
        set(player, metric, value);
    }

    private static void check(ServerPlayer player, CompoundTag t, CompoundTag values,
                              Quests.Metric metric) {
        int current = values.getInt(metric.name());
        ListTag done = t.getList("d", Tag.TAG_STRING);
        boolean changed = false;

        for (Def def : ALL) {
            if (def.metric() != metric) continue;
            int reached = tierFor(def, current);
            for (int tier = 1; tier <= reached; tier++) {
                String flag = def.id() + ":" + tier;
                if (contains(done, flag)) continue;
                done.add(StringTag.valueOf(flag));
                int xp = def.oneShot() ? def.oneShotXp() : XP[tier - 1];
                if (xp > 0) BpData.addXp(player, xp, BpData.Source.ACHIEVEMENT);
                com.coint.ui.network.BpNetwork.achievement(player, def.id(), tier);
                changed = true;
            }
        }
        t.put("d", done);
        save(player, t);
        if (changed) com.coint.ui.network.BpNetwork.sync(player);
    }

    /** Called once a second: playtime and the "no death" streak. */
    public static void tick(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) return;
        add(player, Quests.Metric.PLAY_TIME, 1);
        add(player, Quests.Metric.NO_DEATH_TIME, 1);
    }

    /** Death bookkeeping: streak reset, cause counters and the favourite-chunk record. */
    public static void death(ServerPlayer player, DamageSource source) {
        set(player, Quests.Metric.NO_DEATH_TIME, 0);
        add(player, Quests.Metric.DEATHS, 1);

        String cause = source == null ? "" : source.getMsgId();
        if (cause.contains("fall")) add(player, Quests.Metric.DEATH_FALL, 1);
        if (cause.contains("drown")) add(player, Quests.Metric.DEATH_DROWN, 1);
        if (cause.contains("lava")) add(player, Quests.Metric.DEATH_LAVA, 1);
    }

    /** Final GTO craft: the creative laser hatch. */
    public static void graduated(ServerPlayer player) {
        set(player, Quests.Metric.GRADUATED, 1);
    }

    private static boolean contains(ListTag list, String value) {
        for (int i = 0; i < list.size(); i++) {
            if (list.getString(i).equals(value)) return true;
        }
        return false;
    }

    public static int tierFor(Def def, int value) {
        if (def.oneShot()) return value >= def.bronze() ? 1 : 0;
        if (value >= def.legend()) return 5;
        if (value >= def.platinum()) return 4;
        if (value >= def.gold()) return 3;
        if (value >= def.silver()) return 2;
        if (value >= def.bronze()) return 1;
        return 0;
    }

    /** Current lifetime counters + achieved tiers for the menu. */
    public static List<Entry> snapshot(ServerPlayer player) {
        CompoundTag t = root(player);
        CompoundTag values = t.getCompound("v");
        ListTag done = t.getList("d", Tag.TAG_STRING);
        List<Entry> out = new ArrayList<>(ALL.size());
        for (Def def : ALL) {
            int value = values.getInt(def.metric().name());
            int tier = 0;
            int maxTier = def.oneShot() ? 1 : 5;
            for (int i = maxTier; i >= 1; i--) {
                if (contains(done, def.id() + ":" + i)) {
                    tier = i;
                    break;
                }
            }
            out.add(new Entry(def.id(), value, tier));
        }
        return out;
    }

    /** Admin: wipes every counter and every awarded tier (no XP refund). */
    public static void reset(ServerPlayer player) {
        CompoundTag t = root(player);
        t.put("v", new CompoundTag());
        t.put("d", new ListTag());
        t.remove("chunks");
        save(player, t);
    }

    public static Def byId(String id) {
        for (Def def : ALL) if (def.id().equals(id)) return def;
        return null;
    }
}
