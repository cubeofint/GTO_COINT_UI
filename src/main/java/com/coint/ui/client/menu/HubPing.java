package com.coint.ui.client.menu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Both addresses lead to the same lobby. Never sum their player counts. */
record HubPing(boolean mirror, long millis, int online, int max, boolean network, Reactor reactor) {
    private static final Pattern TOTAL = Pattern.compile("coint:gto:1:([0-9]{1,7}):([0-9]{1,7})");
    private static final Pattern REACTOR = Pattern.compile(
            "coint:reactor:1:([0-9]{1,5}):(collecting|paused|waiting|live):(demo|full)");

    private static final Pattern BUILD = Pattern.compile(
            "coint:reactor:2:([0-9a-f]{1,8}):(building|paused|waiting|live|removing):(demo|full):([A-Za-z0-9_-]{1,4096})");

    record Reactor(int basisPoints, String state, boolean demo, ReactorBlueprint.Build build) {
        Reactor(int paid, String state, boolean demo) { this(paid, state, demo, null); }

        // A material receipt says nothing about installed blocks. Never infer a live core from it.
        static Reactor forMenu(Reactor current, Reactor last) {
            if (current != null) return current.build != null ? current : null;
            return last != null && last.build != null && last.basisPoints < 10000 ? last : null;
        }
    }

    HubPing(boolean mirror, long millis, int online, int max, boolean network) {
        this(mirror, millis, online, max, network, null);
    }

    private static Reactor readReactor(JsonObject description) {
        var extra = description.get("extra");
        if (extra == null || !extra.isJsonArray()) return null;
        Reactor materials = null;
        for (var child : extra.getAsJsonArray()) {
            if (!child.isJsonObject()) continue;
            var value = child.getAsJsonObject().get("insertion");
            if (value == null || !value.isJsonPrimitive()) continue;
            String marker = value.getAsString();
            var construction = BUILD.matcher(marker);
            if (construction.matches()) {
                var build = ReactorBlueprint.decode(construction.group(1), construction.group(4));
                if (build == null) continue;
                String state = construction.group(2);
                int progress = build.basisPoints();
                if (progress < 10000 && ("live".equals(state) || "waiting".equals(state))) continue;
                return new Reactor(progress, state, "demo".equals(construction.group(3)), build);
            }
            var match = REACTOR.matcher(marker);
            if (!match.matches()) continue;
            int paid = Integer.parseInt(match.group(1));
            String state = match.group(2);
            if (paid > 10000 || (paid < 10000 && ("live".equals(state) || "waiting".equals(state)))) continue;
            materials = new Reactor(paid, state, "demo".equals(match.group(3)));
        }
        return materials;
    }

    static final long CHECKING = -1L, NO_REPLY = 0L;

    // Real RTTs are rounded up to 1 ms. A blocked status probe need not mean login is blocked.
    static long latency(CompletableFuture<HubPing> probe) {
        if (probe == null || !probe.isDone()) return CHECKING;
        HubPing reply = probe.isCompletedExceptionally() ? null : probe.getNow(null);
        return reply == null ? NO_REPLY : reply.millis();
    }

    // Prefer the direct route, but don't wait out a dead primary once the relay has replied.
    // Probe failures complete normally with null.
    static CompletableFuture<HubPing> select(CompletableFuture<HubPing> direct,
                                             CompletableFuture<HubPing> relay) {
        var preferred = direct.thenCompose(first ->
                first == null ? relay : CompletableFuture.completedFuture(first));
        var backup = relay.thenCompose(second -> second == null ? direct
                : direct.copy().completeOnTimeout(second, 200, TimeUnit.MILLISECONDS)
                        .thenApply(first -> first == null ? second : first));
        return preferred.applyToEither(backup, result -> result);
    }

