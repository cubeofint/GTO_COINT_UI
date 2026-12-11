package com.coint.ui.emi;

/** Client-only EMI bridge; kept in a separate class so common code never loads EMI. */
public final class EmiClientHooks {
    private EmiClientHooks() {}

    public static void reloadAll() {
        try {
            dev.emi.emi.runtime.EmiReloadManager.reloadRecipes();
        } catch (Throwable ignored) {
            // EMI not present / not ready yet
        }
    }
}
