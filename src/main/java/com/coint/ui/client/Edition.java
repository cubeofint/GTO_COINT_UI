package com.coint.ui.client;

import com.coint.ui.config.CointLaunchArgs;

/** Build/launch-time GTO edition marker: normal or expert. */
public final class Edition {
    private Edition() {}

    public static boolean expert() {
        return CointLaunchArgs.expert();
    }

    public static String label() {
        return CointLaunchArgs.editionLabel();
    }
}
