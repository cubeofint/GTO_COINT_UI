package com.coint.economy.trade;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Live placement of the trading machine's external board.
 *
 * <p>Tuned in game with {@code /coint econ exchange debugboard ...}; stored in
 * {@code config/coint_ui/trade_board.json} so values survive restarts. Distances are in
 * blocks; {@code right}/{@code front} are measured from the controller cell centre along the
 * structure's right vector / front normal, {@code up} is added to the block centre height.</p>
 */
public final class TradeBoardGizmo {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data = new Data();
    private static boolean loaded;

    public static final class Data {
        /** Horizontal distance from the controller cell centre along the viewer-right vector. */
        public volatile float right = 0.845F;
        /** Distance along the front normal from the controller cell centre to the board plane. */
        public volatile float front = 0.458F;
        /** Vertical offset from the controller cell centre (blocks). */
        public volatile float up = 0.010F;
        /** Board width in blocks. */
        public volatile float width = 1.050F;
        /** Board height in blocks. */
        public volatile float height = 2.330F;
    }

    private TradeBoardGizmo() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui/trade_board.json");
    }

    public static synchronized Data get() {
        if (!loaded) {
            loaded = true;
            try {
                Path path = file();
                if (Files.exists(path)) {
                    Data read = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), Data.class);
                    if (read != null) {
                        Data merged = new Data();
                        merged.right = read.right;
                        merged.front = read.front;
                        merged.up = read.up;
                        merged.width = read.width;
                        merged.height = read.height;
                        data = merged;
                    }
                }
            } catch (Throwable ignored) {
                // keep defaults
            }
        }
        return data;
    }

    public static synchronized void save() {
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            // ignore
        }
    }

    public static synchronized void reset() {
        get();
        data.right = 0.845F;
        data.front = 0.458F;
        data.up = 0.010F;
        data.width = 1.050F;
        data.height = 2.330F;
        save();
    }

    public static String describe() {
        Data d = get();
        return String.format(java.util.Locale.ROOT,
                "[TRADEBOARD] right=%.4f front=%.4f up=%.4f width=%.4f height=%.4f",
                d.right, d.front, d.up, d.width, d.height);
    }
}
