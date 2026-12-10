package com.coint.ui.client.menu;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Replacement for the vanilla "Mojang" splash.
 *
 * <p>>The class is constructed from {@code NoVizFallback.loadingOverlay} (see the mixin), so it owns
 * the reload instance and the finish callback directly and does not need to reflect into the
 * private fields of {@link LoadingOverlay}. The finish sequence is copied from vanilla on purpose:
 * the callback is what sets the first screen and tells the mod loader that loading completed.</p>
 */
public final class CointLoadingOverlay extends LoadingOverlay {
    private final Minecraft minecraft;
    private final ReloadInstance reload;
    private final Consumer<Optional<Throwable>> onFinish;
    private final boolean fadeIn;

    private long fadeInStart = -1L;
    private long fadeOutStart = -1L;

    private CointLoadingOverlay(Minecraft minecraft, ReloadInstance reload,
                                Consumer<Optional<Throwable>> onFinish, boolean fadeIn) {
        super(minecraft, reload, onFinish, fadeIn);
        this.minecraft = minecraft;
        this.reload = reload;
        this.onFinish = onFinish;
        this.fadeIn = fadeIn;
        CointSplash.install();
        com.coint.ui.CointUiMod.LOGGER.info("[MENU] COINT loading screen active");
    }

    /**
     * Wraps a vanilla {@link LoadingOverlay} created by a later resource reload (F3+T, a resource
     * pack error, shader reload). The reload instance and the finish callback are private in
     * vanilla, so they are copied out by type instead of by name: official and SRG builds both
     * work without a refmap.
     */
    public static LoadingOverlay wrap(LoadingOverlay source) {
        if (!com.coint.ui.client.ClientPrefs.customLoading()) return source;
        try {
            Minecraft minecraft = null;
            ReloadInstance reload = null;
            Consumer<Optional<Throwable>> finish = null;
            boolean fadeIn = false;
            for (Field field : LoadingOverlay.class.getDeclaredFields()) {
                field.setAccessible(true);
                Object value = field.get(source);
                if (value instanceof Minecraft m) {
                    minecraft = m;
                } else if (value instanceof ReloadInstance r) {
                    reload = r;
                } else if (value instanceof Consumer<?> c) {
                    @SuppressWarnings("unchecked")
                    Consumer<Optional<Throwable>> typed = (Consumer<Optional<Throwable>>) c;
                    finish = typed;
                } else if (field.getType() == boolean.class) {
                    fadeIn = field.getBoolean(source);
                }
            }
            if (minecraft == null || reload == null || finish == null) return source;
            return new CointLoadingOverlay(minecraft, reload, finish, fadeIn);
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] overlay wrap failed: {}", t.toString());
            return source;
        }
    }

    /** Called from the mixin through reflection, so the mixin does not link against Java 25 classes. */
    public static java.util.function.Supplier<LoadingOverlay> supplier(
            java.util.function.Supplier<Minecraft> minecraft,
            java.util.function.Supplier<ReloadInstance> reload,
            Consumer<Optional<Throwable>> onFinish, boolean fadeIn) {
        if (!com.coint.ui.client.ClientPrefs.customLoading()) return null;
        return () -> new CointLoadingOverlay(minecraft.get(), reload.get(), onFinish, fadeIn);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long millis = Util.getMillis();
        if (fadeIn && fadeInStart == -1L) fadeInStart = millis;

        float fadeOutTimer = fadeOutStart > -1L ? (millis - fadeOutStart) / 1000F : -1F;
        float fadeInTimer = fadeInStart > -1L ? (millis - fadeInStart) / 500F : -1F;

        float alpha;
        if (fadeOutStart > -1L) {
            alpha = 1F - Mth.clamp(fadeOutTimer - 1F, 0F, 1F);
        } else if (fadeIn && fadeInTimer >= 0F && fadeInTimer < 1F) {
            alpha = fadeInTimer;
        } else {
            alpha = 1F;
        }

        if (!CointSplash.available() && fadeOutStart == -1L) {
            // Textures missing: fall back to the vanilla Mojang splash instead of a black screen.
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        try {
            CointSplash.render(graphics, graphics.guiWidth(), graphics.guiHeight(),
                    reload.getActualProgress(), alpha, millis);
        } catch (Throwable t) {
            CointSplash.disable(t);
        }

        if (fadeOutStart == -1L && reload.isDone() && (!fadeIn || fadeInTimer >= 2F)) {
            fadeOutStart = millis;
            try {
                reload.checkExceptions();
                onFinish.accept(Optional.empty());
            } catch (Throwable throwable) {
                onFinish.accept(Optional.of(throwable));
            }
            if (minecraft.screen != null) {
                try {
                    // setScreen() already initialised the new screen; ModernUI screens must not be
                    // rebuilt twice (it would double the view tree). Vanilla screens keep parity.
                    if (!(minecraft.screen instanceof icyllis.modernui.mc.MuiScreen)) {
                        minecraft.screen.init(minecraft, graphics.guiWidth(), graphics.guiHeight());
                    }
                } catch (Throwable ignored) {
                    // ModernUI absent: the instanceof check itself fails; vanilla init is optional
                }
            }
        }

        if (fadeOutTimer >= 2F) {
            minecraft.setOverlay(null);
        }

        CointSplash.cleanup();
    }
}
