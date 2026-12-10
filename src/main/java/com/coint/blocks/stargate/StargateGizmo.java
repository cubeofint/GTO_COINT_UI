package com.coint.blocks.stargate;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Live placement of the gate model: scale, offset (blocks) and rotation.
 *
 * <p>Tuned in game with {@code /coint stargate gizmo ...}; stored in
 * {@code config/coint_ui/stargate_model.json} so the values survive restarts.</p>
 */
public final class StargateGizmo {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data = new Data();
    private static boolean loaded;

    public static final class Data {
        public float scale = 0.95F;
        public float offsetX = 0.0F;
        public float offsetY = 0.0F;
        public float offsetZ = 0.0F;
        public float yaw = 270.0F;
        public float pitch = 180.0F;
        /** Model-space Y of the ring top, in 1/16 block units. */
        public float ringTopUnits = 109.0F;
    }

    private StargateGizmo() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui/stargate_model.json");
    }

    public static synchronized Data get() {
        if (!loaded) {
            loaded = true;
            try {
                Path path = file();
                if (Files.exists(path)) {
                    Data read = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), Data.class);
                    if (read != null) data = read;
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

    public static synchronized void reload() {
        loaded = false;
        get();
    }
}
