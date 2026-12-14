package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CosmeticModClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("COINT:Cosmetics");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        LOGGER.info("COINT Cosmetics client setup");
        // Force-register cosmetic textures from the jar: modpacks like GTO can fail to expose
        // added PNGs through mod_resources, which renders them black/magenta.
        // Must run on the render thread: TextureManager.register uploads the image through
        // RenderSystem, and FMLClientSetupEvent itself fires on a mod-loading worker thread
        // ("Rendersystem called from wrong thread" for every file).
        event.enqueueWork(CosmeticTextures::registerAll);
        event.enqueueWork(() -> {
            var rm = Minecraft.getInstance().getResourceManager();
            boolean model = rm.getResource(
                    new ResourceLocation(CosmeticMod.MOD_ID, "models/item/medal_trainee.json")).isPresent();
            boolean geo = rm.getResource(
                    new ResourceLocation(CosmeticMod.MOD_ID, "geo/medal_trainee.geo.json")).isPresent();
            boolean texture = rm.getResource(
                    new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/medal_trainee.png")).isPresent();
            LOGGER.info("COINT Cosmetics assets: model={} geo={} texture={}", model, geo, texture);
        });

        // EMI hides items through its plugin API. The @EmiEntrypoint class is not picked up in
        // this modpack, so install the predicate directly and re-add it after every EMI reload
        // (EmiHidden.clear() wipes all plugin filters).
        MinecraftForge.EVENT_BUS.addListener(CosmeticModClient::hideCosmeticsFromEmi);
    }

    private static final Predicate<Object> EMI_HIDE = stack -> isCosmeticStack(stack);

    private static boolean isCosmeticStack(Object stack) {
        try {
            if (stack == null) return false;
            Object id = stack.getClass().getMethod("getId").invoke(stack);
            return id != null && "coint_cosmetics".equals(id.toString().split(":")[0]);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object lastStacksRef;
    private static Object lastFilteredRef;
    private static boolean installLogged;

    private static void hideCosmeticsFromEmi(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 1) Plugin-level filter (survives EMI rebakes that respect EmiHidden).
        try {
            Class<?> hidden = Class.forName("dev.emi.emi.runtime.EmiHidden");
            Field field = hidden.getField("pluginDisabledFilters");
            Object value = field.get(null);
            if (value instanceof List<?> raw && !raw.contains(EMI_HIDE)) {
                ((List<Object>) raw).add(EMI_HIDE);
                try {
                    Class.forName("dev.emi.emi.registry.EmiStackList")
                            .getMethod("bakeFiltered").invoke(null);
                } catch (Throwable ignored) {
                }
                if (!installLogged) {
                    installLogged = true;
                    LOGGER.info("Installed EMI filter for coint_cosmetics items");
                }
            }
        } catch (Throwable ignored) {
            // EMI is not installed — nothing to hide from.
        }
        // 2) Direct belt-and-braces scrub of the EMI index lists (EMI rebakes replace the
        //    field references, so the identity check makes this a no-op most ticks).
        try {
            Class<?> stackList = Class.forName("dev.emi.emi.registry.EmiStackList");
            Field stacksField = stackList.getField("stacks");
            Field filteredField = stackList.getField("filteredStacks");
            Object stacks = stacksField.get(null);
            if (stacks != null && stacks != lastStacksRef) {
                lastStacksRef = scrubList(stacksField, stacks);
            }
            Object filtered = filteredField.get(null);
            if (filtered != null && filtered != lastFilteredRef) {
                lastFilteredRef = scrubList(filteredField, filtered);
            }
        } catch (Throwable ignored) {
            // EMI variant without these fields: the plugin filter above still applies.
        }
    }

    @SuppressWarnings("unchecked")
    private static Object scrubList(Field field, Object value) throws Exception {
        if (!(value instanceof List<?> list)) return value;
        List<Object> kept = new java.util.ArrayList<>(list.size());
        boolean removed = false;
        for (Object stack : list) {
            if (isCosmeticStack(stack)) {
                removed = true;
                continue;
            }
            kept.add(stack);
        }
        if (!removed) return list;
        field.set(null, kept);
        return kept;
    }
}
