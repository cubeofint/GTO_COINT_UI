package com.coint.ui.client.menu;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class HubPingTest {
    private static final String STATUS = """
            {"description":{"text":"GTO","insertion":"coint:gto:1:32:165"},"players":{"online":2,"max":50}}
            """;
    private static final HubPing DIRECT = new HubPing(false, 40, 32, 165, true);
    private static final HubPing RELAY = new HubPing(true, 60, 32, 165, true);

    @Test void routePickerKeepsBothMeasurementsEvenAfterStatusHasChosen() {
        var direct = CompletableFuture.completedFuture(DIRECT);
        var mirror = new CompletableFuture<HubPing>();
        assertEquals(DIRECT, HubPing.select(direct, mirror).join());
        assertEquals(HubPing.CHECKING, HubPing.latency(mirror));
        mirror.complete(RELAY);
        assertEquals(RELAY.millis(), HubPing.latency(mirror));
        assertEquals(DIRECT.millis(), HubPing.latency(direct));
        assertEquals(HubPing.NO_REPLY, HubPing.latency(CompletableFuture.completedFuture(null)));
        assertEquals(HubPing.NO_REPLY, HubPing.latency(CompletableFuture.failedFuture(new IOException())));
    }

    @Test void optionalReactorMarkerSurvivesRichMotd() throws IOException {
        String response = STATUS.replace("\"text\":\"GTO\"", """
                "text":"GTO","extra":["caption",null,{"text":"", "insertion":"coint:reactor:1:6450:collecting:full"}]
                """);
        var ping = HubPing.parse(response, false, 40);
        assertEquals(new HubPing.Reactor(6450, "collecting", false), ping.reactor());
        assertEquals(new HubPing.Reactor(10000, "waiting", true), HubPing.parse(
                response.replace("6450:collecting:full", "10000:waiting:demo"), true, 30).reactor());
        for (String invalid : new String[]{"10001:collecting", "42:live", "3:unknown", "-1:paused"}) {
            assertEquals(DIRECT, HubPing.parse(response.replace("6450:collecting", invalid), false, 40));
        }
        assertEquals(DIRECT, HubPing.parse(STATUS, false, 40));
    }

    @Test void preferDirectWithoutAddingTheSameHubTwice() {
        var route = HubPing.select(CompletableFuture.completedFuture(DIRECT),
                CompletableFuture.completedFuture(RELAY));
        assertEquals(DIRECT, route.join());
        assertEquals("32 / 165", new CointServerStatus.State(route.join(), false, 0, null).countText());
    }

    @Test void fallbackWhenPrimaryFailsOrStalls() throws Exception {
        var relay = CompletableFuture.completedFuture(RELAY);
        assertEquals(RELAY, HubPing.select(CompletableFuture.completedFuture(null), relay).join());
        var primary = new CompletableFuture<HubPing>();
        var chosen = HubPing.select(primary, relay);
        assertEquals(RELAY, chosen.get(2, TimeUnit.SECONDS));
        primary.complete(DIRECT);
        assertEquals(RELAY, chosen.join());
    }

    @Test void lateReplyAndTwoFailures() {
        var relay = new CompletableFuture<HubPing>();
        var primary = new CompletableFuture<HubPing>();
        var chosen = HubPing.select(primary, relay);
        relay.complete(null);
        assertFalse(chosen.isDone());
        primary.complete(DIRECT);
        assertEquals(DIRECT, chosen.join());
        assertNull(HubPing.select(relay, relay).join());
    }

    @Test void directWinsWhenBothRespondPromptly() {
        var direct = new CompletableFuture<HubPing>();
        var chosen = HubPing.select(direct, CompletableFuture.completedFuture(RELAY));
        direct.complete(DIRECT);
        assertEquals(DIRECT, chosen.join());
    }

    @Test void oldHubOrInvalidMarkerNeverClaimsNetworkTotals() throws IOException {
        for (String marker : new String[]{"", "coint:gto:1:2:0", "coint:gto:1:-1:50", "coint:gto:1:9999999999:50"}) {
            assertEquals(new HubPing(true, 20, 2, 50, false),
                    HubPing.parse(STATUS.replace("coint:gto:1:32:165", marker), true, 20));
        }
        assertEquals(new HubPing(false, 35, -1, -1, false),
                HubPing.parse("{\"description\":\"Hub\"}", false, 35));
        assertThrows(IOException.class, () -> HubPing.parse("{}", true, 10));
    }

    @Test void readFramedMinecraftStatus() throws Exception {
        var bytes = STATUS.getBytes(StandardCharsets.UTF_8);
        var packet = new ByteArrayOutputStream();
        assertTrue(bytes.length + 2 < 128);
        packet.write(bytes.length + 2);
        packet.write(0);
        packet.write(bytes.length);
        packet.write(bytes);
        var sent = new ByteArrayOutputStream();
        try (var socket = new Socket() {
            @Override public ByteArrayOutputStream getOutputStream() { return sent; }
            @Override public ByteArrayInputStream getInputStream() {
                return new ByteArrayInputStream(packet.toByteArray());
            }
        }) {
            var response = HubPing.request(socket, "localhost", 25565, 763, true, System.nanoTime());
            assertTrue(response.network());
            assertEquals(32, response.online());
            assertEquals(165, response.max());
            assertTrue(response.mirror());
            var request = sent.toByteArray();
            assertEquals(1, request[request.length - 3]); // STATUS
            assertEquals(1, request[request.length - 2]); // packet length
            assertEquals(0, request[request.length - 1]); // request id
        }
    }
}
