package com.coint.economy.client.mui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * UI sounds shared with COINT UI: the click tick and the notice chime.
 *
 * <p>COINT UI owns the actual {@code .ogg} files ({@code coint_ui:click},
 * {@code coint_ui:award_xp}); we reference them by id, so the whole pack sounds the same.
 * Respects the shared {@code clicks} / {@code notices} switches.</p>
 */
public final class EcoSounds {
    private static final ResourceLocation CLICK = new ResourceLocation("coint_ui", "click");
    private static final ResourceLocation NOTICE = new ResourceLocation("coint_ui", "award_xp");

    private EcoSounds() {
    }

    public static void click() {
        if (TerminalPrefs.clicks()) {
            play(CLICK);
        }
    }

    /** Purchase completed — same chime as a COINT notice. */
    public static void purchase() {
        if (TerminalPrefs.notices()) {
            play(NOTICE);
        }
    }

    private static void play(ResourceLocation id) {
        try {
            SoundEvent event = SoundEvent.createVariableRangeEvent(id);
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(event, 1F, 1F));
        } catch (Throwable ignored) {
            // never let audio break the screen
        }
    }
}
