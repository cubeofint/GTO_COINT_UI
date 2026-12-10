package com.coint.ui.client.hologram;

import com.coint.ui.hologram.Holograms;

import java.util.List;

/** Client mirror of the decorative hologram list. */
public final class ClientHolograms {
    private static volatile List<Holograms.Entry> entries = List.of();

    private ClientHolograms() {}

    public static void apply(List<Holograms.Entry> next) {
        entries = next == null ? List.of() : List.copyOf(next);
    }

    public static List<Holograms.Entry> entries() {
        return entries;
    }
}