    static HubPing parse(String json, boolean mirror, long millis) throws IOException {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (!root.has("description") && !root.has("players") && !root.has("version")) {
            throw new IOException("missing status fields");
        }
        // Hub adds the TAB totals as a non-visible style field. Older hubs and proxies
        // without this extension still answer with their own vanilla players object.
        var description = root.get("description");
        if (description != null && description.isJsonObject()) {
            var insertion = description.getAsJsonObject().get("insertion");
            if (insertion != null && insertion.isJsonPrimitive()) {
                var match = TOTAL.matcher(insertion.getAsString());
                if (match.matches() && Integer.parseInt(match.group(2)) > 0) {
                    return new HubPing(mirror, millis, Integer.parseInt(match.group(1)),
                            Integer.parseInt(match.group(2)), true, readReactor(description.getAsJsonObject()));
                }
            }
        }
        var players = root.get("players");
        JsonObject local = players != null && players.isJsonObject() ? players.getAsJsonObject() : null;
        return new HubPing(mirror, millis, count(local, "online"), count(local, "max"), false);
    }

    private static int count(JsonObject players, String key) {
        if (players == null || !players.has(key) || !players.get(key).isJsonPrimitive()) return -1;
        try {
            return Math.max(-1, Integer.parseInt(players.get(key).getAsString()));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    // Raw Minecraft status JSON retains the hub marker even when the vanilla pinger
    // normalises the response. No login, Forge negotiation or user credentials here.
    static HubPing request(Socket socket, String host, int port, int protocol,
                           boolean mirror, long start) throws IOException {
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        DataInputStream in = new DataInputStream(socket.getInputStream());

        byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
        byte[] handshake = new byte[1 + varIntSize(protocol) + varIntSize(hostBytes.length)
                + hostBytes.length + 2 + 1];
        int i = 0;
        handshake[i++] = 0x00;                       // packet id
        i = writeVarInt(handshake, i, protocol);
        i = writeVarInt(handshake, i, hostBytes.length);
        System.arraycopy(hostBytes, 0, handshake, i, hostBytes.length);
        i += hostBytes.length;
        handshake[i++] = (byte) (port >> 8);
        handshake[i++] = (byte) port;
        handshake[i++] = 0x01;                       // next state: status

        writeVarInt(out, handshake.length);
        out.write(handshake);
        out.writeByte(0x01);
        out.writeByte(0x00);                         // status request
        out.flush();

        int length = readVarInt(in);
        if (length <= 0 || length > 2_000_000) throw new IOException("bad length");
        byte[] payload = new byte[length];
        in.readFully(payload);
        int[] cursor = {0};
        if (readVarInt(payload, cursor) != 0) throw new IOException("not a status reply");
        int jsonLength = readVarInt(payload, cursor);
        if (jsonLength < 0 || jsonLength > payload.length - cursor[0]) {
            throw new IOException("bad json length");
        }
        String json = new String(payload, cursor[0], jsonLength, StandardCharsets.UTF_8);
        return parse(json, mirror, Math.max(1L, (System.nanoTime() - start) / 1_000_000L));
    }

    /* ------------------------------------------------------------------ varints */

    private static int varIntSize(int value) {
        int size = 1;
        while ((value & ~0x7F) != 0) {
            value >>>= 7;
            size++;
        }
        return size;
    }

    private static int writeVarInt(byte[] buffer, int offset, int value) {
        while ((value & ~0x7F) != 0) {
            buffer[offset++] = (byte) ((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        buffer[offset++] = (byte) value;
        return offset;
    }

    private static void writeVarInt(DataOutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    private static int readVarInt(DataInputStream in) throws IOException {
        int value = 0;
        int shift = 0;
        while (true) {
            byte b = in.readByte();
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
            shift += 7;
            if (shift >= 35) throw new IOException("varint too big");
        }
    }

    private static int readVarInt(byte[] data, int[] cursor) throws IOException {
        int value = 0;
        int shift = 0;
        while (true) {
            if (shift >= 35 || cursor[0] >= data.length) throw new IOException("bad varint");
            byte b = data[cursor[0]++];
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
            shift += 7;
        }
    }
}
