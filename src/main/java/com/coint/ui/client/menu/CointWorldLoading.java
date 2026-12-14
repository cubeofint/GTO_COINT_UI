package com.coint.ui.client.menu;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientPrefs;
import io.netty.channel.Channel;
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
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Locale;
import java.util.concurrent.RejectedExecutionException;

/**
 * COINT-styled replacement for the vanilla world/server loading screens.
 *
 * <p>World and receiving screens are replaced by <b>subclasses</b> of the vanilla classes, not by
 * a generic shell: {@code Minecraft} does {@code instanceof ReceivingLevelScreen} when the level
 * arrives and calls {@code onLevelLoaded()} on it. A foreign screen would be skipped and the
 * loading screen would stay forever. Subclasses inherit that lifecycle and only override
 * {@code render}.</p>
 *
 * <p>Keep the original {@link ConnectScreen} installed. Vanilla checks its identity before
 * starting a connection, and owns the pending channel and cancellation callback.</p>
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class CointWorldLoading {
    private static final Field CONNECTION = connectField(Connection.class);
    private static final Field STATUS = connectField(Component.class);
    private static int connectTicks;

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

    // A login protocol switch can leave Netty with auto-read enabled but OP_READ cleared.
    // Re-arm the same channel once per second, even when custom loading visuals are disabled.
    @SubscribeEvent
    public static void onConnectTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(Minecraft.getInstance().screen instanceof ConnectScreen screen)) {
            connectTicks = 0;
            return;
        }
        if (++connectTicks < 20) return;
        connectTicks = 0;
        if (!(connectValue(screen, CONNECTION) instanceof Connection connection) || !connection.isConnected()) return;
        Channel channel = connection.channel();
        try {
            channel.eventLoop().execute(() -> {
                // Check on the event loop so we never override a deliberate pause or read in PLAY.
                if (channel.isActive() && channel.config().isAutoRead()
                        && channel.attr(Connection.ATTRIBUTE_PROTOCOL).get() == ConnectionProtocol.LOGIN
                        && connection.getPacketListener() instanceof ClientHandshakePacketListenerImpl) {
                    channel.read();
                }
            });
        } catch (RejectedExecutionException ignored) {
            // The client is shutting down.
        }
    }

    // Only restyle the existing button. Its callback also cancels a connection still in progress.
    private static Button cancelButton(Screen screen) {
        if (!(screen instanceof ConnectScreen) || !ClientPrefs.customLoading() || !CointSplash.available()) {
            return null;
        }
        for (var child : screen.children()) {
            if (child instanceof Button button && CommonComponents.GUI_CANCEL.equals(button.getMessage())) {
                return button;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onConnectInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        Button cancel = cancelButton(screen);
        if (cancel == null) return;
        cancel.setWidth(Mth.clamp(screen.width - 16, 1, 240));
        cancel.setHeight(30);
        cancel.setX((screen.width - cancel.getWidth()) / 2);
        cancel.setY(screen.height - 62);
    }

    @SubscribeEvent
    public static void onConnectRender(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof ConnectScreen screen)) return;
        Button cancel = cancelButton(screen);
        if (cancel == null || !cancel.visible) return;
        GuiGraphics g = event.getGuiGraphics();
        CointSplash.render(g, g.guiWidth(), g.guiHeight(), -1F, 1F, Util.getMillis(), connectStatus(screen));
        drawStyledButton(g, cancel.getX(), cancel.getY(), cancel.getWidth(), cancel.getHeight(),
                cancel.getMessage().getString(), cancel.isFocused() || cancel.isMouseOver(event.getMouseX(), event.getMouseY()));
        if (CointSplash.available()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onConnectKey(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() != GLFW.GLFW_KEY_ESCAPE) return;
        Button cancel = cancelButton(event.getScreen());
        if (cancel != null && cancel.active && cancel.visible) {
            event.setCanceled(true);
            cancel.onPress();
        }
    }

    /** Disconnect/error screen: COINT backdrop, vanilla title/reason, one styled button. */
    private static final class CointDisconnectedScreen extends Screen {
        private final DisconnectedScreen original;
        private boolean hover;
        private int bx;
        private int by;
        private int bw = 300;
        private int bh = 42;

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
            bw = Math.min(320, width - 64);
            bh = 42;
            bx = (width - bw) / 2;
            by = Math.round(height * 0.755F);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            String title = screenTitle(original);
            if (title.isBlank()) title = Component.translatable("disconnect.lost").getString();
            String reason = disconnectText(original, 0);
            String details = disconnectText(original, 1);
            Screen parent = disconnectParent(original);
            String label = Component.translatable(parent != null ? "gui.toMenu" : "gui.toTitle")
                    .getString();
            // Vanilla's second component is the button caption, not a stack-trace line.
            if (details.equalsIgnoreCase(label) || details.equalsIgnoreCase(reason)) details = "";
            CointSplash.renderError(g, g.guiWidth(), g.guiHeight(), title, reason, details,
                    Util.getMillis());
            drawStyledButton(g, bx, by, bw, bh, label, hover);
        }

        @Override
        public void renderBackground(GuiGraphics g) {
            // the COINT splash already painted an opaque backdrop
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            hover = inside(mouseX, mouseY, bx, by, bw, bh);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0 && inside(mouseX, mouseY, bx, by, bw, bh)) {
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
        int radius = 10;
        // Soft outer glow so the only action on the screen reads as one.
        CointSplash.fillRoundRect(g, x - 2, y - 2, x + w + 2, y + h + 2, radius + 2,
                hover ? 0x44357AE8 : 0x222F6BD8);
        CointSplash.fillRoundRect(g, x, y, x + w, y + h, radius,
                hover ? 0xFF9CC4FF : 0xFF2F6BD8);
        CointSplash.fillRoundRectGradient(g, x + 1, y + 1, x + w - 1, y + h - 1,
                Math.max(2, radius - 1),
                hover ? 0xFF2F7BFF : 0xFF1E64FF, hover ? 0xFF1450B8 : 0xFF0C3E96);
        var font = Minecraft.getInstance().font;
        float scale = 1.55F;
        float textW = font.width(label) * scale;
        g.pose().pushPose();
        g.pose().translate(x + (w - textW) / 2F, y + (h - 8F * scale) / 2F + 1F, 0F);
        g.pose().scale(scale, scale, 1F);
        g.drawString(font, label, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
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

    // The mutable fields are unique by type in 1.20.1. Exclude the final failure title.
    private static Field connectField(Class<?> type) {
        for (Field field : ConnectScreen.class.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (field.getType() == type && !Modifier.isStatic(modifiers) && !Modifier.isFinal(modifiers)
                    && field.trySetAccessible()) return field;
        }
        CointUiMod.LOGGER.warn("Could not access ConnectScreen field of type {}", type.getSimpleName());
        return null;
    }

    private static Object connectValue(ConnectScreen screen, Field field) {
        if (field == null) return null;
        try {
            return field.get(screen);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static String connectStatus(ConnectScreen screen) {
        return connectValue(screen, STATUS) instanceof Component status ? status.getString()
                : Component.translatable("connect.connecting").getString();
    }
}
