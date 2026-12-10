package com.coint.ui.client.radio;

/**
 * A player-added station stored in {@code coint_ui-client.json}.
 *
 * <p>Kept as a plain mutable class (not a record) so Gson can read and write old configs without
 * extra adapters.</p>
 */
public final class RadioCustomStation {
    public String id;
    public String name;
    public String url;
    public int accent;

    public RadioCustomStation() {
    }

    public RadioCustomStation(String id, String name, String url, int accent) {
        this.id = id;
        this.name = name;
        this.url = url;
        this.accent = accent;
    }

    public RadioStation toStation() {
        return new RadioStation(id, name, "СВОЯ СТАНЦИЯ", url, accent, "URL");
    }
}
