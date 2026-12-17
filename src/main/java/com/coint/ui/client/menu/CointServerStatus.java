package com.coint.ui.client.menu;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.CointCoreBridge;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;

import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Status checks use the same direct/relay routes as CointCoreGTO's lobby login hook. */
public final class CointServerStatus {
    private static final ExecutorService PINGS = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "COINT-HubPing");
        thread.setDaemon(true);
        return thread;
    });

    // The client thread owns requests and navigation. ModernUI reads one immutable snapshot.
    record State(HubPing ping, boolean checking, long nextPing, HubPing.Reactor construction) {
        String countText() {
            if (ping == null) return checking ? "…" : "— / —";
            if (ping.online() < 0) return "—";
            return ping.max() > 0 ? ping.online() + " / " + ping.max() : Integer.toString(ping.online());
        }

        int retrySeconds() {
            return (int) Math.max(1L, (nextPing - System.currentTimeMillis() + 999L) / 1000L);
        }
    }

    private static volatile State state = new State(null, true, 0, null);
    private static String lastDirect, lastRelay;
    private static boolean inFlight;
    private static Screen pendingPlay;
    private static long lastReply;

    private CointServerStatus() {}

    static State state() {
        return state;
    }

    public static String primaryAddress() {
        String hub = CointCoreBridge.hub();
        if (!hub.isBlank()) return hub;
        // Older packs could put the lobby in the edition-specific field.
        if (com.coint.ui.client.ClientEdition.expert()) {
            String expert = CointCoreBridge.expert();
            if (!expert.isBlank()) return expert;
        }
        return CointCoreBridge.normal();
    }

    public static String mirrorAddress() {
        return CointCoreBridge.mirror();
    }

    public static boolean primaryAvailable() {
        return ServerAddress.isValidAddress(primaryAddress());
    }

    public static boolean mirrorAvailable() {
        return ServerAddress.isValidAddress(mirrorAddress());
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null || mc.screen == null || mc.screen != CointTitleHook.currentTitle()) {
            pendingPlay = null;
            return;
        }
        if (!inFlight && System.currentTimeMillis() >= state.nextPing()) refresh(mc);
    }

    static void retryNow() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen == CointTitleHook.currentTitle() && !inFlight) refresh(mc);
        });
    }

    static void play(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        if (parent == null || mc.screen != parent || mc.level != null || pendingPlay != null) return;
        if (state.ping() != null && !inFlight && System.currentTimeMillis() - lastReply < 5_000L) {
            connect(state.ping().mirror(), parent);
            return;
        }
        pendingPlay = parent;
        if (!inFlight) refresh(mc);
    }

    private static void refresh(Minecraft mc) {
        String direct = primaryAddress();
        String relay = mirrorAddress();
        inFlight = true;
        boolean sameHub = direct.equals(lastDirect) && relay.equals(lastRelay);
        lastDirect = direct;
        lastRelay = relay;
        state = new State(sameHub ? state.ping() : null, true, 0, sameHub ? state.construction() : null);
        var first = probe(direct, false);
        var second = direct.equalsIgnoreCase(relay) ? CompletableFuture.<HubPing>completedFuture(null)
                : probe(relay, true);
        HubPing.select(first, second).whenComplete((reply, error) -> mc.execute(() -> {
            inFlight = false;
            lastReply = System.currentTimeMillis();
            var construction = HubPing.Reactor.forMenu(reply == null ? null : reply.reactor(), state.construction());
            state = new State(reply, false, lastReply + (reply == null ? 10_000L : 30_000L), construction);
            Screen parent = pendingPlay;
            pendingPlay = null;
            if (parent != null && mc.screen == parent && mc.level == null) {
                // Some proxies allow login but disable status. Still allow one normal login.
                connect(reply == null ? !primaryAvailable() : reply.mirror(), parent);
            }
        }));
    }

    private static CompletableFuture<HubPing> probe(String address, boolean mirror) {
        if (!ServerAddress.isValidAddress(address)) return CompletableFuture.completedFuture(null);
        return CompletableFuture.supplyAsync(() -> {
            ServerAddress target = ServerAddress.parseString(address);
            try (Socket socket = new Socket()) {
                var resolved = ServerNameResolver.DEFAULT.resolveAddress(target);
                if (resolved.isEmpty()) return null;
                var endpoint = resolved.get().asInetSocketAddress();
                int protocol = SharedConstants.getCurrentVersion().getProtocolVersion();
                // DNS/SRV and the first load of Minecraft's resolver are not network latency.
                long start = System.nanoTime();
                socket.connect(endpoint, 2_500);
                socket.setSoTimeout(2_500);
                return HubPing.request(socket, target.getHost(), target.getPort(), protocol, mirror, start);
            } catch (IOException | RuntimeException ex) {
                CointUiMod.LOGGER.debug("[MENU] {} hub ping failed: {}",
                        mirror ? "relay" : "direct", ex.toString());
                return null;
            }
        }, PINGS).completeOnTimeout(null, 4, java.util.concurrent.TimeUnit.SECONDS);
    }

    /** Keep this exact signature: CointUiHubEntryMixin attaches the hub travel marker here. */
    public static void connect(boolean mirror, Screen parent) {
        String address = mirror ? mirrorAddress() : primaryAddress();
        if (!ServerAddress.isValidAddress(address)) return;
        ServerData data = new ServerData("COINT GTO Hub", address, false);
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(address), data, false));
    }
}
