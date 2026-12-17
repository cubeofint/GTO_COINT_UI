package com.coint.ui.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reward pools read from in-game chests by /cointbp create_free | create_prem.
 * Stored globally in config/coint_ui_rewards.json as SNBT strings (keeps enchantments / NBT).
 * Slot index + 1 == battle-pass tier (1..144).
 *
 * <p>A slot is a {@link BpReward}: a real item stack or a virtual gluon payout
 * ({@code /cointbp set_gluons free|prem <tier> <amount>}).</p>
 */
public final class RewardPools {
    public static final int SIZE = 144;
    /** Fixed season length: levels 1..75 always exist, empty slots stay as placeholder cards. */
    public static final int SEASON_LEVELS = 75;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File FILE =
            FMLPaths.CONFIGDIR.get().resolve("coint_ui_rewards.json").toFile();
    /** Bundled default battle-pass rewards, used when no external config exists. */
    private static final String DEFAULT_RESOURCE = "/assets/coint_ui/bp_rewards.json";
    /** Hash of the bundled default last written to config/coint_ui_rewards.json. */
    private static final File DEFAULT_MARKER =
            FMLPaths.CONFIGDIR.get().resolve("coint_ui_rewards.bundled.sha256").toFile();

    private static final BpReward[] FREE = empty();
    private static final BpReward[] PREM = empty();
    private static boolean configured = false;

    public static final LocalDateTime DEFAULT_SEASON_START = LocalDateTime.of(2026, 12, 18, 0, 0);
    public static final LocalDateTime DEFAULT_SEASON_END = LocalDateTime.of(2027, 2, 28, 23, 59, 59);
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static LocalDateTime seasonStart = DEFAULT_SEASON_START;
    private static LocalDateTime seasonEnd = DEFAULT_SEASON_END;

    static {
        load();
    }

    public static LocalDateTime seasonStart() { return seasonStart; }
    public static LocalDateTime seasonEnd() { return seasonEnd; }
    public static String seasonStartIso() { return seasonStart.format(ISO); }
    public static String seasonEndIso() { return seasonEnd.format(ISO); }

