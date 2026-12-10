package com.coint.ui.polls;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-facing snapshot of one poll: the definition plus tallies and the viewer's own vote.
 *
 * <p>When a poll is open and not marked {@code live}, {@link #counts} stays empty and
 * {@link #total} is zero, so the result cannot be read from the packet before the poll closes.</p>
 */
public final class PollView {
    public String id = "";
    public String title = "";
    public String description = "";
    public List<String> options = new ArrayList<>();
    public boolean multi;
    public boolean anonymous;
    public boolean live;
    public boolean open;
    /** Let a player change their vote while the poll is open. */
    public boolean changeable;
    /** Epoch millis, 0 = no deadline. */
    public long closesAt;
    public String audience = "all";
    /** Votes per option; empty while the poll is open and not live. */
    public int[] counts;
    public int total;
    /** Bitmask of the viewer's choices, 0 when not voted. */
    public int voted;
    public boolean canManage;
}
