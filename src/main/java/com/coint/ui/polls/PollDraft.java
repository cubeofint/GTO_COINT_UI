package com.coint.ui.polls;

import java.util.ArrayList;
import java.util.List;

/** JSON body of the in-game "create poll" form (C2S). */
public final class PollDraft {
    public String title = "";
    public String description = "";
    public List<String> options = new ArrayList<>();
    public boolean multi;
    public boolean anonymous;
    public boolean live;
    /** 0 = no deadline. */
    public int minutes = 1440;
    public String audience = "all";
}
