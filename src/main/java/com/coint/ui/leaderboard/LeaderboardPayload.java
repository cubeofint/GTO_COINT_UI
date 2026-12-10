package com.coint.ui.leaderboard;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JSON payload rendered by the world screen and the leaderboard GUI. */
public final class LeaderboardPayload {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public static final String COMBINED = "combined";
    public static final String WEALTH = "wealth";
    public static final String ONLINE = "online";

    public Map<String, Snapshot> boards = new LinkedHashMap<>();

    public static final class Snapshot {
        public String type = COMBINED;
        public String title = "";
        public List<Row> rows = new ArrayList<>();
        public long updatedAt;
    }

    public static final class Row {
        public int rank;
        /** Player UUID; used by the admin payout command, never rendered. */
        public String id = "";
        public String name = "";
        public long score;
        public String value = "";
        public String tier = "";
        public String reward = "";
    }
}
