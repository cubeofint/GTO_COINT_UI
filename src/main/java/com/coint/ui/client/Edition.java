package com.coint.ui.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Build-time GTO edition marker: normal or expert. */
public final class Edition {
    private static Boolean expert;

    private Edition() {}

    public static boolean expert() {
        if (expert == null) {
            boolean value = false;
            try (InputStream in = Edition.class.getResourceAsStream("/assets/coint_ui/edition.txt")) {
                if (in != null) {
                    value = "expert".equalsIgnoreCase(
                            new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
                }
            } catch (Throwable ignored) {
                // treat a missing marker as the normal edition
            }
            expert = value;
        }
        return expert;
    }
}