    public static LocalDateTime parseSeason(String value, LocalDateTime fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return LocalDateTime.parse(value.trim(), ISO);
        } catch (DateTimeParseException ignored) {
            return fallback;
        }
    }

    private static LocalDateTime parseSeasonStrict(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value.trim(), ISO);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private RewardPools() {}

    private static BpReward[] empty() {
        BpReward[] a = new BpReward[SIZE];
        for (int i = 0; i < SIZE; i++) a[i] = BpReward.empty();
        return a;
    }

    public static boolean isConfigured() { return configured; }

    /**
     * Season length in levels (1..75). Empty reward slots are still real levels and are shown
     * as empty cards, so the pass is not truncated to the last filled slot.
     */
    public static int maxTier() {
        return SEASON_LEVELS;
    }

    public static BpReward free(int tier) {
        return (tier >= 1 && tier <= SIZE) ? FREE[tier - 1] : BpReward.empty();
    }

    public static BpReward premium(int tier) {
        return (tier >= 1 && tier <= SIZE) ? PREM[tier - 1] : BpReward.empty();
    }

    /**
     * Replaces the item slots from a chest. Money slots survive a chest rebuild unless the chest
     * has a real item in that slot; clearing money is explicit via {@code set_gluons ... 0}.
     */
    public static void setFree(ItemStack[] src) { copyInto(FREE, src); configured = true; save(); }

    public static void setPremium(ItemStack[] src) { copyInto(PREM, src); configured = true; save(); }

    private static void copyInto(BpReward[] dst, ItemStack[] src) {
        for (int i = 0; i < SIZE; i++) {
            ItemStack st = (src != null && i < src.length) ? src[i] : null;
            if (st != null && !st.isEmpty()) {
                dst[i] = BpReward.item(st);
            } else if (!dst[i].isGluons()) {
                dst[i] = BpReward.empty();
            }
        }
    }

    /** Writes one reward straight into a tier (cases and gluons included). */
    public static void setReward(boolean premium, int tier, BpReward reward) {
        if (tier < 1 || tier > SIZE) return;
        BpReward[] pool = premium ? PREM : FREE;
        pool[tier - 1] = reward == null ? BpReward.empty() : reward;
        configured = true;
    }

    /**
     * Sets (or clears, with {@code units <= 0}) a virtual money slot.
     *
     * @param units milli-gluons
     */
    public static void setGluons(boolean premium, int tier, long units) {
        if (tier < 1 || tier > SIZE) return;
        BpReward[] pool = premium ? PREM : FREE;
        pool[tier - 1] = units > 0L ? BpReward.gluons(units) : BpReward.empty();
        configured = true;
        save();
    }

    /** How many slots of a track are money slots (used by the chest command output). */
    public static int gluonSlots(boolean premium) {
        BpReward[] pool = premium ? PREM : FREE;
        int n = 0;
        for (BpReward r : pool) if (r.isGluons()) n++;
        return n;
    }

    /** How many slots of a track hold any reward (item or gluons). */
    public static int filledSlots(boolean premium) {
        BpReward[] pool = premium ? PREM : FREE;
        int n = 0;
        for (BpReward r : pool) {
            if (r != null && !r.isEmpty()) n++;
        }
        return n;
    }

    private static String sha256Hex(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >>> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception ignored) {
            return "";
        }
    }

    /**
     * Writes the bundled default over config/coint_ui_rewards.json once per distinct bundled
     * revision. Later edits made in game or in the admin panel survive restarts until a new
     * bundled default ships in an updated jar.
     */
    private static void syncBundledDefault() {
        byte[] bundled;
        try (InputStream in = RewardPools.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (in == null) return;
            bundled = in.readAllBytes();
        } catch (Exception ignored) {
            return;
        }
        if (bundled.length == 0) return;
        String hash = sha256Hex(bundled);
        if (hash.isEmpty()) return;
        try {
            if (DEFAULT_MARKER.exists() && FILE.exists()) {
                String seen = new String(Files.readAllBytes(DEFAULT_MARKER.toPath()), StandardCharsets.UTF_8).trim();
                if (hash.equals(seen)) return;
            }
            File parent = FILE.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            boolean same = false;
            if (FILE.exists() && FILE.length() == bundled.length) {
                same = java.util.Arrays.equals(Files.readAllBytes(FILE.toPath()), bundled);
            }
            if (!same) Files.write(FILE.toPath(), bundled);
            Files.write(DEFAULT_MARKER.toPath(), (hash + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // Read-only config or I/O error: keep loading the existing external config.
        }
    }

    public static void load() {
        seasonStart = DEFAULT_SEASON_START;
        seasonEnd = DEFAULT_SEASON_END;
        configured = false;
        java.util.Arrays.fill(FREE, BpReward.empty());
        java.util.Arrays.fill(PREM, BpReward.empty());

        syncBundledDefault();

        JsonObject obj = null;
        if (FILE.exists()) {
            try (FileReader r = new FileReader(FILE)) {
                obj = JsonParser.parseReader(r).getAsJsonObject();
            } catch (Exception ignored) {
                obj = null;
            }
        }
        if (obj == null) {
            try (InputStream in = RewardPools.class.getResourceAsStream(DEFAULT_RESOURCE)) {
                if (in != null) {
                    try (InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        obj = JsonParser.parseReader(r).getAsJsonObject();
                    }
                }
            } catch (Exception ignored) {
                obj = null;
            }
        }
        if (obj == null) return;
        try {
            configured = obj.has("configured") && obj.get("configured").getAsBoolean();
            if (obj.has("seasonStart") && obj.get("seasonStart").isJsonPrimitive()) {
                seasonStart = parseSeason(obj.get("seasonStart").getAsString(), DEFAULT_SEASON_START);
            }
            if (obj.has("seasonEnd") && obj.get("seasonEnd").isJsonPrimitive()) {
                seasonEnd = parseSeason(obj.get("seasonEnd").getAsString(), DEFAULT_SEASON_END);
            }
            if (obj.has("free")) readArray(obj.getAsJsonArray("free"), FREE);
            if (obj.has("premium")) readArray(obj.getAsJsonArray("premium"), PREM);
        } catch (Exception ignored) {
            // keep defaults
        }
    }

    private static void readArray(JsonArray arr, BpReward[] dst) {
        if (arr == null) return;
        for (int i = 0; i < SIZE && i < arr.size(); i++) {
            JsonElement e = arr.get(i);
            if (e == null || e.isJsonNull()) { dst[i] = BpReward.empty(); continue; }
            try {
                dst[i] = BpReward.parse(e.getAsString());
            } catch (Exception ignored) {
                dst[i] = BpReward.empty();
            }
        }
    }

    public static boolean save() {
        return write(FILE);
    }

    /** Writes the pool in the exact format the admin web panel expects. Returns false on I/O error. */
    public static boolean export() {
        return write(FILE);
    }

    private static boolean write(File file) {
        try {
            if (file.getParentFile() != null && !file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            String json = toJsonString(FREE, PREM, configured, seasonStart, seasonEnd);
            try (FileWriter w = new FileWriter(file, java.nio.charset.StandardCharsets.UTF_8)) {
                w.write(json);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String toJsonString(BpReward[] free, BpReward[] prem, boolean configured,
                                       LocalDateTime start, LocalDateTime end) {
        JsonObject obj = new JsonObject();
        obj.addProperty("configured", configured);
        obj.addProperty("seasonStart", start.format(ISO));
        obj.addProperty("seasonEnd", end.format(ISO));
        obj.add("free", writeArray(free));
        obj.add("premium", writeArray(prem));
        return GSON.toJson(obj);
    }

    /** Current pools + season dates as a JSON string (used by the graphical editor). */
    public static String editorJson() {
        return toJsonString(FREE, PREM, configured, seasonStart, seasonEnd);
    }

    public static String toEditorJson(BpReward[] free, BpReward[] prem,
                                      LocalDateTime start, LocalDateTime end) {
        return toJsonString(free, prem, true, start, end);
    }

    /** Client-side non-validating parse of an editor payload. */
    public static EditorSnapshot readEditor(String json) {
        EditorSnapshot snap = new EditorSnapshot();
        try {
            JsonObject obj = JsonParser.parseString(json == null ? "{}" : json).getAsJsonObject();
            snap.configured = obj.has("configured") && obj.get("configured").getAsBoolean();
            if (obj.has("seasonStart") && obj.get("seasonStart").isJsonPrimitive()) {
                snap.seasonStart = parseSeason(obj.get("seasonStart").getAsString(), DEFAULT_SEASON_START);
            }
            if (obj.has("seasonEnd") && obj.get("seasonEnd").isJsonPrimitive()) {
                snap.seasonEnd = parseSeason(obj.get("seasonEnd").getAsString(), DEFAULT_SEASON_END);
            }
            readArray(obj.getAsJsonArray("free"), snap.free);
            readArray(obj.getAsJsonArray("premium"), snap.premium);
        } catch (Throwable ignored) {
            // defaults
        }
        return snap;
    }

    public static final class EditorSnapshot {
        public final BpReward[] free = empty();
        public final BpReward[] premium = empty();
        public LocalDateTime seasonStart = DEFAULT_SEASON_START;
        public LocalDateTime seasonEnd = DEFAULT_SEASON_END;
        public boolean configured = false;
    }

    /**
     * Validates and applies an editor payload, saves the config and returns a list of errors.
     * Everything is validated before the live pools are touched.
     */
    public static List<String> applyEditor(String json) {
        List<String> errors = new ArrayList<>();
        JsonObject obj;
        try {
            obj = JsonParser.parseString(json == null ? "" : json).getAsJsonObject();
        } catch (Throwable t) {
            errors.add("Некорректный JSON редактора");
            return errors;
        }

        BpReward[] newFree = empty();
        BpReward[] newPrem = empty();
        validateArray(obj.getAsJsonArray("free"), newFree, "Бесплатный", errors);
        validateArray(obj.getAsJsonArray("premium"), newPrem, "Премиум", errors);

        LocalDateTime newStart = seasonStart;
        LocalDateTime newEnd = seasonEnd;
        if (obj.has("seasonStart")) {
            if (!obj.get("seasonStart").isJsonPrimitive()) {
                errors.add("Некорректная дата начала сезона");
            } else {
                LocalDateTime parsed = parseSeasonStrict(obj.get("seasonStart").getAsString());
                if (parsed == null) errors.add("Некорректная дата начала сезона");
                else newStart = parsed;
            }
        }
        if (obj.has("seasonEnd")) {
            if (!obj.get("seasonEnd").isJsonPrimitive()) {
                errors.add("Некорректная дата окончания сезона");
            } else {
                LocalDateTime parsed = parseSeasonStrict(obj.get("seasonEnd").getAsString());
                if (parsed == null) errors.add("Некорректная дата окончания сезона");
                else newEnd = parsed;
            }
        }
        if (newStart != null && newEnd != null && !newEnd.isAfter(newStart)) {
            errors.add("Дата окончания сезона должна быть позже даты начала");
        }
        if (!errors.isEmpty()) return errors;

        for (int i = 0; i < SIZE; i++) {
            FREE[i] = newFree[i] == null ? BpReward.empty() : newFree[i];
            PREM[i] = newPrem[i] == null ? BpReward.empty() : newPrem[i];
        }
        seasonStart = newStart;
        seasonEnd = newEnd;
        configured = true;
        if (!save()) errors.add("Не удалось записать config/coint_ui_rewards.json");
        return errors;
    }

    private static void validateArray(JsonArray arr, BpReward[] dst, String track, List<String> errors) {
        if (arr == null) return;
        if (arr.size() > SIZE) {
            errors.add(track + " трек: слишком много слотов (" + arr.size() + " > " + SIZE + ")");
        }
        int limit = Math.min(SIZE, arr.size());
        for (int i = 0; i < limit; i++) {
            JsonElement e = arr.get(i);
            if (e == null || e.isJsonNull()) {
                dst[i] = BpReward.empty();
                continue;
            }
            if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
                errors.add(track + " трек, уровень " + (i + 1) + ": ожидалась строка SNBT");
                continue;
            }
            BpReward reward = BpReward.parse(e.getAsString());
            if (reward.isEmpty()) {
                errors.add(track + " трек, уровень " + (i + 1) + ": некорректная награда");
                continue;
            }
            if (reward.isGluons()) {
                if (reward.units() <= 0L || reward.units() > 10_000_000_000L) {
                    errors.add(track + " трек, уровень " + (i + 1) + ": сумма глюонов вне диапазона");
                    continue;
                }
            } else if (reward.isCase()) {
                if (com.coint.ui.cases.CaseCatalog.find(reward.caseId()) == null) {
                    errors.add(track + " трек, уровень " + (i + 1) + ": неизвестный кейс " + reward.caseId());
                    continue;
                }
                if (reward.caseCount() < 1 || reward.caseCount() > 1000) {
                    errors.add(track + " трек, уровень " + (i + 1) + ": количество кейсов 1..1000");
                    continue;
                }
            } else {
                ItemStack stack = reward.stack();
                if (stack.isEmpty() || stack.getItem() == net.minecraft.world.item.Items.AIR) {
                    errors.add(track + " трек, уровень " + (i + 1) + ": предмет не найден");
                    continue;
                }
                if (stack.getCount() < 1 || stack.getCount() > 127) {
                    errors.add(track + " трек, уровень " + (i + 1) + ": количество предмета 1..127");
                    continue;
                }
            }
            dst[i] = reward;
        }
    }

    private static JsonArray writeArray(BpReward[] src) {
        JsonArray arr = new JsonArray();
        for (BpReward reward : src) {
            String snbt = reward == null ? null : reward.snbt();
            if (snbt == null) {
                arr.add(JsonNull.INSTANCE);
            } else {
                arr.add(snbt);
            }
        }
        return arr;
    }

    public static String filePath() { return FILE.getAbsolutePath(); }
}
