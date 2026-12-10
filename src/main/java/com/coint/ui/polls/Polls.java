package com.coint.ui.polls;

import com.coint.ui.data.BpData;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.PollNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Poll service: creation, voting, tallies, auto-close and exports.
 *
 * <p>The server is the only authority: clients send a bitmask, the server validates the poll and
 * the audience, stores the vote in the world save and rebroadcasts the per-player snapshot.</p>
 */
public final class Polls {
    public static final int VOTE_OK = 0;
    public static final int VOTE_UNKNOWN = 1;
    public static final int VOTE_CLOSED = 2;
    public static final int VOTE_BAD_MASK = 3;
    public static final int VOTE_AUDIENCE = 4;
    public static final int VOTE_ALREADY = 5;

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private Polls() {}

    /* ------------------------------------------------------------- definitions */

    public static Poll create(String id, String title) {
        String slug = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        Poll poll = new Poll();
        poll.id = slug;
        poll.title = title == null ? "" : title.trim();
        poll.createdAt = System.currentTimeMillis();
        if (PollStore.byId(slug) == null) PollStore.add(poll);
        return poll;
    }

    public static String autoId() {
        return "poll_" + Long.toString(System.currentTimeMillis(), 36);
    }

    public static Poll createAndOpen(ServerPlayer creator, String title, String description,
                                     List<String> options, boolean multi, boolean anonymous,
                                     boolean live, boolean changeable, int minutes,
                                     String audience) {
        String id = autoId();
        while (PollStore.byId(id) != null) id = autoId() + "x";
        Poll poll = create(id, title);
        poll.description = description == null ? "" : description.trim();
        poll.options = new ArrayList<>();
        if (options != null) {
            for (String option : options) {
                if (option != null && !option.isBlank()) poll.options.add(option.trim());
            }
        }
        poll.multi = multi;
        poll.anonymous = anonymous;
        poll.live = live;
        poll.changeable = changeable;
        poll.audience = "premium".equalsIgnoreCase(audience) ? "premium" : "all";
        poll.createdBy = creator == null ? "" : creator.getScoreboardName();
        applyDuration(poll, minutes);
        PollStore.touch();
        open(poll, creator == null ? null : creator.getServer(), true);
        return poll;
    }

    public static boolean addOption(Poll poll, String option) {
        if (poll == null || option == null || option.isBlank()) return false;
        List<String> options = new ArrayList<>(poll.cleanOptions());
        if (options.size() >= 8) return false;
        String value = option.trim();
        if (value.length() > 96) value = value.substring(0, 96);
        options.add(value);
        poll.options = options;
        PollStore.touch();
        return true;
    }

    public static boolean setMode(Poll poll, boolean multi) {
        if (poll == null) return false;
        poll.multi = multi;
        if (!multi && poll.cleanOptions().size() > 0) {
            // single-choice: drop multi bits from stored votes on the next write
        }
        PollStore.touch();
        return true;
    }

    public static void toggleFlag(Poll poll, String flag) {
        if (poll == null || flag == null) return;
        switch (flag.toLowerCase(Locale.ROOT)) {
            case "anonymous" -> poll.anonymous = !poll.anonymous;
            case "live" -> poll.live = !poll.live;
            case "change" -> poll.changeable = !poll.changeable;
            default -> { return; }
        }
        PollStore.touch();
    }

    public static void setAudience(Poll poll, String audience) {
        if (poll == null) return;
        poll.audience = "premium".equalsIgnoreCase(audience) ? "premium" : "all";
        PollStore.touch();
    }

    public static void applyDuration(Poll poll, int minutes) {
        if (poll == null) return;
        if (minutes <= 0) {
            poll.closesAt = 0L;
        } else {
            poll.closesAt = System.currentTimeMillis() + minutes * 60_000L;
        }
        PollStore.touch();
    }

    public static boolean open(Poll poll, MinecraftServer server, boolean announce) {
        if (poll == null || !poll.usable() || poll.open) return false;
        poll.open = true;
        poll.closesAt = poll.closesAt <= System.currentTimeMillis() ? 0L : poll.closesAt;
        PollStore.touch();
        if (announce) {
            BpNetwork.notifyAll("✦ Новый опрос: " + poll.cleanTitle()
                    + " — откройте меню COINT", BpNetwork.NOTIFY_POLL);
        }
        broadcast(server);
        return true;
    }

    public static boolean close(Poll poll, MinecraftServer server, boolean announce) {
        if (poll == null || !poll.open) return false;
        poll.open = false;
        PollStore.touch();
        if (announce) {
            BpNetwork.notifyAll("✦ Опрос завершён: " + poll.cleanTitle(), BpNetwork.NOTIFY_POLL);
        }
        broadcast(server);
        return true;
    }

    /* ----------------------------------------------------------------- voting */

