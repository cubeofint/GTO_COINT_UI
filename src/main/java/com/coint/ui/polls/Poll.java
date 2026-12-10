package com.coint.ui.polls;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One poll definition. Stored as JSON in {@code config/coint_ui/polls.json}, so the file can be
 * edited by hand or shipped with an event pack. Fields are public on purpose: Gson maps them
 * without a custom adapter.
 */
public final class Poll {
    public String id = "";
    public String title = "";
    public String description = "";
    public List<String> options = new ArrayList<>();
    /** Allow selecting more than one option. */
    public boolean multi;
    /** Do not show individual votes or a per-player breakdown in exports. */
    public boolean anonymous;
    /** Show live tallies while the poll is still open. */
    public boolean live;
    /** Let a player change their vote while the poll is open. */
    public boolean changeable;
    /** all | premium */
    public String audience = "all";
    public boolean open;
    public long createdAt;
    /** Epoch millis, 0 = closes only by command. */
    public long closesAt;
    public String createdBy = "";

    public String cleanId() {
        String value = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        return value.matches("[a-z0-9_\\-]{2,32}") ? value : "";
    }

    public String cleanTitle() {
        String value = title == null ? "" : title.trim();
        return value.length() > 120 ? value.substring(0, 120) : value;
    }

    public List<String> cleanOptions() {
        List<String> out = new ArrayList<>();
        if (options == null) return out;
        for (String option : options) {
            if (option == null) continue;
            String value = option.trim();
            if (value.isEmpty()) continue;
            if (value.length() > 96) value = value.substring(0, 96);
            out.add(value);
            if (out.size() >= 8) break;
        }
        return out;
    }

    /** A draft is valid when it has a slug, a question and at least two options. */
    public boolean usable() {
        return !cleanId().isEmpty() && !cleanTitle().isEmpty() && cleanOptions().size() >= 2;
    }

    public boolean premiumOnly() {
        return "premium".equalsIgnoreCase(audience);
    }

    public boolean closed() {
        return !open;
    }

    public boolean expired(long now) {
        return closesAt > 0L && now >= closesAt;
    }
}
