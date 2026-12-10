package com.coint.ui.polls;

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
 * Poll definitions persisted in {@code config/coint_ui/polls.json}.
 *
 * <p>Votes live in the world save ({@link PollVotes}); this file only carries the questions, so
 * an admin can prepare polls offline, copy them between servers or keep them in version control.</p>
 */
public final class PollStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static volatile List<Poll> ALL = new ArrayList<>();
    private static volatile boolean loaded;

    public static final class Root {
        public int version = 1;
        public List<Poll> polls = new ArrayList<>();
    }

    private PollStore() {}

    private static Path file() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("polls.json");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        Path path = file();
        if (path == null || !Files.isRegularFile(path)) {
            ALL = new ArrayList<>();
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Root root = GSON.fromJson(reader, Root.class);
            ALL = root == null || root.polls == null ? new ArrayList<>() : new ArrayList<>(root.polls);
            CointUiMod.LOGGER.info("[Polls] loaded {} poll(s) from {}", ALL.size(), path);
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Polls] cannot read {}: {}", path, throwable.toString());
            ALL = new ArrayList<>();
        }
    }

    public static synchronized void reload() {
        loaded = false;
        load();
    }

    public static synchronized boolean save() {
        Path path = file();
        if (path == null) return false;
        try {
            Files.createDirectories(path.getParent());
            Root root = new Root();
            root.polls = new ArrayList<>(ALL);
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
            return true;
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Polls] cannot write {}: {}", path, throwable.toString());
            return false;
        }
    }

    public static List<Poll> all() {
        load();
        return new ArrayList<>(ALL);
    }

    public static Poll byId(String id) {
        if (id == null) return null;
        load();
        String wanted = id.trim().toLowerCase(java.util.Locale.ROOT);
        for (Poll poll : ALL) {
            if (poll != null && poll.cleanId().equals(wanted)) return poll;
        }
        return null;
    }

    public static void add(Poll poll) {
        load();
        ALL.add(poll);
        save();
    }

    public static boolean remove(String id) {
        Poll poll = byId(id);
        if (poll == null) return false;
        ALL.remove(poll);
        save();
        return true;
    }

    public static void touch() {
        save();
    }
}
