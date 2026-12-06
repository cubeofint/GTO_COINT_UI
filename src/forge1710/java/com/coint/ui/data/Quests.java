package com.coint.ui.data;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import com.coint.ui.forge.PlayerData;

/**
 * Daily / weekly quests: definitions, personal selection, progress and rewards.
 *
 * <p>
 * Everything lives in the player's persistent NBT under {@code coint_quests}. Daily and weekly
 * counters are kept separately, so a weekly reset never wipes daily progress.
 * </p>
 */
public final class Quests {

    /** What a quest counts; the name doubles as the NBT key. */
    public enum Metric {
        BLOCKS,
        ORES,
        GT_ORES,
        RUN,
        KILLS,
        HOSTILE,
        BOSS,
        CRAFT,
        SMELT,
        INGOTS,
        FOOD,
        DEPTH,
        BIOMES,
        CHESTS,
        FISH,
        MACHINES,
        PLATES,
        DAILY_DONE,
        PLACED,
        HARVEST,
        PLANT,
        WOOD,
        DIAMOND,
        TOOLS,
        ARMOR,
        POTIONS,
        EATEN,
        DRUNK,
        TAME,
        ANIMALS,
        ZOMBIE,
        SKELETON,
        CREEPER,
        REPAIR,
        TRADE,
        MOUNTED,
        NETHER_TIME,
        PLAY_TIME,
        DEATHS,
        DEATH_FALL,
        DEATH_DROWN,
        DEATH_LAVA,
        NO_DEATH_TIME,
        GRADUATED,
        CONTRACTS
    }

    public record Def(String id, Metric metric, int target) {}

    public record Entry(String id, String metric, int target, int progress, boolean done) {}

    public record Done(String metric, int xp, boolean weekly) {}

    public record Snapshot(String day, String week, int dailySeconds, int weeklySeconds, List<Entry> daily,
        List<Entry> weekly) {}

    public static final int DAILY_COUNT = 5;
    public static final int WEEKLY_COUNT = 5;
    public static final int DAILY_XP = 250;
    public static final int WEEKLY_XP = 2500;

    /** Depth quests only count below this Y level. */
    public static final int DEEP_Y = 16;

    private static final String KEY = "coint_quests";
    private static final ZoneId MSK = ZoneId.of("Europe/Moscow");

    public static final List<Def> DAILY = List.of(
        new Def("d_blocks", Metric.BLOCKS, 350),
        new Def("d_ores", Metric.ORES, 64),
        new Def("d_run", Metric.RUN, 1500),
        new Def("d_kills", Metric.KILLS, 40),
        new Def("d_hostile", Metric.HOSTILE, 15),
        new Def("d_craft", Metric.CRAFT, 48),
        new Def("d_smelt", Metric.SMELT, 128),
        new Def("d_food", Metric.FOOD, 32),
        new Def("d_depth", Metric.DEPTH, 600), // seconds below Y = -30
        new Def("d_biomes", Metric.BIOMES, 3),
        new Def("d_chests", Metric.CHESTS, 6),
        new Def("d_fish", Metric.FISH, 8),
        new Def("d_gt_ores", Metric.GT_ORES, 32),
        new Def("d_ingots", Metric.INGOTS, 64),
        new Def("d_placed", Metric.PLACED, 128),
        new Def("d_harvest", Metric.HARVEST, 64),
        new Def("d_plant", Metric.PLANT, 16),
        new Def("d_wood", Metric.WOOD, 128),
        new Def("d_diamond", Metric.DIAMOND, 8),
        new Def("d_tools", Metric.TOOLS, 4),
        new Def("d_armor", Metric.ARMOR, 2),
        new Def("d_potions", Metric.POTIONS, 3),
        new Def("d_eaten", Metric.EATEN, 16),
        new Def("d_tame", Metric.TAME, 2),
        new Def("d_animals", Metric.ANIMALS, 20),
        new Def("d_zombie", Metric.ZOMBIE, 15),
        new Def("d_nether", Metric.NETHER_TIME, 300),
        new Def("d_trade", Metric.TRADE, 3),
        new Def("d_mounted", Metric.MOUNTED, 1000));

