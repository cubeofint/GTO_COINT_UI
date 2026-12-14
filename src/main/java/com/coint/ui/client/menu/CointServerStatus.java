package com.coint.ui.client.menu;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Live status for the COINT GTO server pair and one-click connect.
 *
 * <p>Vanilla's {@link net.minecraft.client.multiplayer.ServerStatusPinger} returns
 * {@code players.online = 0} on this pack's proxy even when the status JSON contains the real
 * count, so the menu uses a minimal raw Minecraft status ping instead: handshake, status request,
 * parse JSON. It runs on its own thread and never blocks the client.</p>
 */
public final class CointServerStatus {
    /** Addresses come from CointCoreGTO; COINT UI stores no IPs itself. */
    public static String primaryAddress() {
        String normal = com.coint.ui.client.CointCoreBridge.normal();
        if (com.coint.ui.client.Edition.expert()) {
            String expert = com.coint.ui.client.CointCoreBridge.expert();
            if (!expert.isBlank()) return expert;
        }
        return normal;
    }

    public static String mirrorAddress() {
        return com.coint.ui.client.CointCoreBridge.mirror();
    }

    public static boolean primaryAvailable() {
        return !primaryAddress().isBlank();
    }

    public static boolean mirrorAvailable() {
        return !mirrorAddress().isBlank();
    }

    private static ServerData primaryData() {
        return new ServerData("COINT GTO", primaryAddress(), false);
    }

    private static ServerData mirrorData() {
        return new ServerData("COINT GTO · ZERKALO", mirrorAddress(), false);
    }


    private static volatile int online = -1;
    private static volatile int max = -1;
    private static volatile long pingMs;
    private static volatile boolean known;
    private static volatile List<String> names = List.of();
    private static volatile boolean inFlight;
    private static volatile boolean attempted;
    private static long nextPing;

    private CointServerStatus() {}

    /** Called from the client tick: refresh the status at most every 30 seconds. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null || mc.screen instanceof ConnectScreen) return;
        String address = primaryAddress();
        if (address.isBlank()) {
            known = false;
            attempted = false;
            online = -1;
            max = -1;
            return;
        }
        long now = System.currentTimeMillis();
        if (inFlight || now < nextPing) return;
        nextPing = now + 30_000L;
        inFlight = true;
        attempted = true;
        Thread thread = new Thread(() -> pingPrimary(address), "COINT-ServerPing");
        thread.setDaemon(true);
        thread.start();
    }

    private static void pingPrimary(String address) {
        try {
            ServerAddress target = ServerAddress.parseString(address);
            String host = target.getHost();
            int port = target.getPort();
            long start = System.nanoTime();
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 5000);
                socket.setSoTimeout(5000);
                DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                DataInputStream in = new DataInputStream(socket.getInputStream());

                byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
                int protocol = SharedConstants.getCurrentVersion().getProtocolVersion();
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
                if (length <= 0 || length > 2_000_000) throw new IllegalStateException("bad length");
                byte[] payload = new byte[length];
                in.readFully(payload);
                int[] cursor = {0};
                readVarInt(payload, cursor);                 // packet id
                int jsonLength = readVarInt(payload, cursor);
                if (jsonLength < 0 || cursor[0] + jsonLength > payload.length) {
                    throw new IllegalStateException("bad json length");
                }
                String json = new String(payload, cursor[0], jsonLength, StandardCharsets.UTF_8);
                pingMs = Math.max(1L, (System.nanoTime() - start) / 1_000_000L);

                JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                JsonObject players = root.has("players") ? root.getAsJsonObject("players") : null;
                if (players != null) {
                    online = players.has("online") ? players.get("online").getAsInt() : 0;
                    max = players.has("max") ? players.get("max").getAsInt() : 0;
                    List<String> list = new ArrayList<>();
                    if (players.has("sample") && players.get("sample").isJsonArray()) {
                        JsonArray sample = players.getAsJsonArray("sample");
                        for (var entry : sample) {
                            if (entry.isJsonObject()) {
                                JsonObject o = entry.getAsJsonObject();
                                if (o.has("name")) list.add(o.get("name").getAsString());
                            }
                            if (list.size() >= 7) break;
                        }
                    }
                    names = list;
                    known = true;
                }
            }
        } catch (Throwable t) {
            known = false;
            online = -1;
            max = -1;
            names = List.of();
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] server ping failed: {}", t.toString());
        } finally {
            inFlight = false;
        }
    }

    public static int online() {
        return online;
    }

    public static int max() {
        return max;
    }

    public static boolean onlineKnown() {
        return known && online >= 0;
    }

    public static long ping() {
        return pingMs;
    }

    public static List<String> sampleNames() {
        return names;
    }

    /** True once the first status request has been sent, success or not. */
    public static boolean attempted() {
        return attempted;
    }

    /** Seconds until the next automatic status request; 0 while a request is in flight. */
    public static int retrySeconds() {
        if (inFlight) return 0;
        long left = nextPing - System.currentTimeMillis();
        return (int) Math.max(1L, (left + 999L) / 1000L);
    }

    /** Forces an immediate status request (click on the online card chip). */
    public static void retryNow() {
        if (inFlight) return;
        nextPing = 0L;
        tick();
    }

    public static String countText() {
        if (known) return Math.max(0, online) + " / " + Math.max(0, max);
        if (attempted) return "— / —";
        return "…";
    }

    public static String onlineText() {
        return countText();
    }

    public static String mirrorText() {
        return "";
    }

    public static void connect(boolean mirror, Screen parent) {
        String addressText = mirror ? mirrorAddress() : primaryAddress();
        if (addressText.isBlank()) return;
        ServerData data = mirror ? mirrorData() : primaryData();
        ServerAddress address = ServerAddress.parseString(data.ip);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> ConnectScreen.startConnecting(parent, mc, address, data, false));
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

    private static void writeVarInt(DataOutputStream out, int value) throws java.io.IOException {
        while ((value & ~0x7F) != 0) {
            out.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    private static int readVarInt(DataInputStream in) throws java.io.IOException {
        int value = 0;
        int shift = 0;
        while (true) {
            byte b = in.readByte();
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
            shift += 7;
            if (shift > 35) throw new java.io.IOException("varint too big");
        }
    }

    private static int readVarInt(byte[] data, int[] cursor) {
        int value = 0;
        int shift = 0;
        while (true) {
            byte b = data[cursor[0]++];
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
            shift += 7;
        }
    }
}
