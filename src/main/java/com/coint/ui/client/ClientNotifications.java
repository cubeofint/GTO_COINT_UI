package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Local inbox behind the bell: every {@code NotificationPacket} lands here as well as in the
 * transient toast, so a player who was typing in chat can still read it later.
 *
 * <p>The history is client-side and capped; it is not synced between machines.</p>
 */
public final class ClientNotifications {
    public static final int KIND_NOTICE = 0;
    public static final int KIND_ACHIEVEMENT = 1;
    public static final int KIND_TRADE = 2;
    public static final int KIND_PREMIUM = 3;
    public static final int KIND_POLL = 4;
    public static final int KIND_REWARD = 5;

    private static final int MAX_ENTRIES = 80;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Entry {
        public int kind;
        public String text = "";
        public long time;
        public boolean read;
    }

    public static final class Root {
        public int version = 1;
        public List<Entry> entries = new ArrayList<>();
    }

    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static boolean loaded;

    private ClientNotifications() {}

    private static Path file() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("coint_ui-client").resolve("notifications.json");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        Path path = file();
        if (path == null || !Files.isRegularFile(path)) return;
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Root root = GSON.fromJson(reader, Root.class);
            if (root != null && root.entries != null) {
                ENTRIES.clear();
                ENTRIES.addAll(root.entries);
            }
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Notify] cannot read inbox: {}", throwable.toString());
        }
    }

    private static synchronized void save() {
        Path path = file();
        if (path == null) return;
        try {
            Files.createDirectories(path.getParent());
            Root root = new Root();
            root.entries = new ArrayList<>(ENTRIES);
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Notify] cannot write inbox: {}", throwable.toString());
        }
    }

    public static void add(int kind, String text) {
        if (text == null) return;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return;
        if (!ClientPrefs.tradeNotifications() && isTradeRelated(kind, trimmed)) {
            // The trade terminal can fire a burst of "sold/bought" notices after a long
            // offline session; the inbox toggle in Settings suppresses only those.
            return;
        }
        synchronized (ClientNotifications.class) {
            load();
            long now = System.currentTimeMillis();
            if (!ENTRIES.isEmpty()) {
                Entry head = ENTRIES.get(0);
                if (head.text.equals(trimmed) && now - head.time < 2000L) return;
            }
            Entry entry = new Entry();
            entry.kind = Math.max(0, Math.min(KIND_REWARD, kind));
            entry.text = trimmed.length() > 512 ? trimmed.substring(0, 512) : trimmed;
            entry.time = now;
            entry.read = false;
            ENTRIES.add(0, entry);
            while (ENTRIES.size() > MAX_ENTRIES) ENTRIES.remove(ENTRIES.size() - 1);
            save();
        }
        notifyListeners();
    }

    private static boolean isTradeRelated(int kind, String text) {
        if (kind == KIND_TRADE) return true;
        String lower = text.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("торгомат") || lower.contains("терминал")
                || lower.contains("trade terminal");
    }

    public static List<Entry> entries() {
        load();
        synchronized (ClientNotifications.class) {
            return new ArrayList<>(ENTRIES);
        }
    }

    public static int unread() {
        load();
        synchronized (ClientNotifications.class) {
            int count = 0;
            for (Entry entry : ENTRIES) if (!entry.read) count++;
            return count;
        }
    }

    public static void markAllRead() {
        boolean changed = false;
        synchronized (ClientNotifications.class) {
            load();
            for (Entry entry : ENTRIES) {
                if (!entry.read) {
                    entry.read = true;
                    changed = true;
                }
            }
            if (changed) save();
        }
        if (changed) notifyListeners();
    }

    /** Marks one entry read; entries are identified by their timestamp. */
    public static void markRead(long time) {
        boolean changed = false;
        synchronized (ClientNotifications.class) {
            load();
            for (Entry entry : ENTRIES) {
                if (entry.time == time && !entry.read) {
                    entry.read = true;
                    changed = true;
                    break;
                }
            }
            if (changed) save();
        }
        if (changed) notifyListeners();
    }

    public static void clear() {
        synchronized (ClientNotifications.class) {
            load();
            ENTRIES.clear();
            save();
        }
        notifyListeners();
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        for (Runnable listener : new ArrayList<>(LISTENERS)) {
            try {
                listener.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
