package com.coint.ui.client.radio;

/**
 * One radio station. Streams are Icecast ADTS AAC ("aacp"); the decoder is bundled in the jar.
 *
 * @param id       stable id stored in client prefs
 * @param name     display name ("COINT Radio" header uses the station short name)
 * @param subtitle one-line description shown under the name
 * @param url      direct stream url (https://.../*.aacp)
 * @param accent   RGB accent used by the widget
 */
public record RadioStation(String id, String name, String subtitle, String url, int accent,
                           String provider) {
    public RadioStation(String id, String name, String subtitle, String url, int accent) {
        this(id, name, subtitle, url, accent, "Radio Record");
    }
}
