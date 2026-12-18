package com.coint.ui.client.menu;

import com.coint.ui.CointUiMod;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.mc.MuiScreen;
import icyllis.modernui.view.MotionEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Input guard shared by the COINT title and pause menus.
 *
 * <p>Vanilla screens close on the mouse <b>press</b>. When the click that closes e.g. the vanilla
 * options screen lands on a COINT menu, Forge's post-event is already dispatched while the new
 * ModernUI screen is active: the UI thread receives a synthetic press + release at that position,
 * which would activate whatever happens to be under the cursor a second time. The old workaround
 * swallowed the first gesture for 250-300 ms after every return, which also ate the player's next
 * real click (especially after returning with ESC).</p>
 *
 * <p>Here the ghost gesture is armed statically from {@link ScreenEvent.Opening}, which fires
 * synchronously inside the vanilla press, and is checked when ModernUI's UI thread dispatches the
 * synthetic press. It deliberately does not depend on Fragment.onResume timing: returning to the
 * same ModernUI screen re-adds the same fragment, and the synthetic press can arrive before or
 * without a fresh resume callback. The arm covers only the synthetic press/release pair that
 * belongs to the closing click; returning via ESC never arms it, and the very next real click
 * works immediately.</p>
 *
 * <p>A short repeat-press guard still prevents two rapid real clicks from firing the same menu
 * button twice.</p>
 */
public final class MenuClickGuard {
    /** How long after a mouse-triggered return the synthetic gesture is still expected. */
    private static final long GHOST_TIMEOUT_MS = 750L;
    /** Upper bound for swallowing the rest of a ghost gesture if its release never arrives. */
    private static final long GHOST_GESTURE_MAX_MS = 1500L;
    private static final long REPEAT_CLICK_MS = 180L;

    /**
     * Wall-clock deadline until which touch events belong to the physical click that closed a
     * vanilla screen. Written on the render thread from {@link ScreenEvent.Opening}, read on
     * ModernUI's UI thread when the synthetic press/release arrives.
     */
    private static volatile long ghostArmUntil;
    /** UI-thread deadline for the remainder of a ghost gesture whose DOWN was swallowed. */
    private static volatile long ghostGestureUntil;

    private long lastTouchUpAt;
    private boolean swallowRepeatGesture;

    /**
     * Called by the client screen-opening hook after the COINT title/pause replacements ran.
     * Runs on the render thread synchronously inside the vanilla click that changed the screen,
     * after GLFW has updated its button state and before Forge posts MouseButton.Post.
     */
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        Screen prev = event.getCurrentScreen();
        if (!(next instanceof MuiScreen mui)) return;
        Fragment fragment;
        try {
            fragment = mui.getFragment();
        } catch (Throwable ignored) {
            return;
        }
        if (!(fragment instanceof TitleFragment) && !(fragment instanceof PauseFragment)) return;
        boolean fromVanilla = prev != null && !(prev instanceof MuiScreen);
        if (fromVanilla && isMouseButtonDown()) {
            ghostGestureUntil = 0L;
            ghostArmUntil = System.currentTimeMillis() + GHOST_TIMEOUT_MS;
            CointUiMod.LOGGER.debug("[MENU] armed ghost click guard after {}",
                    prev.getClass().getSimpleName());
        } else {
            ghostArmUntil = 0L;
        }
    }

    private static boolean isMouseButtonDown() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getWindow() == null) return false;
            long handle = mc.getWindow().getWindow();
            if (handle == 0L) return false;
            for (int button = GLFW.GLFW_MOUSE_BUTTON_LEFT; button <= GLFW.GLFW_MOUSE_BUTTON_MIDDLE; button++) {
                if (GLFW.glfwGetMouseButton(handle, button) == GLFW.GLFW_PRESS) return true;
            }
        } catch (Throwable ignored) {
            // no GLFW window yet
        }
        return false;
    }

    /** Call from Fragment.onResume after the menu view was re-attached. */
    public void onResume() {
        lastTouchUpAt = 0L;
        swallowRepeatGesture = false;
    }

    /** @return true when the event belongs to a swallowed ghost/repeat gesture. */
    public boolean beforeDispatch(MotionEvent event) {
        int action = event.getActionMasked();
        long now = System.currentTimeMillis();

        if (action == MotionEvent.ACTION_DOWN) {
            if (now <= ghostArmUntil) {
                ghostArmUntil = 0L;
                ghostGestureUntil = now + GHOST_GESTURE_MAX_MS;
                return true;
            }
            if (now <= ghostGestureUntil) {
                return true;
            }
            if (lastTouchUpAt > 0L && now - lastTouchUpAt < REPEAT_CLICK_MS) {
                swallowRepeatGesture = true;
                return true;
            }
            swallowRepeatGesture = false;
        } else if (now <= ghostGestureUntil) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                ghostGestureUntil = 0L;
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP && now <= ghostArmUntil) {
            // A release without its DOWN (another button was held during the ghost press).
            ghostArmUntil = 0L;
            return true;
        } else if (swallowRepeatGesture) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                swallowRepeatGesture = false;
                if (action == MotionEvent.ACTION_UP) lastTouchUpAt = now;
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP
                && lastTouchUpAt > 0L && now - lastTouchUpAt < REPEAT_CLICK_MS) {
            // Duplicate release without a fresh press (leftover from a sub-screen).
            lastTouchUpAt = now;
            return true;
        }
        return false;
    }

    /** Call right after the root view dispatched an event that was not swallowed. */
    public void afterDispatch(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            lastTouchUpAt = System.currentTimeMillis();
        }
    }
}