    public static int vote(ServerPlayer player, String pollId, int mask, MinecraftServer server) {
        Poll poll = PollStore.byId(pollId);
        if (poll == null) return VOTE_UNKNOWN;
        if (!poll.open || poll.expired(System.currentTimeMillis())) return VOTE_CLOSED;
        List<String> options = poll.cleanOptions();
        if (options.size() < 2) return VOTE_BAD_MASK;
        int full = (1 << options.size()) - 1;
        if (mask == 0 || (mask & ~full) != 0) return VOTE_BAD_MASK;
        if (!poll.multi && Integer.bitCount(mask) != 1) return VOTE_BAD_MASK;
        if (poll.premiumOnly() && !BpData.isPremium(player)) return VOTE_AUDIENCE;

        PollVotes votes = PollVotes.get(server);
        int current = votes.mask(poll.cleanId(), player.getUUID());
        if (current != 0 && !poll.changeable) return VOTE_ALREADY;
        if (current == mask) return VOTE_OK;

        votes.put(poll.cleanId(), player.getUUID(), mask);
        broadcast(server);
        return VOTE_OK;
    }

    /* --------------------------------------------------------------- snapshots */

    public static List<PollView> views(ServerPlayer viewer, MinecraftServer server) {
        List<Poll> polls = PollStore.all();
        polls.sort(Comparator
                .comparing((Poll poll) -> poll.open ? 0 : 1)
                .thenComparing(poll -> -poll.createdAt));
        PollVotes votes = PollVotes.get(server);
        List<PollView> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        boolean manage = viewer != null && viewer.hasPermissions(2);
        for (Poll poll : polls) {
            if (poll == null || poll.cleanId().isEmpty()) continue;
            List<String> options = poll.cleanOptions();
            if (options.size() < 2) continue;
            PollView view = new PollView();
            view.id = poll.cleanId();
            view.title = poll.cleanTitle();
            view.description = poll.description == null ? "" : poll.description;
            view.options = options;
            view.multi = poll.multi;
            view.anonymous = poll.anonymous;
            view.live = poll.live;
            view.open = poll.open && !poll.expired(now);
            view.changeable = poll.changeable;
            view.closesAt = poll.closesAt;
            view.audience = poll.premiumOnly() ? "premium" : "all";
            view.canManage = manage;
            view.voted = viewer == null ? 0 : votes.mask(view.id, viewer.getUUID());
            if (!view.open || poll.live) {
                view.counts = votes.tally(view.id, options.size());
                view.total = votes.voters(view.id);
            } else {
                view.counts = new int[0];
                view.total = 0;
            }
            out.add(view);
        }
        return out;
    }

    public static void broadcast(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PollNetwork.sendList(player);
        }
    }

    /** Called once per second from the server tick. */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Poll poll : PollStore.all()) {
            if (poll != null && poll.open && poll.expired(now)) {
                poll.open = false;
                BpNetwork.notifyAll("✦ Опрос завершён: " + poll.cleanTitle(), BpNetwork.NOTIFY_POLL);
                changed = true;
            }
        }
        if (changed) {
            PollStore.touch();
            broadcast(server);
        }
    }

    /* ----------------------------------------------------------------- reports */

    /** Human-readable result lines for chat. */
    public static List<String> resultLines(Poll poll, MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        if (poll == null) return lines;
        PollVotes votes = PollVotes.get(server);
        List<String> options = poll.cleanOptions();
        int[] counts = votes.tally(poll.cleanId(), options.size());
        int voters = votes.voters(poll.cleanId());
        lines.add("Опрос «" + poll.cleanTitle() + "» — "
                + (poll.open ? "идёт" : "завершён") + ", голосов: " + voters);
        for (int i = 0; i < options.size(); i++) {
            double pct = voters <= 0 ? 0D : 100D * counts[i] / voters;
            lines.add(String.format(Locale.ROOT, " %d. %s — %d (%.1f%%)",
                    i + 1, options.get(i), counts[i], pct));
        }
        if (poll.closesAt > 0L) {
            lines.add("Дедлайн: " + DATE.format(Instant.ofEpochMilli(poll.closesAt)));
        }
        if (poll.anonymous) lines.add("Анонимный: персональные голоса не раскрываются.");
        return lines;
    }

    /** Writes a CSV next to the definitions and returns its path (null on failure). */
    public static Path export(Poll poll, MinecraftServer server) {
        if (poll == null) return null;
        Path dir;
        try {
            dir = FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("polls").resolve("exports");
            Files.createDirectories(dir);
        } catch (Throwable throwable) {
            return null;
        }
        Path file = dir.resolve(poll.cleanId() + "-"
                + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv");
        PollVotes votes = PollVotes.get(server);
        List<String> options = poll.cleanOptions();
        int[] counts = votes.tally(poll.cleanId(), options.size());
        int voters = votes.voters(poll.cleanId());
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');   // Excel opens UTF-8 CSV correctly with a BOM
            writer.write("poll,question,state,voters,option,votes,percent\n");
            for (int i = 0; i < options.size(); i++) {
                double pct = voters <= 0 ? 0D : 100D * counts[i] / voters;
                writer.write(csv(poll.cleanId()) + "," + csv(poll.cleanTitle()) + ","
                        + (poll.open ? "open" : "closed") + "," + voters + ","
                        + csv(options.get(i)) + "," + counts[i] + ","
                        + String.format(Locale.ROOT, "%.2f", pct) + "\n");
            }
            return file;
        } catch (Throwable throwable) {
            return null;
        }
    }

    private static String csv(String value) {
        String text = value == null ? "" : value;
        return '"' + text.replace("\"", "\"\"") + '"';
    }
}
