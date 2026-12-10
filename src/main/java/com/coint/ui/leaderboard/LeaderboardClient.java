package com.coint.ui.leaderboard;

/** Client-side mirror of the viewer's own place in the three boards. */
public final class LeaderboardClient {
    private LeaderboardClient() {}

    public static volatile int rankCombined;
    public static volatile int rankWealth;
    public static volatile int rankOnline;
    public static volatile long scoreCombined;
    public static volatile long scoreWealth;
    public static volatile long scoreOnline;
    /** Bumped on every server push so baked textures can be invalidated. */
    public static volatile long stamp;

    public static void update(int combinedRank, long combinedScore,
                              int wealthRank, long wealthScore,
                              int onlineRank, long onlineScore) {
        rankCombined = combinedRank;
        scoreCombined = combinedScore;
        rankWealth = wealthRank;
        scoreWealth = wealthScore;
        rankOnline = onlineRank;
        scoreOnline = onlineScore;
        stamp++;
    }

    public static int rank(String type) {
        return switch (type) {
            case LeaderboardPayload.WEALTH -> rankWealth;
            case LeaderboardPayload.ONLINE -> rankOnline;
            default -> rankCombined;
        };
    }

    public static long score(String type) {
        return switch (type) {
            case LeaderboardPayload.WEALTH -> scoreWealth;
            case LeaderboardPayload.ONLINE -> scoreOnline;
            default -> scoreCombined;
        };
    }
}