    public static final List<Def> WEEKLY = List.of(
        new Def("w_blocks", Metric.BLOCKS, 12000),
        new Def("w_ores", Metric.ORES, 1500),
        new Def("w_run", Metric.RUN, 20000),
        new Def("w_kills", Metric.KILLS, 400),
        new Def("w_boss", Metric.BOSS, 10),
        new Def("w_craft", Metric.CRAFT, 800),
        new Def("w_machines", Metric.MACHINES, 3),
        new Def("w_daily", Metric.DAILY_DONE, 15),
        new Def("w_depth", Metric.DEPTH, 10800), // 3 hours below Y = -30
        new Def("w_plates", Metric.PLATES, 512),
        new Def("w_animals", Metric.ANIMALS, 1500),
        new Def("w_wood", Metric.WOOD, 5000),
        new Def("w_tools", Metric.TOOLS, 50),
        new Def("w_trade", Metric.TRADE, 500),
        new Def("w_nether", Metric.NETHER_TIME, 18000), // 5 hours in the Nether
        new Def("w_mounted", Metric.MOUNTED, 100000));

    /* ------------------------------------------------------------------ time */

    public static String dayKey() {
        return LocalDate.now(MSK)
            .toString();
    }

    public static String weekKey() {
        LocalDate d = LocalDate.now(MSK);
        return d.get(IsoFields.WEEK_BASED_YEAR) + "-W"
            + String.format("%02d", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }

    public static int secondsToDailyReset() {
        ZonedDateTime now = ZonedDateTime.now(MSK);
        ZonedDateTime next = now.toLocalDate()
            .plusDays(1)
            .atStartOfDay(MSK);
        return (int) Math.max(
            0L,
            Duration.between(now, next)
                .getSeconds());
    }

    public static int secondsToWeeklyReset() {
        ZonedDateTime now = ZonedDateTime.now(MSK);
        LocalDate today = now.toLocalDate();
        int days = (8 - today.getDayOfWeek()
            .getValue()) % 7;
        if (days == 0) days = 7;
        ZonedDateTime next = today.plusDays(days)
            .atStartOfDay(MSK);
        return (int) Math.max(
            0L,
            Duration.between(now, next)
                .getSeconds());
    }

    /* --------------------------------------------------------------- storage */

    private static NBTTagCompound root(EntityPlayer player) {
        NBTTagCompound all = PlayerData.persisted(player);
        if (!all.hasKey(KEY, 10)) all.setTag(KEY, new NBTTagCompound());
        return all.getCompoundTag(KEY);
    }

    private static void save(EntityPlayer player, NBTTagCompound tag) {
        PlayerData.persisted(player)
            .setTag(KEY, tag);
    }

    private static NBTTagList ids(List<Def> defs) {
        NBTTagList list = new NBTTagList();
        for (Def d : defs) list.appendTag(new NBTTagString(d.id()));
        return list;
    }

    private static List<Def> pick(List<Def> pool, UUID uuid, String period, int count) {
        List<Def> copy = new ArrayList<>(pool);
        Collections.shuffle(copy, new Random(Objects.hash(uuid, period)));
        return copy.subList(0, Math.min(count, copy.size()));
    }

    private static List<String> idList(NBTTagCompound tag, String key) {
        List<String> out = new ArrayList<>();
        NBTTagList list = tag.getTagList(key, 8);
        for (int i = 0; i < list.tagCount(); i++) out.add(list.getStringTagAt(i));
        return out;
    }

    private static Def defById(List<Def> pool, String id) {
        for (Def d : pool) if (d.id()
            .equals(id)) return d;
        return null;
    }

    /** Rolls a new personal set when the day / week changed. */
    public static void ensurePeriod(EntityPlayerMP player) {
        NBTTagCompound t = root(player);
        String day = dayKey();
        String week = weekKey();
        String oldDay = t.getString("day");
        String oldWeek = t.getString("week");
        boolean dailyReset = !day.equals(oldDay) && !oldDay.isEmpty();
        boolean weeklyReset = !week.equals(oldWeek) && !oldWeek.isEmpty();
        boolean changed = false;

        if (!day.equals(t.getString("day"))) {
            t.setString("day", day);
            t.setTag("dset", ids(pick(DAILY, player.getUniqueID(), day + "#" + t.getInteger("dsalt"), DAILY_COUNT)));
            t.setTag("dm", new NBTTagCompound());
            t.setTag("dbio", new NBTTagList());
            t.setTag("daw", new NBTTagList());
            changed = true;
        }
        if (!week.equals(t.getString("week"))) {
            t.setString("week", week);
            t.setTag("wset", ids(pick(WEEKLY, player.getUniqueID(), week + "#" + t.getInteger("wsalt"), WEEKLY_COUNT)));
            t.setTag("wm", new NBTTagCompound());
            t.setTag("waw", new NBTTagList());
            changed = true;
        }
        if (changed) {
            save(player, t);
            markDirty(player);
        }
        if (dailyReset && weeklyReset) {
            com.coint.ui.api.Notifications.to(player, "Ежедневные и недельные задания обновились");
        } else if (dailyReset) {
            com.coint.ui.api.Notifications.to(player, "Ежедневные задания обновились");
        } else if (weeklyReset) {
            com.coint.ui.api.Notifications.to(player, "Недельные задания обновились");
        }
    }

    /** Admin: new daily set and zeroed progress; weekly stays untouched. */
    public static void resetDaily(EntityPlayerMP player) {
        NBTTagCompound t = root(player);
        t.setInteger("dsalt", t.getInteger("dsalt") + 1);
        t.setString("day", "");
        t.setTag("dm", new NBTTagCompound());
        t.setTag("dbio", new NBTTagList());
        t.setTag("daw", new NBTTagList());
        t.setTag("queue", dropQueue(t, "d:"));
        save(player, t);
        ensurePeriod(player);
        markDirty(player);
    }

    /** Admin: new weekly set and zeroed progress; daily stays untouched. */
    public static void resetWeekly(EntityPlayerMP player) {
        NBTTagCompound t = root(player);
        t.setInteger("wsalt", t.getInteger("wsalt") + 1);
        t.setString("week", "");
        t.setTag("wm", new NBTTagCompound());
        t.setTag("waw", new NBTTagList());
        t.setTag("queue", dropQueue(t, "w:"));
        save(player, t);
        ensurePeriod(player);
        markDirty(player);
    }

    private static NBTTagList dropQueue(NBTTagCompound t, String prefix) {
        NBTTagList out = new NBTTagList();
        NBTTagList queue = t.getTagList("queue", 8);
        for (int i = 0; i < queue.tagCount(); i++) {
            String s = queue.getStringTagAt(i);
            if (!s.startsWith(prefix)) out.appendTag(new NBTTagString(s));
        }
        return out;
    }

    /* -------------------------------------------------------------- progress */

    private static final Set<UUID> DIRTY = Collections.synchronizedSet(new HashSet<>());

    public static void markDirty(EntityPlayerMP player) {
        DIRTY.add(player.getUniqueID());
    }

    public static Set<UUID> takeDirty() {
        synchronized (DIRTY) {
            Set<UUID> copy = new HashSet<>(DIRTY);
            DIRTY.clear();
            return copy;
        }
    }

    /** Adds progress for one metric to every active quest that counts it. */
    public static void add(EntityPlayerMP player, Metric metric, int amount) {
        if (amount <= 0) return;
        ensurePeriod(player);
        NBTTagCompound t = root(player);

        int before = doneCount(t, "dset", "daw");
        boolean changed = bump(t, metric, amount, DAILY, "dset", "dm", "daw");
        changed |= bump(t, metric, amount, WEEKLY, "wset", "wm", "waw");
        int after = doneCount(t, "dset", "daw");
        if (after > before) {
            changed |= bump(t, Metric.DAILY_DONE, after - before, WEEKLY, "wset", "wm", "waw");
        }
        if (changed) {
            save(player, t);
            markDirty(player);
        }
    }

    private static boolean bump(NBTTagCompound t, Metric metric, int amount, List<Def> pool, String setKey,
        String mapKey, String awardKey) {
        NBTTagCompound map = t.getCompoundTag(mapKey);
        List<String> awarded = idList(t, awardKey);
        boolean changed = false;

        for (String id : idList(t, setKey)) {
            Def def = defById(pool, id);
            if (def == null || def.metric() != metric || awarded.contains(id)) continue;
            int cur = map.getInteger(id);
            if (cur >= def.target()) continue;
            int next = Math.min(def.target(), cur + amount);
            map.setInteger(id, next);
            changed = true;
            if (next >= def.target()) {
                NBTTagList list = t.getTagList(awardKey, 8);
                list.appendTag(new NBTTagString(id));
                t.setTag(awardKey, list);
                NBTTagList queue = t.getTagList("queue", 8);
                queue.appendTag(new NBTTagString((pool == DAILY ? "d:" : "w:") + id));
                t.setTag("queue", queue);
                awarded.add(id);
            }
        }
        t.setTag(mapKey, map);
        return changed;
    }

    private static int doneCount(NBTTagCompound t, String setKey, String awardKey) {
        List<String> awarded = idList(t, awardKey);
        int n = 0;
        for (String id : idList(t, setKey)) if (awarded.contains(id)) n++;
        return n;
    }

    /** Human-readable Russian name for a quest metric, used by Discord logs. */
    public static String metricName(String metric) {
        if (metric == null) return "?";
        return switch (metric.toUpperCase(Locale.ROOT)) {
            case "BLOCKS" -> "Добыть блоков";
            case "ORES" -> "Добыть руды";
            case "GT_ORES" -> "Добыть руды GT";
            case "RUN" -> "Пробежать блоков";
            case "KILLS" -> "Убить мобов";
            case "HOSTILE" -> "Убить враждебных";
            case "BOSS" -> "Убить элитных";
            case "CRAFT" -> "Скрафтить предметов";
            case "SMELT" -> "Переплавить предметов";
            case "INGOTS" -> "Выплавить слитков";
            case "FOOD" -> "Собрать еды";
            case "DEPTH" -> "Под землёй";
            case "BIOMES" -> "Посетить биомов";
            case "CHESTS" -> "Открыть сундуков";
            case "FISH" -> "Поймать рыбы";
            case "MACHINES" -> "Машины GT";
            case "PLATES" -> "Пластины и провода";
            case "DAILY_DONE" -> "Закрыть дейликов";
            case "PLACED" -> "Поставить блоков";
            case "HARVEST" -> "Собрать урожай";
            case "PLANT" -> "Посадить семян";
            case "WOOD" -> "Добыть дерева";
            case "DIAMOND" -> "Добыть алмазов";
            case "TOOLS" -> "Скрафтить инструментов";
            case "ARMOR" -> "Скрафтить брони";
            case "POTIONS" -> "Сварить зелий";
            case "EATEN" -> "Съесть еды";
            case "DRUNK" -> "Выпить зелий";
            case "TAME" -> "Приручить животных";
            case "ANIMALS" -> "Убить животных";
            case "ZOMBIE" -> "Убить зомби";
            case "SKELETON" -> "Убить скелетов";
            case "CREEPER" -> "Убить криперов";
            case "REPAIR" -> "Починить предметов";
            case "TRADE" -> "Сделок с жителями";
            case "MOUNTED" -> "Проехать верхом";
            case "NETHER_TIME" -> "В Нижнем мире";
            case "PLAY_TIME" -> "Время в игре";
            case "DEATHS" -> "Смертей";
            case "DEATH_FALL" -> "Смертей от падения";
            case "DEATH_DROWN" -> "Смертей в воде";
            case "DEATH_LAVA" -> "Смертей в лаве";
            case "NO_DEATH_TIME" -> "Без смертей";
            case "GRADUATED" -> "Окончить обучение";
            case "CONTRACTS" -> "Контрактов";
            default -> metric;
        };
    }

    /** Pays XP for every quest that finished since the last call and reports each one. */
    public static List<Done> payout(EntityPlayerMP player) {
        NBTTagCompound t = root(player);
        NBTTagList queue = t.getTagList("queue", 8);
        if (queue.tagCount() == 0) return List.of();

        List<Done> done = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < queue.tagCount(); i++) {
            String tag = queue.getStringTagAt(i);
            boolean weekly = tag.startsWith("w:");
            Def def = defById(weekly ? WEEKLY : DAILY, tag.substring(2));
            if (def == null) continue;
            int xp = weekly ? WEEKLY_XP : DAILY_XP;
            total += xp;
            done.add(
                new Done(
                    def.metric()
                        .name(),
                    xp,
                    weekly));
        }
        t.setTag("queue", new NBTTagList());
        save(player, t);
        if (total > 0) {
            BpData.addXp(player, total);
            markDirty(player);
            StringBuilder text = new StringBuilder();
            text.append("Игрок: **")
                .append(
                    player.getGameProfile()
                        .getName())
                .append("**\n");
            text.append("Опыт: **+")
                .append(total)
                .append(" XP**\n");
            for (Done entry : done) {
                text.append("• ")
                    .append(entry.weekly() ? "недельный" : "дневной")
                    .append(" «")
                    .append(metricName(entry.metric()))
                    .append("» +")
                    .append(entry.xp())
                    .append(" XP\n");
            }
            com.coint.ui.discord.DiscordLog.quests("Квест выполнен", text.toString());
        }
        return done;
    }

