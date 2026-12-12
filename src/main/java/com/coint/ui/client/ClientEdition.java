package com.coint.ui.client;

import com.coint.ui.CointUiMod;

/**
 * Client-side edition resolution.
 *
 * <p>Order: the last synced server branding, then the window title (Prism shows the
 * instance name there), then {@code -Dcoint.edition=expert}/{@code COINT_EDITION},
 * then the build-time marker.</p>
 */
public final class ClientEdition {
    private static Boolean expert;
    private static boolean probed;

    private ClientEdition() {}

    public static boolean expert() {
        if (expert == null) expert = resolve();
        return expert;
    }

    public static String label() {
        return expert() ? "EXPERT" : "NORMAL";
    }

    private static boolean resolve() {
        // An explicit launch argument marks the whole instance, so it beats the cached
        // branding of whatever server was joined last.
        com.coint.ui.config.CointLaunchArgs.Edition explicit =
                com.coint.ui.config.CointLaunchArgs.explicitEdition();
        if (explicit != null) return explicit
                == com.coint.ui.config.CointLaunchArgs.Edition.EXPERT;
        String branding = ClientBranding.edition();
        if (!branding.isBlank()) return "expert".equalsIgnoreCase(branding);
        Boolean title = windowTitleExpert();
        if (title != null) return title;
        return Edition.expert();
    }

    /** Prism puts the instance name (e.g. "[Expert Mode]") into the GLFW window title. */
    private static Boolean windowTitleExpert() {
        if (probed) return null;
        probed = true;
        try {
            Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW");
            var get = glfw.getMethod("glfwGetWindowTitle", long.class);
            var window = net.minecraft.client.Minecraft.getInstance().getWindow();
            Object title = get.invoke(null, window.getWindow());
            if (title instanceof String text && !text.isBlank()) {
                boolean value = text.toLowerCase(java.util.Locale.ROOT).contains("expert");
                CointUiMod.LOGGER.info("[Edition] window title '{}' -> {}", text,
                        value ? "expert" : "normal");
                return value;
            }
        } catch (Throwable ignored) {
            // LWJGL 3.3.1 has no glfwGetWindowTitle; fall back to config/marker.
        }
        return null;
    }
}
