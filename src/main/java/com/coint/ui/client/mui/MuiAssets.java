package com.coint.ui.client.mui;

import com.coint.ui.CointUiMod;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.mc.MuiModApi;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Central image cache and background warner for the ModernUI dashboard.
 *
 * <p>{@link ImageDrawable} decodes a PNG and uploads it to the ModernUI recording context in its
 * constructor, so every first-time load must happen on the ModernUI UI thread. Doing that lazily
 * inside the menu blocks the UI thread right when the player opens it. Instead, the dashboard
 * paths are queued when the player is already in the world and pumped one image per client tick
 * while no menu is open: the UI thread is idle then, so opening the menu finds every drawable
 * already decoded and shared.</p>
 */
public final class MuiAssets {
    private static final Map<String, ImageDrawable> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final Set<String> ENQUEUED = ConcurrentHashMap.newKeySet();
    private static final ConcurrentLinkedDeque<String> QUEUE = new ConcurrentLinkedDeque<>();

    private static volatile boolean initialized;
    private static volatile String inFlight;
    private static volatile long preloadActiveNanos;
    private static volatile int preloadTotal;
    private static volatile int preloadDone;
    private static final AtomicBoolean completionLogged = new AtomicBoolean();
    private static boolean disabled;

    private static final String[] PANEL_ASSETS = {
            "/assets/coint_ui/textures/gui/design/logo.png",
            "/assets/coint_ui/textures/gui/design/ic_profile.png",
            "/assets/coint_ui/textures/gui/design/ic_battlepass.png",
            "/assets/coint_ui/textures/gui/design/ic_archive.png",
            "/assets/coint_ui/textures/gui/design/ic_quests.png",
            "/assets/coint_ui/textures/gui/design/ic_exchange.png",
            "/assets/coint_ui/textures/gui/design/ic_wallet.png",
            "/assets/coint_ui/textures/gui/design/ic_settings.png",
            "/assets/coint_ui/textures/gui/design/gluon.png",
            "/assets/coint_ui/textures/gui/design/ic_discord.png",
            "/assets/coint_ui/textures/gui/premium_crown.png",
            // Case artwork is large (876x978); load these right after the small panel icons.
            "/assets/coint_ui/textures/gui/cases/basic.png",
            "/assets/coint_ui/textures/gui/cases/advanced.png",
            "/assets/coint_ui/textures/gui/cases/elite.png",
            "/assets/coint_ui/textures/gui/cases/legendary.png",
            "/assets/coint_ui/textures/gui/cases/prom.png",
    };

    private MuiAssets() {}

    /** Decodes and caches one classpath image. Must be called on the ModernUI UI thread. */
    public static ImageDrawable load(String path) {
        if (path == null || path.isEmpty()) return null;
        ImageDrawable cached = CACHE.get(path);
        if (cached != null) return cached;
        if (FAILED.contains(path)) return null;
        long started = System.nanoTime();
        try (InputStream in = MuiAssets.class.getResourceAsStream(path)) {
            if (in == null) {
                FAILED.add(path);
                return null;
            }
            ImageDrawable drawable = new ImageDrawable(in);
            if (drawable == null) {
                FAILED.add(path);
                return null;
            }
            CACHE.put(path, drawable);
            preloadDone++;
            return drawable;
        } catch (Throwable t) {
            FAILED.add(path);
            CointUiMod.LOGGER.warn("[MUI] cannot load image {}: {}", path, t.toString());
            return null;
        } finally {
            preloadActiveNanos += System.nanoTime() - started;
        }
    }

    /** Queues a path for background decoding; missing resources are skipped quietly. */
    public static void warm(String path) {
        if (path == null || path.isEmpty()) return;
        if (CACHE.containsKey(path) || FAILED.contains(path) || ENQUEUED.contains(path)) return;
        if (MuiAssets.class.getResource(path) == null) {
            FAILED.add(path);
            return;
        }
        if (ENQUEUED.add(path)) QUEUE.addLast(path);
    }

    /** True once the dashboard queue has been completely pumped. */
    public static boolean isIdle() {
        if (disabled) return true;
        if (!initialized) return false;
        if (inFlight != null) return false;
        if (!QUEUE.isEmpty()) return false;
        if (completionLogged.compareAndSet(false, true)) {
            CointUiMod.LOGGER.info("[MUI] dashboard images ready: {}/{} (decode {} ms)",
                    preloadDone, preloadTotal, preloadActiveNanos / 1_000_000L);
        }
        return true;
    }

    /** Called from the client tick while the player is in the world and no screen is open. */
    public static void pump(Minecraft mc) {
        if (disabled || mc == null) return;
        if (!initialized) {
            preloadDashboard();
            return;
        }
        if (inFlight != null) return;
        // The ModernUI UI thread may not be initialized yet during very early client startup.
        if (icyllis.modernui.core.Core.getUiHandlerAsync() == null
                || icyllis.modernui.core.Core.peekUiRecordingContext() == null) return;

        String path;
        while (true) {
            path = QUEUE.pollFirst();
            if (path == null) return;
            if (!CACHE.containsKey(path) && !FAILED.contains(path)) break;
        }
        final String target = path;
        inFlight = target;
        try {
            MuiModApi.postToUiThread(() -> {
                try {
                    load(target);
                } finally {
                    if (target.equals(inFlight)) inFlight = null;
                }
            });
        } catch (Throwable t) {
            if (target.equals(inFlight)) inFlight = null;
            disabled = true;
            CointUiMod.LOGGER.warn("[MUI] asset preload disabled: {}", t.toString());
        }
    }

    private static void preloadDashboard() {
        initialized = true;
        List<String> paths = new ArrayList<>();
        for (String path : PANEL_ASSETS) paths.add(path);

        // Every registered cosmetic item has a 256x256 card in the same jar.
        try {
            for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
                if (!"coint_cosmetics".equals(id.getNamespace())) continue;
                paths.add("/assets/coint_cosmetics/textures/gui/cards/" + id.getPath() + ".png");
            }
        } catch (Throwable ignored) {
            // Registry not ready yet: cards are still loaded lazily on first use.
        }

        for (String path : paths) warm(path);
        preloadTotal = paths.size();
        CointUiMod.LOGGER.debug("[MUI] queued {} dashboard image(s) for warmup", preloadTotal);
    }
}