    /** Registers a visited biome; each new one advances the biome quest by one. */
    public static void biome(EntityPlayerMP player, String biomeId) {
        ensurePeriod(player);
        NBTTagCompound t = root(player);
        NBTTagList list = t.getTagList("dbio", 8);
        for (int i = 0; i < list.tagCount(); i++) {
            if (list.getStringTagAt(i)
                .equals(biomeId)) return;
        }
        list.appendTag(new NBTTagString(biomeId));
        t.setTag("dbio", list);
        save(player, t);
        add(player, Metric.BIOMES, 1);
    }

    /* -------------------------------------------------------------- snapshot */

    private static List<Entry> entries(NBTTagCompound t, List<Def> pool, String setKey, String mapKey,
        String awardKey) {
        NBTTagCompound map = t.getCompoundTag(mapKey);
        List<String> awarded = idList(t, awardKey);
        List<Entry> out = new ArrayList<>();
        for (String id : idList(t, setKey)) {
            Def def = defById(pool, id);
            if (def == null) continue;
            out.add(
                new Entry(
                    id,
                    def.metric()
                        .name(),
                    def.target(),
                    Math.min(def.target(), map.getInteger(id)),
                    awarded.contains(id)));
        }
        return out;
    }

    public static Snapshot snapshot(EntityPlayerMP player) {
        ensurePeriod(player);
        NBTTagCompound t = root(player);
        return new Snapshot(
            dayKey(),
            weekKey(),
            secondsToDailyReset(),
            secondsToWeeklyReset(),
            entries(t, DAILY, "dset", "dm", "daw"),
            entries(t, WEEKLY, "wset", "wm", "waw"));
    }
}
