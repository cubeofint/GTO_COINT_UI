package com.coint.ui.polls;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * World-scoped vote storage: {@code world/data/coint_polls.dat}.
 *
 * <p>Every row is keyed by the player UUID so a re-login cannot vote twice. Anonymous polls keep
 * the UUID internally (it is needed for de-duplication) but the aggregate export never exposes
 * the mapping.</p>
 */
public final class PollVotes extends SavedData {
    private static final String ID = "coint_polls";
    private static final int VERSION = 1;

    private final Map<String, Map<UUID, Integer>> votes = new HashMap<>();

    public static PollVotes get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(PollVotes::load, PollVotes::new, ID);
    }

    public static PollVotes load(CompoundTag tag) {
        PollVotes data = new PollVotes();
        ListTag polls = tag.getList("polls", Tag.TAG_COMPOUND);
        for (int i = 0; i < polls.size(); i++) {
            CompoundTag row = polls.getCompound(i);
            String pollId = row.getString("id");
            if (pollId.isEmpty()) continue;
            Map<UUID, Integer> byPlayer = new HashMap<>();
            ListTag players = row.getList("players", Tag.TAG_COMPOUND);
            for (int j = 0; j < players.size(); j++) {
                CompoundTag entry = players.getCompound(j);
                try {
                    byPlayer.put(UUID.fromString(entry.getString("uuid")), entry.getInt("mask"));
                } catch (Throwable ignored) {
                    // malformed row: skip rather than fail the whole file
                }
            }
            data.votes.put(pollId, byPlayer);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("dataVersion", VERSION);
        ListTag polls = new ListTag();
        for (Map.Entry<String, Map<UUID, Integer>> poll : votes.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("id", poll.getKey());
            ListTag players = new ListTag();
            for (Map.Entry<UUID, Integer> entry : poll.getValue().entrySet()) {
                CompoundTag player = new CompoundTag();
                player.putString("uuid", entry.getKey().toString());
                player.putInt("mask", entry.getValue());
                players.add(player);
            }
            row.put("players", players);
            polls.add(row);
        }
        tag.put("polls", polls);
        return tag;
    }

    public int mask(String pollId, UUID player) {
        Map<UUID, Integer> byPlayer = votes.get(pollId);
        if (byPlayer == null || player == null) return 0;
        return byPlayer.getOrDefault(player, 0);
    }

    public void put(String pollId, UUID player, int mask) {
        votes.computeIfAbsent(pollId, key -> new HashMap<>()).put(player, mask);
        setDirty();
    }

    public void removePlayer(String pollId, UUID player) {
        Map<UUID, Integer> byPlayer = votes.get(pollId);
        if (byPlayer != null && byPlayer.remove(player) != null) setDirty();
    }

    public void dropPoll(String pollId) {
        if (votes.remove(pollId) != null) setDirty();
    }

    /** Tallies for one poll: index = option, value = number of votes. */
    public int[] tally(String pollId, int optionCount) {
        int[] counts = new int[Math.max(0, optionCount)];
        Map<UUID, Integer> byPlayer = votes.get(pollId);
        if (byPlayer == null) return counts;
        for (int mask : byPlayer.values()) {
            for (int i = 0; i < counts.length; i++) {
                if ((mask & (1 << i)) != 0) counts[i]++;
            }
        }
        return counts;
    }

    /** Number of players who voted in this poll. */
    public int voters(String pollId) {
        Map<UUID, Integer> byPlayer = votes.get(pollId);
        return byPlayer == null ? 0 : byPlayer.size();
    }
}
