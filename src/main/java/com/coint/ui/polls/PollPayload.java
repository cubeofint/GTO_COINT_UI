package com.coint.ui.polls;

import java.util.ArrayList;
import java.util.List;

/** JSON body of the S2C poll snapshot. */
public final class PollPayload {
    public List<PollView> polls = new ArrayList<>();
    public boolean canManage;
}
