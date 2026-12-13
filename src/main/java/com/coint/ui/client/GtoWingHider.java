package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Hides the GTOCore bionic wing visual (the big GTORenders effect drawn by
 * {@code WingTrails}). GTOCore has no config for it, so the effect object is wrapped in a
 * dynamic proxy that skips its {@code render} call while the COINT setting is on.
 *
 * <p>Only client-side visuals are affected: the wing organ still gives flight, durability use
 * and all server mechanics. Missing GTORenders/GTOCore is tolerated silently.</p>
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class GtoWingHider {
    private static final Set<Object> WRAPPED =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private static boolean unavailable;
    private static boolean scanned;
    private static int ticks;

    private GtoWingHider() {}

    /** Effects may be registered late; rescan once a second instead of one-shot setup. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (++ticks % 20 != 0) return;
        install();
    }

    public static synchronized void install() {
        if (unavailable) return;
        try {
            Class<?> bodyEffects = Class.forName("com.suried.gtorenders.effect.BodyEffects");
            Field field = bodyEffects.getDeclaredField("EFFECTS");
            field.setAccessible(true);
            Object raw = field.get(null);
            if (!(raw instanceof List<?> list)) {
                unavailable = true;
                return;
            }
            Class<?> effectType = Class.forName("com.suried.gtorenders.effect.BodyEffects$Effect");
            ClassLoader loader = effectType.getClassLoader();
            if (!scanned) {
                scanned = true;
                List<String> names = new ArrayList<>();
                for (Object effect : list) {
                    if (effect != null) names.add(effect.getClass().getName());
                }
                CointUiMod.LOGGER.info("[GTO] BodyEffects ({}): {}", list.size(), names);
            }
            for (int i = 0; i < list.size(); i++) {
                Object effect = list.get(i);
                if (effect == null || WRAPPED.contains(effect)) continue;
                String name = effect.getClass().getName();
                if (!name.contains("WingTrails")) continue;
                Object proxy = Proxy.newProxyInstance(loader, new Class<?>[]{effectType},
                        (self, method, args) -> {
                            if ("render".equals(method.getName())
                                    && (ClientPrefs.hideGtoWings()
                                        || com.coint.cosmetics.api.CosmeticPreviewState.PREVIEWING)) {
                                return null;
                            }
                            return method.invoke(effect, args);
                        });
                ((List<Object>) list).set(i, proxy);
                WRAPPED.add(proxy);
                CointUiMod.LOGGER.info("[GTO] hiding wing effect {}", name);
            }
        } catch (Throwable throwable) {
            unavailable = true;
            CointUiMod.LOGGER.debug("[GTO] wing hider unavailable: {}", throwable.toString());
        }
    }
}
