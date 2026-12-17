package com.coint.ui.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Single output channel for HUD notifications.
 *
 * <p>Toasts (level up, premium, quest done) can fire in the same tick — for example a quest reward
 * pushes the battle pass over the threshold. Instead of stacking on top of each other they are
 * queued and shown one after another with a short gap.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class HudToasts {
    /** Pause between two toasts so they do not blur together. */
    private static final long GAP = 160L;
    /** Hard cap: a login burst must not turn into two minutes of popups. */
    private static final int MAX_QUEUE = 4;

    private static final Deque<Entry> QUEUE = new ArrayDeque<>();
    private static long freeAt;

    private record Entry(long at, long duration, Runnable show) {}

    private HudToasts() {}

    /** Queues a toast. Ignored while a screen is open or when "do not disturb" is on. */
    public static void push(long durationMs, Runnable show) {
        if (Minecraft.getInstance().screen != null) return;
        if (!ClientPrefs.hudToasts() || ClientPrefs.hudDnd()) return;
        if (QUEUE.size() >= MAX_QUEUE) return;

        long now = System.currentTimeMillis();
        if (QUEUE.isEmpty() && now >= freeAt) {
            show.run();
            freeAt = now + durationMs + GAP;
            return;
        }
        long at = Math.max(now, freeAt);
        QUEUE.addLast(new Entry(at, durationMs, show));
        freeAt = at + durationMs + GAP;
    }

    @SubscribeEvent
    public static void onRender(RenderGuiEvent.Post event) {
        if (QUEUE.isEmpty()) return;
        if (!hudAvailable()) return;

        Entry head = QUEUE.peekFirst();
        if (head != null && System.currentTimeMillis() >= head.at()) {
            QUEUE.pollFirst();
            head.show().run();
        }
    }

    /**
     * Toasts are HUD overlays: they need a world and must not draw over full menus. The chat
     * screen is the exception - it is a small overlay, and players asked to still see popups
     * while typing.
     */
    public static boolean hudAvailable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        return mc.screen == null || mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        ClientCases.clear();
    }

    public static void clear() {
        QUEUE.clear();
        freeAt = 0L;
    }
}
