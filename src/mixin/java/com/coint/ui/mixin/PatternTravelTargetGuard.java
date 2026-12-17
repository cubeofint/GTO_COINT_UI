package com.coint.ui.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

/**
 * Safety net for GTOCore's {@code PatternTravelTarget.getName/getIcon/getVisibility}.
 *
 * <p>Those methods call {@code Objects.requireNonNull(getServer().getLevel(dimension))}.
 * Infiniverse removes a dimension from the server world map <em>before</em> saving it during
 * {@code unregisterScheduledDimensions}, so saving {@code enderio_traveldata} for an unloaded
 * Personal Space dimension dereferences a {@code null} level and crashes the server tick loop.
 * When the level is gone we answer with the saved fields inherited from
 * {@code AbstractTravelTarget}, exactly like the original method does for an unloaded/absent
 * level, instead of throwing.</p>
 *
 * <p>Purely reflective on purpose: GTOCore is not a compile dependency of this mod, and a
 * missing/changed target must never break COINT (the mixin config uses defaultRequire: 0).</p>
 */
@Pseudo
@Mixin(targets = "com.gtocore.eio_travel.implementations.PatternTravelTarget", remap = false)
public abstract class PatternTravelTargetGuard {
    private static final String TARGET = "com.gtocore.eio_travel.implementations.PatternTravelTarget";
    private static final String PARENT = "com.gtocore.eio_travel.api.AbstractTravelTarget";

    private static volatile Field coint$isClientField;
    private static volatile Field coint$dimensionField;
    private static volatile Field coint$nameField;
    private static volatile Field coint$iconField;
    private static volatile Field coint$visibleField;
    private static volatile boolean coint$reflectionFailed;

    private static Field coint$field(String owner, String name) {
        try {
            Field f = Class.forName(owner).getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean coint$initFields() {
        if (coint$reflectionFailed) return false;
        if (coint$isClientField == null) {
            coint$isClientField = coint$field(TARGET, "isClient");
            coint$dimensionField = coint$field(TARGET, "dimension");
            coint$nameField = coint$field(PARENT, "name");
            coint$iconField = coint$field(PARENT, "icon");
            coint$visibleField = coint$field(PARENT, "visible");
            if (coint$isClientField == null || coint$dimensionField == null
                    || coint$nameField == null || coint$iconField == null
                    || coint$visibleField == null) {
                coint$reflectionFailed = true;
                return false;
            }
        }
        return true;
    }

    /**
     * True only when the original method would have called
     * {@code Objects.requireNonNull(server.getLevel(dimension))} and NPE'd: server/level is
     * gone while this is a server-side target with a dimension key.
     */
    private boolean coint$levelGone() {
        if (!coint$initFields()) return false;
        try {
            if (coint$isClientField.getBoolean(this)) return false;
            Object dim = coint$dimensionField.get(this);
            if (dim == null) return false;
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) return true;
            @SuppressWarnings("unchecked")
            ResourceKey<Level> key = (ResourceKey<Level>) dim;
            return server.getLevel(key) == null;
        } catch (Throwable t) {
            return false;
        }
    }

    private String coint$savedName() {
        try {
            Object v = coint$nameField.get(this);
            return v instanceof String s ? s : "";
        } catch (Throwable t) {
            return "";
        }
    }

    private Item coint$savedIcon() {
        try {
            Object v = coint$iconField.get(this);
            return v instanceof Item item ? item : Items.AIR;
        } catch (Throwable t) {
            return Items.AIR;
        }
    }

    private boolean coint$savedVisibility() {
        try {
            return coint$visibleField.getBoolean(this);
        } catch (Throwable t) {
            return false;
        }
    }

    @Inject(method = "getName", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$guardName(CallbackInfoReturnable<String> cir) {
        if (coint$levelGone()) {
            cir.setReturnValue(coint$savedName());
        }
    }

    @Inject(method = "getIcon", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$guardIcon(CallbackInfoReturnable<Item> cir) {
        if (coint$levelGone()) {
            cir.setReturnValue(coint$savedIcon());
        }
    }

    @Inject(method = "getVisibility", at = @At("HEAD"), cancellable = true, remap = false)
    private void coint$guardVisibility(CallbackInfoReturnable<Boolean> cir) {
        if (coint$levelGone()) {
            cir.setReturnValue(coint$savedVisibility());
        }
    }
}
