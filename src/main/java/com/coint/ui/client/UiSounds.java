package com.coint.ui.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * Custom UI sounds.
 * Volume is baked into the .ogg files (rendered quieter with ffmpeg), so we play
 * them at pitch=1.0 / volume=1.0 here — this guarantees the sound is never slowed
 * down (the two floats of SimpleSoundInstance.forUI are pitch-sensitive per mapping).
 * Sounds still respect the in-game master volume (SoundCategory.MASTER).
 */
public final class UiSounds {
    private static final ResourceLocation LVLUP =
            new ResourceLocation("coint_ui", "lvlup");
    private static final ResourceLocation PREM_ACTIVE =
            new ResourceLocation("coint_ui", "premactive");
    private static final ResourceLocation CLICK =
            new ResourceLocation("coint_ui", "click");
    /** Reward claim / quest completion chime. */
    private static final ResourceLocation AWARD =
            new ResourceLocation("coint_ui", "award_xp");
    /** Achievement tier unlocked. */
    private static final ResourceLocation ACHIEVEMENT =
            new ResourceLocation("coint_ui", "award_achievement");

    private static long lastHoverAt;

    private UiSounds() {}

    public static void levelUp() {
        if (ClientPrefs.sound(ClientPrefs.Sound.LEVEL_UP)) play(LVLUP);
    }

    public static void premiumActivated() {
        if (ClientPrefs.sound(ClientPrefs.Sound.PREMIUM)) play(PREM_ACTIVE);
    }

    public static void click() {
        if (ClientPrefs.sound(ClientPrefs.Sound.CLICKS)) play(CLICK);
    }

    /** Very quiet tick on hover/focus, rate-limited so sweeping the mouse does not machine-gun. */
    public static void hover() {
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        if (!ClientPrefs.sound(ClientPrefs.Sound.CLICKS)) return;
        long now = System.currentTimeMillis();
        if (now - lastHoverAt < 80L) return;
        lastHoverAt = now;
        play(CLICK);
    }

    /** Admin notifications (own toggle, quests have theirs). */
    public static void notice() {
        if (ClientPrefs.sound(ClientPrefs.Sound.NOTICES)) play(AWARD);
    }

    /** Achievement unlocked (shares the notifications toggle). */
    public static void achievement() {
        if (ClientPrefs.sound(ClientPrefs.Sound.NOTICES)) play(ACHIEVEMENT);
    }

    /** Battle-pass reward claimed (click on a claimable card). */
    public static void reward() {
        if (ClientPrefs.sound(ClientPrefs.Sound.QUESTS)) play(AWARD);
    }

    /** Quest completed / claim refused — the same chime. */
    public static void questComplete() {
        if (ClientPrefs.sound(ClientPrefs.Sound.QUESTS)) play(AWARD);
    }

    /** Case screen opening impact. */
    public static void caseOpen() {
        if (ClientPrefs.sound(ClientPrefs.Sound.NOTICES)) {
            play(PREM_ACTIVE, 0.85F, 0.65F);
        }
    }

    private static long lastCaseTickAt;

    /** One reel card crossing the marker; pitch rises as the reel slows. */
    public static void caseTick(float pitch) {
        if (!ClientPrefs.sound(ClientPrefs.Sound.CLICKS)) return;
        long now = System.currentTimeMillis();
        if (now - lastCaseTickAt < 45L) return;
        lastCaseTickAt = now;
        play(CLICK, Math.max(0.75F, Math.min(1.55F, pitch)), 0.55F);
    }

    private static void play(ResourceLocation id) {
        play(id, 1.0F, 1.0F);
    }

    private static void play(ResourceLocation id, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id),
                        pitch, volume));
    }
}
