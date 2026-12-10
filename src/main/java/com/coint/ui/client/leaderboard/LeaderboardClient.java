package com.coint.ui.client.leaderboard;

/** Client entry point: opens the interactive board over the world screen. */
public final class LeaderboardClient {
    private LeaderboardClient() {}

    public static void open(String json, String type) {
        com.coint.ui.client.mui.MuiDashboard.openLeaderboard(json, type);
    }
}
