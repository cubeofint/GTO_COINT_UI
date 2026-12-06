package com.coint.economy.economy;

import net.minecraft.server.MinecraftServer;

/**
 * Glue between the in-memory stores ({@link GluonStore}, {@link Ledger}) and the world file.
 *
 * <p>
 * Load once on server start, then every mutation marks the {@link EconomySavedData} dirty.
 * The actual write happens with the normal world save, so transactions never block on disk.
 * </p>
 */
public final class EconomyPersistence {

    private static volatile EconomySavedData data;

    private EconomyPersistence() {}

    /** Reads balances + ledger from {@code world/data/coint_economy.dat}. */
    public static void load(MinecraftServer server) {
        if (server == null) return;
        EconomySavedData saved = EconomySavedData.get(server);
        GluonStore.restore(saved.balances());
        Ledger.restore(saved.entries(), saved.minted(), saved.burned());
        data = saved;
    }

    /** Called after every balance mutation; cheap, the world save does the I/O. */
    public static void markDirty() {
        EconomySavedData saved = data;
        if (saved != null) saved.markDirty();
    }

    /** Forces one more world save pass (server stop / explicit flush). */
    public static void flush() {
        markDirty();
    }

    /** Detaches from the stopping server; the next load starts from a fresh file. */
    public static void unload() {
        data = null;
    }

    public static boolean loaded() {
        return data != null;
    }
}
