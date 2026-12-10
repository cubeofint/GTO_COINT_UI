package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.ScreenEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;

/**
 * COINT-styled replacement for the vanilla world/server loading screens.
 *
 * <p>World and receiving screens are replaced by <b>subclasses</b> of the vanilla classes, not by
 * a generic shell: {@code Minecraft} does {@code instanceof ReceivingLevelScreen} when the level
 * arrives and calls {@code onLevelLoaded()} on it. A foreign screen would be skipped and the
 * loading screen would stay forever. Subclasses inherit that lifecycle and only override
 * {@code render}.</p>
 *
 * <p>{@link ConnectScreen} has no level-completion check, so a thin shell with its own cancel
 * button is enough there.</p>
 */
public final class CointWorldLoading {
    private CointWorldLoading() {}

    public static void onOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (!(next instanceof LevelLoadingScreen) && !(next instanceof ReceivingLevelScreen)
                && !(next instanceof ConnectScreen) && !(next instanceof ProgressScreen)
                && !(next instanceof DisconnectedScreen)) {
            return;
        }
        if (!ClientPrefs.customLoading()) return;
        CointSplash.install();
        if (!CointSplash.available()) return;   // let vanilla draw rather than show a black screen

        if (next instanceof LevelLoadingScreen level) {
            StoringChunkProgressListener listener = listenerOf(level);
            if (listener != null) event.setNewScreen(new CointLevelScreen(listener));
        } else if (next instanceof ReceivingLevelScreen) {
            event.setNewScreen(new CointReceivingScreen());
        } else if (next instanceof ProgressScreen progress) {
            event.setNewScreen(new CointProgressScreen(progress));
        } else if (next instanceof DisconnectedScreen disconnected) {
            event.setNewScreen(new CointDisconnectedScreen(disconnected));
        } else {
            event.setNewScreen(new CointConnectScreen((ConnectScreen) next));
        }
    }

    /* ------------------------------------------------------------- subclasses */

    private static final class CointLevelScreen extends LevelLoadingScreen {
        private CointLevelScreen(StoringChunkProgressListener listener) {
            super(listener);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int pct = Mth.clamp(progressPercent(this), 0, 100);
            CointSplash.render(g, g.guiWidth(), g.guiHeight(), pct / 100F, 1F,
                    Util.getMillis(), pct + "%");
        }
    }

    private static final class CointReceivingScreen extends ReceivingLevelScreen {
        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            CointSplash.render(g, g.guiWidth(), g.guiHeight(), -1F, 1F, Util.getMillis(),
                    Component.translatable("multiplayer.downloadingTerrain").getString());
        }
    }

    /** Generic vanilla progress screen: "Joining world..." etc. */
    private static final class CointProgressScreen extends Screen {
        private final ProgressScreen original;

        private CointProgressScreen(ProgressScreen original) {
            super(Component.empty());
            this.original = original;
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            String text = screenTitle(original);
            if (text.isBlank()) text = Component.translatable("connect.joining").getString();
            CointSplash.render(g, g.guiWidth(), g.guiHeight(), -1F, 1F, Util.getMillis(), text);
        }

        @Override
        public void tick() {
            try {
                original.tick();
            } catch (Throwable ignored) {
                // never let the vanilla screen break the shell
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }
    }

    /** ConnectScreen has no level-complete callback; the vanilla instance keeps ticking. */
    private static final class CointConnectScreen extends Screen {
        private final ConnectScreen original;
        private boolean cancelHover;
        private int bx;
        private int by;
        private static final int BW = 240;
        private static final int BH = 30;

        private CointConnectScreen(ConnectScreen original) {
            super(Component.empty());
            this.original = original;
        }

        @Override
        protected void init() {
            try {
                original.init(minecraft, width, height);
            } catch (Throwable ignored) {
                // the status field is set in the constructor, tick/render still work
            }
            super.init();
            bx = (width - BW) / 2;
            by = height - 62;
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            CointSplash.render(g, g.guiWidth(), g.guiHeight(), -1F, 1F, Util.getMillis(),
                    connectStatus(original));
            drawStyledButton(g, bx, by, BW, BH,
                    Component.translatable("gui.cancel").getString(), cancelHover);
        }

        @Override
        public void renderBackground(GuiGraphics g) {
            // the COINT splash already painted an opaque backdrop
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            cancelHover = inside(mouseX, mouseY, bx, by, BW, BH);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0 && inside(mouseX, mouseY, bx, by, BW, BH)) {
                close();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void onClose() {
            close();
        }

        private void close() {
            try {
                original.onClose();
            } catch (Throwable ignored) {
                minecraft.setScreen(null);
            }
        }

        @Override
        public void tick() {
            try {
                original.tick();
            } catch (Throwable ignored) {
                // never let the vanilla screen break the shell
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return true;
        }
    }

    /** Disconnect/error screen: COINT backdrop, vanilla title/reason, one styled button. */
    private static final class CointDisconnectedScreen extends Screen {
        private final DisconnectedScreen original;
        private boolean hover;
        private int bx;
        private int by;
        private static final int BW = 240;
        private static final int BH = 30;

        private CointDisconnectedScreen(DisconnectedScreen original) {
            super(Component.empty());
            this.original = original;
        }

        @Override
        protected void init() {
            try {
                original.init(minecraft, width, height);
            } catch (Throwable ignored) {
                // parent/title fields are set in the constructor
            }
            super.init();
            bx = (width - BW) / 2;
            by = Math.round(height * 0.76F);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            String title = screenTitle(original);
            if (title.isBlank()) title = Component.translatable("disconnect.lost").getString();
            String reason = disconnectText(original, 0);
            String details = disconnectText(original, 1);
            CointSplash.renderError(g, g.guiWidth(), g.guiHeight(), title, reason, details,
                    Util.getMillis());
            Screen parent = disconnectParent(original);
            String label = Component.translatable(parent != null ? "gui.toMenu" : "gui.toTitle")
                    .getString();
            drawStyledButton(g, bx, by, BW, BH, label, hover);
        }

        @Override
        public void renderBackground(GuiGraphics g) {
            // the COINT splash already painted an opaque backdrop
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            hover = inside(mouseX, mouseY, bx, by, BW, BH);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0 && inside(mouseX, mouseY, bx, by, BW, BH)) {
                back();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void onClose() {
            back();
        }

        private void back() {
            Screen parent = disconnectParent(original);
            minecraft.setScreen(parent != null ? parent : new TitleScreen());
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return true;
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static void drawStyledButton(GuiGraphics g, int x, int y, int w, int h,
                                         String label, boolean hover) {
        g.fillGradient(x, y, x + w, y + h,
                hover ? 0xFF1F6BFF : 0xFF175CFF, 0xFF0A3E96);
        g.fill(x, y, x + w, y + 1, 0xFF4C93FF);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF0B2F6E);
        g.fill(x, y, x + 1, y + h, 0xFF3579E8);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF0B2F6E);
        g.drawCenteredString(Minecraft.getInstance().font, Component.literal(label),
                x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    /* --------------------------------------------------------------- helpers */

    private static StoringChunkProgressListener listenerOf(LevelLoadingScreen screen) {
        try {
            for (Field field : LevelLoadingScreen.class.getDeclaredFields()) {
                if (!StoringChunkProgressListener.class.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                Object value = field.get(screen);
                if (value instanceof StoringChunkProgressListener listener) return listener;
            }
        } catch (Throwable ignored) {
            // no reflection access: keep vanilla
        }
        return null;
    }

    /** Real chunk-generation percentage (same value the vanilla screen would show). */
    private static int progressPercent(LevelLoadingScreen screen) {
        StoringChunkProgressListener listener = listenerOf(screen);
        if (listener == null) return 0;
        Integer value = invokeInt(listener, "m_9674_", "getProgress");
        return value == null ? 0 : value;
    }

    private static Integer invokeInt(Object target, String... names) {
        for (String name : names) {
            try {
                Method method = target.getClass().getMethod(name);
                if (method.getParameterCount() == 0 && method.getReturnType() == int.class) {
                    return (Integer) method.invoke(target);
                }
            } catch (Throwable ignored) {
                // try the next name
            }
        }
        try {
            for (Method method : target.getClass().getMethods()) {
                String name = method.getName().toLowerCase(Locale.ROOT);
                if (method.getParameterCount() == 0 && method.getReturnType() == int.class
                        && name.contains("progress")) {
                    return (Integer) method.invoke(target);
                }
            }
        } catch (Throwable ignored) {
            // no reflection access
        }
        return null;
    }

    private static Screen disconnectParent(DisconnectedScreen screen) {
        try {
            for (Field field : DisconnectedScreen.class.getDeclaredFields()) {
                if (!Screen.class.isAssignableFrom(field.getType())
                        || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(screen);
                if (value instanceof Screen parent) return parent;
            }
        } catch (Throwable ignored) {
            // continue to title
        }
        return null;
    }

    /** Extra disconnect lines: 0 = reason, 1 = details (stack-trace line). */
    private static String disconnectText(DisconnectedScreen screen, int index) {
        int seen = 0;
        try {
            for (Field field : DisconnectedScreen.class.getDeclaredFields()) {
                if (field.getType() != Component.class || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(screen);
                if (value instanceof Component component) {
                    if (seen++ == index) return component.getString();
                }
            }
        } catch (Throwable ignored) {
            // fall through
        }
        return "";
    }

    private static String screenTitle(Screen screen) {        try {
            for (Field field : Screen.class.getDeclaredFields()) {
                if (field.getType() != Component.class || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(screen);
                if (value instanceof Component component) return component.getString();
            }
        } catch (Throwable ignored) {
            // fall through
        }
        return "";
    }

    private static String connectStatus(ConnectScreen screen) {        try {
            for (Field field : ConnectScreen.class.getDeclaredFields()) {
                if (field.getType() != Component.class || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                Object value = field.get(screen);
                if (value instanceof Component component) return component.getString();
            }
        } catch (Throwable ignored) {
            // fall through to the translation key
        }
        return Component.translatable("connect.connecting").getString();
    }
}
