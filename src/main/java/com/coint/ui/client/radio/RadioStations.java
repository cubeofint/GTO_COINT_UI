package com.coint.ui.client.radio;

import com.coint.ui.client.ClientPrefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Built-in station list.
 *
 * <p>All Radio Record streams are Icecast ADTS AAC (96 kbps unless the API returns another
 * profile). They are public, free and do not require a token; the player only needs the direct
 * {@code *.aacp} url.</p>
 */
public final class RadioStations {
    public static final String DEFAULT_ID = "lofi";

    private static final List<RadioStation> ALL = List.of(
            new RadioStation("lofi", "Lo-Fi Beats", "Ламповый бит и треск винила",
                    "https://radiorecord.hostingradio.ru/lofi96.aacp", 0xFF5AC8FA),
            new RadioStation("chil", "Chillout Radio", "Расслабляющий вайб",
                    "https://radiorecord.hostingradio.ru/chil96.aacp", 0xFF39D98A),
            new RadioStation("chillhouse", "Chill House", "Легкий, мелодичный вайб",
                    "https://radiorecord.hostingradio.ru/chillhouse96.aacp", 0xFF4DD0E1),
            new RadioStation("ambient", "Ambient", "Атмосферный саунд",
                    "https://radiorecord.hostingradio.ru/ambient96.aacp", 0xFF7E8CE0),
            new RadioStation("record", "Record", "Танцевальный мейнстрим",
                    "https://radiorecord.hostingradio.ru/rr_main64.aacp", 0xFF2F80ED),
            new RadioStation("techno", "Techno", "Техно для тех, кто любит пожёстче",
                    "https://radiorecord.hostingradio.ru/techno96.aacp", 0xFFFF6B6B),
            new RadioStation("melodic", "Melodic Techno", "Anyma, Argy, CamelPhat",
                    "https://radiorecord.hostingradio.ru/melodic64.aacp", 0xFFB06AB3),
            new RadioStation("techouse", "Tech House", "Fisher, Dont Blink",
                    "https://radiorecord.hostingradio.ru/techouse96.aacp", 0xFFF2994A),
            new RadioStation("hbass", "Hard Bass", "Расколбас из Петербурга",
                    "https://radiorecord.hostingradio.ru/hbass96.aacp", 0xFFFF3D71),
            new RadioStation("teo", "Hardstyle", "Маршевый бас и мелодичный лид",
                    "https://radiorecord.hostingradio.ru/teo96.aacp", 0xFFFF8A3D),
            new RadioStation("tm", "Trancemission", "Armin, Above & Beyond",
                    "https://radiorecord.hostingradio.ru/tm96.aacp", 0xFF9B51E0),
            new RadioStation("trancehits", "Trance Classics", "Главные хиты trance",
                    "https://radiorecord.hostingradio.ru/trancehits96.aacp", 0xFFBB6BD9),
            new RadioStation("uplift", "Uplifting", "Атмосферный и космический trance",
                    "https://radiorecord.hostingradio.ru/uplift96.aacp", 0xFF56CCF2),
            new RadioStation("goa", "GOA / PSY", "Психоделический Goa-trance",
                    "https://radiorecord.hostingradio.ru/goa96.aacp", 0xFF27AE60),
            new RadioStation("ps", "Pirate Station", "Drum & bass: Pendulum, Chase & Status",
                    "https://radiorecord.hostingradio.ru/ps96.aacp", 0xFF2D9CDB),
            new RadioStation("liquidfunk", "Liquid Funk", "Атмосферный drum & bass",
                    "https://radiorecord.hostingradio.ru/liquidfunk96.aacp", 0xFF00B8D9),
            new RadioStation("dorozhnoe", "Дорожное радио", "Музыка в дорогу",
                    "https://dorognoe.hostingradio.ru/dorognoe", 0xFFF2994A,
                    "Дорожное радио"),
            new RadioStation("rusradio", "Русское Радио", "Русская поп-музыка",
                    "https://rusradio.hostingradio.ru/rusradio96.aacp", 0xFFEB5757,
                    "Русская Медиагруппа"),
            new RadioStation("dfm", "DFM", "Танцевальная электроника",
                    "https://dfm.hostingradio.ru/dfm96.aacp", 0xFF2D9CDB,
                    "Русская Медиагруппа"),
            new RadioStation("maximum", "Radio Maximum", "Рок и альтернатива",
                    "https://maximum.hostingradio.ru/maximum96.aacp", 0xFFFF3D71,
                    "Русская Медиагруппа"),
            new RadioStation("hitfm", "Hit FM", "Горячие хиты",
                    "https://hitfm.hostingradio.ru/hitfm96.aacp", 0xFFFF8A3D,
                    "Русская Медиагруппа"),
            new RadioStation("montecarlo", "Radio Monte Carlo", "Лаунж и электроника",
                    "https://montecarlo.hostingradio.ru/montecarlo96.aacp", 0xFF9B51E0,
                    "Radio Monte Carlo")
    );

    private RadioStations() {
    }

    private static List<RadioStation> cache;
    private static int cacheRevision = Integer.MIN_VALUE;

    /** Built-in stations followed by the player's own URLs. */
    public static List<RadioStation> all() {
        int revision = ClientPrefs.radioCustomRevision();
        if (cache != null && revision == cacheRevision) return cache;

        List<RadioStation> list = new ArrayList<>(ALL.size() + 4);
        list.addAll(ALL);
        for (RadioCustomStation custom : ClientPrefs.radioCustomStations()) {
            if (custom == null || custom.url == null || custom.url.isBlank()) continue;
            list.add(custom.toStation());
        }
        cache = Collections.unmodifiableList(list);
        cacheRevision = revision;
        return cache;
    }

    public static RadioStation byId(String id) {
        if (id != null) {
            for (RadioStation station : all()) {
                if (station.id().equalsIgnoreCase(id)) return station;
            }
        }
        return first();
    }

    public static RadioStation first() {
        return all().get(0);
    }

    public static RadioStation index(int index) {
        List<RadioStation> list = all();
        int size = list.size();
        int i = ((index % size) + size) % size;
        return list.get(i);
    }

    public static int indexOf(RadioStation station) {
        if (station == null) return 0;
        List<RadioStation> list = all();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(station.id())) return i;
        }
        return 0;
    }
}
