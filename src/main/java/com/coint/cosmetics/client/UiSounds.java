package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.sound.CosmeticSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Custom UI sounds.
 * <p>
 * The .ogg is already rendered at the target loudness, so it is played at pitch 1.0 /
 * volume 1.0 - the two floats of {@link SimpleSoundInstance#forUI} are pitch-sensitive,
 * and anything below 1.0 slows the click down.
 */
@OnlyIn(Dist.CLIENT)
public final class UiSounds {
    private static final ResourceLocation CLICK =
            new ResourceLocation(CosmeticMod.MOD_ID, "click");
    /** The very same sound as the COINT UI mod, used if our own entry failed to load. */
    private static final ResourceLocation UI_CLICK =
            new ResourceLocation("coint_ui", "click");

    private static boolean logged;

    private UiSounds() {
    }

    /** Soft custom click for menu buttons. */
    public static void click() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getSoundManager().play(
                SimpleSoundInstance.forUI(resolveClick(minecraft), 1.0F, 1.0F));
    }

    /**
     * Picks the best available click event. Some modpacks do not expose a mod's
     * {@code sounds.json} to the client sound engine (self-registered events stay unknown),
     * so fall back to the COINT UI copy and finally to the vanilla button click.
     */
    private static SoundEvent resolveClick(Minecraft minecraft) {
        if (minecraft.getSoundManager().getSoundEvent(CLICK) != null) {
            return CosmeticSounds.CLICK.get();
        }
        if (minecraft.getSoundManager().getSoundEvent(UI_CLICK) != null) {
            logOnce("own click event missing, using coint_ui:click");
            return SoundEvent.createVariableRangeEvent(UI_CLICK);
        }
        logOnce("custom click events missing, using the vanilla button click");
        return SoundEvents.UI_BUTTON_CLICK.get();
    }

    private static void logOnce(String message) {
        if (!logged) {
            logged = true;
            CosmeticMod.LOGGER.warn("[UiSounds] {}", message);
        }
    }
}
