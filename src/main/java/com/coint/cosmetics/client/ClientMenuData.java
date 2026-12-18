package com.coint.cosmetics.client;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Data from the last "open menu" packet. ModernUI screens are built after the packet is handled,
 * so the list is kept here until the fragment is constructed.
 */
public final class ClientMenuData {
    private static Set<String> usable;
    private static Set<String> allowedMedals = Set.of();

    private ClientMenuData() {
    }

    public static void set(List<String> allowedMedals, List<String> usable) {
        allowedMedals = allowedMedals == null ? List.of() : allowedMedals;
        ClientMenuData.allowedMedals = new HashSet<>(allowedMedals);
        ClientMenuData.usable = usable == null ? null : new HashSet<>(usable);
    }

    /** Replaces only the availability list, keeping the staff medal list. */
    public static void setUsable(List<String> usable) {
        ClientMenuData.usable = usable == null ? null : new HashSet<>(usable);
    }

    /** Forget everything when leaving a server so a new session starts with a fresh sync. */
    public static void clear() {
        usable = null;
        allowedMedals = Set.of();
    }

    /** null = the server list has not arrived yet (only free non-staff cosmetics are assumed usable). */
    public static Set<String> usable() {
        return usable;
    }

    public static Set<String> allowedMedals() {
        return allowedMedals;
    }
}
