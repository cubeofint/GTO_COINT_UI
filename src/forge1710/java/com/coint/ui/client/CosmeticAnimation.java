package com.coint.ui.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

final class CosmeticAnimation {

    record Vec(float x, float y, float z) {

        static final Vec ZERO = new Vec(0, 0, 0);
        static final Vec ONE = new Vec(1, 1, 1);

        static Vec read(JsonElement data, Vec fallback) {
            if (data != null && data.isJsonObject()) data = data.getAsJsonObject()
                .get("vector");
            if (data == null || !data.isJsonArray()) return fallback;
            JsonArray values = data.getAsJsonArray();
            return new Vec(
                values.size() > 0 ? number(values.get(0), fallback.x) : fallback.x,
                values.size() > 1 ? number(values.get(1), fallback.y) : fallback.y,
                values.size() > 2 ? number(values.get(2), fallback.z) : fallback.z);
        }

        Vec add(Vec other) {
            return new Vec(x + other.x, y + other.y, z + other.z);
        }

        Vec lerp(Vec other, float t) {
            return new Vec(x + (other.x - x) * t, y + (other.y - y) * t, z + (other.z - z) * t);
        }

        Vec spline(Vec before, Vec next, Vec after, float t) {
            return new Vec(
                catmullRom(before.x, x, next.x, after.x, t),
                catmullRom(before.y, y, next.y, after.y, t),
                catmullRom(before.z, z, next.z, after.z, t));
        }
    }

    record Pose(Vec position, Vec rotation, Vec scale) {

        static final Pose REST = new Pose(Vec.ZERO, Vec.ZERO, Vec.ONE);

        Pose lerp(Pose next, float fraction) {
            return new Pose(
                position.lerp(next.position, fraction),
                rotation.lerp(next.rotation, fraction),
                scale.lerp(next.scale, fraction));
        }
    }

    record Clip(float duration, boolean loop, Map<String, Motion> bones) {

        float frame(double elapsed) {
            if (duration <= 0) return 0;
            return (float) (loop ? elapsed % duration : Math.min(duration, elapsed));
        }

        Pose pose(String bone, float frame) {
            Motion motion = bones.get(bone);
            return motion == null ? Pose.REST
                : new Pose(motion.position.at(frame), motion.rotation.at(frame), motion.scale.at(frame));
        }
    }

    private record Key(float time, Vec pre, Vec post, boolean spline) {}

    private record Track(Vec constant, List<Key> keys) {

        Vec at(float time) {
            if (keys.isEmpty()) return constant;
            Key previous = keys.get(0);
            if (time < previous.time) return previous.pre;
            for (int i = 1; i < keys.size(); i++) {
                Key next = keys.get(i);
                if (time < next.time) {
                    float t = (time - previous.time) / (next.time - previous.time);
                    if (!next.spline) return previous.post.lerp(next.pre, t);
                    Vec before = i > 1 ? keys.get(i - 2).post : previous.post;
                    Vec after = i + 1 < keys.size() ? keys.get(i + 1).pre : next.pre;
                    return previous.post.spline(before, next.pre, after, t);
                }
                previous = next;
            }
            return previous.post;
        }

        float end() {
            return keys.isEmpty() ? 0 : keys.get(keys.size() - 1).time;
        }
    }

    private record Motion(Track position, Track rotation, Track scale) {

        float end() {
            return Math.max(position.end(), Math.max(rotation.end(), scale.end()));
        }
    }

    private CosmeticAnimation() {}

    static Map<String, Clip> read(JsonObject animations) {
        Map<String, Clip> clips = new HashMap<>();
        if (animations == null) return clips;
        for (Map.Entry<String, JsonElement> entry : animations.entrySet()) {
            JsonObject clip = entry.getValue()
                .getAsJsonObject();
            JsonObject bones = clip.getAsJsonObject("bones");
            Map<String, Motion> motions = new HashMap<>();
            float end = 0;
            if (bones != null) {
                for (Map.Entry<String, JsonElement> bone : bones.entrySet()) {
                    JsonObject tracks = bone.getValue()
                        .getAsJsonObject();
                    Motion motion = new Motion(
                        track(tracks.get("position"), Vec.ZERO),
                        track(tracks.get("rotation"), Vec.ZERO),
                        track(tracks.get("scale"), Vec.ONE));
                    motions.put(bone.getKey(), motion);
                    end = Math.max(end, motion.end());
                }
            }
            float duration = number(clip.get("animation_length"), end);
            boolean loop = clip.has("loop") && clip.get("loop")
                .getAsBoolean();
            clips.put(entry.getKey(), new Clip(duration, loop, motions));
        }
        return clips;
    }

    private static Track track(JsonElement data, Vec fallback) {
        if (data == null || !data.isJsonObject()
            || data.getAsJsonObject()
                .has("vector")) {
            return new Track(Vec.read(data, fallback), List.of());
        }
        List<Key> keys = new ArrayList<>();
        for (Map.Entry<String, JsonElement> frame : data.getAsJsonObject()
            .entrySet()) {
            float time;
            try {
                time = Float.parseFloat(frame.getKey());
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (!Float.isFinite(time) || time < 0F) continue;
            JsonElement value = frame.getValue();
            Vec vector = Vec.read(value, fallback);
            Vec pre = vector;
            Vec post = vector;
            boolean spline = false;
            if (value.isJsonObject()) {
                JsonObject options = value.getAsJsonObject();
                pre = Vec.read(options.get("pre"), Vec.read(options.get("post"), vector));
                post = Vec.read(options.get("post"), pre);
                JsonElement easing = options.has("lerp_mode") ? options.get("lerp_mode") : options.get("easing");
                spline = easing != null && "catmullrom".equalsIgnoreCase(easing.getAsString());
            }
            keys.add(new Key(time, pre, post, spline));
        }
        keys.sort(Comparator.comparingDouble(Key::time));
        return new Track(fallback, keys);
    }

    static float number(JsonElement data, float fallback) {
        if (data == null || !data.isJsonPrimitive()) return fallback;
        try {
            float n = data.getAsFloat();
            return Float.isFinite(n) ? n : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static float catmullRom(float a, float b, float c, float d, float t) {
        return b + 0.5F * t * (c - a + t * (2F * a - 5F * b + 4F * c - d + t * (3F * (b - c) + d - a)));
    }
}
