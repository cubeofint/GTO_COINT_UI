package com.coint.ui.client;

/** Client mirror of the online-time rewards shown in the pause menu. */
public final class ClientPlayRewards {
    public record Data(int hourSeconds, int hourTotal, int dailySeconds, int cases,
                       boolean claimed, int maxCases, String caseId, String caseName,
                       int hourReward) {
    }

    private static volatile Data data;

    private ClientPlayRewards() {}

    public static void apply(Data next) {
        data = next;
    }

    public static Data get() {
        return data;
    }
}
