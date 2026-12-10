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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Polls the player has already been shown as a one-time popup.
 *
 * <p>Polls are not a tab: when a poll is unanswered the menu shows it once. Closing or voting
 * records the id here, so the same poll never pops up again on this client.</p>
 */
public final class ClientPollSeen {
    private static final int MAX = 100;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final class Root {
        public int version = 1;
        public List<String> seen = new ArrayList<>();
    }

    private static final Set<String> SEEN = new LinkedHashSet<>();
    private static boolean loaded;

    private ClientPollSeen() {}

    private static Path file() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("coint_ui-client").resolve("seen_polls.json");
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
            if (root != null && root.seen != null) SEEN.addAll(root.seen);
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Polls] cannot read seen list: {}", throwable.toString());
        }
    }

    private static synchronized void save() {
        Path path = file();
        if (path == null) return;
        try {
            Files.createDirectories(path.getParent());
            Root root = new Root();
            root.seen = new ArrayList<>(SEEN);
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Polls] cannot write seen list: {}", throwable.toString());
        }
    }

    public static boolean seen(String pollId) {
        load();
        synchronized (ClientPollSeen.class) {
            return SEEN.contains(pollId);
        }
    }

    public static void markSeen(String pollId) {
        if (pollId == null || pollId.isBlank()) return;
        synchronized (ClientPollSeen.class) {
            load();
            if (!SEEN.add(pollId)) return;
            while (SEEN.size() > MAX) {
                String first = SEEN.iterator().next();
                SEEN.remove(first);
            }
            save();
        }
    }

    public static void clear() {
        synchronized (ClientPollSeen.class) {
            load();
            SEEN.clear();
            save();
        }
    }
}
