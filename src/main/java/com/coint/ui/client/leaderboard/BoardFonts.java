package com.coint.ui.client.leaderboard;

import com.coint.ui.CointUiMod;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Locale;

/**
 * Registers the mod's Tektur faces with ModernUI's in-world text engine (the same trick
 * CointCoreGTO's station boards use). All lookups are reflective so the boards still render with
 * the vanilla font when ModernUI is absent, as allowed by mods.toml.
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BoardFonts {
    private static volatile Style body = Style.EMPTY;
    private static volatile Style heading = Style.EMPTY.withBold(true);
    private static volatile boolean resolved;

    private BoardFonts() {}

    public static Style body() {
        resolve();
        return body;
    }

    public static Style heading() {
        resolve();
        return heading;
    }

    public static void invalidate() {
        // Font faces stay registered with ModernUI across resource reloads; only the renderer's
        // white texture, skin cache and parsed payloads need to be rebuilt.
        try {
            LeaderboardRenderer.invalidateResources();
        } catch (Throwable ignored) {
            // renderer not loaded yet
        }
        try {
            com.coint.ui.client.npc.NpcNameTagArt.invalidateResources();
        } catch (Throwable ignored) {
            // renderer not loaded yet
        }
        try {
            com.coint.economy.trade.client.ExchangerBoardArt.invalidateResources();
        } catch (Throwable ignored) {
            // renderer not loaded yet
        }
    }

    @SubscribeEvent
    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> invalidate());
        // Register Tektur early, like CointCoreGTO's station boards do, so the first frame
        // of a board does not pay for font parsing.
        try {
            resolve();
        } catch (Throwable ignored) {
            // the renderer falls back to the vanilla font
        }
    }

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        Style regularStyle = Style.EMPTY;
        Style boldStyle = Style.EMPTY.withBold(true);
        try {
            Class<?> ui = Class.forName("com.coint.ui.client.mui.MuiUi", false,
                    BoardFonts.class.getClassLoader());
            Object regular = ui.getMethod("tektur").invoke(null);
            Object bold = ui.getMethod("tekturBold").invoke(null);
            Class<?> managerClass = Class.forName("icyllis.modernui.mc.FontResourceManager");
            Object manager = managerClass.getMethod("getInstance").invoke(null);
            if (manager == null) throw new IllegalStateException("no font manager");

            ResourceLocation normalId = registerFace(manager, regular);
            ResourceLocation boldId = bold == regular ? normalId : registerFace(manager, bold);
            regularStyle = Style.EMPTY.withFont(normalId);
            boldStyle = normalId.equals(boldId)
                    ? regularStyle.withBold(true)
                    : Style.EMPTY.withFont(boldId);
            CointUiMod.LOGGER.info("[Board] world fonts {} / {}", normalId, boldId);
        } catch (ClassNotFoundException ignored) {
            // ModernUI not installed: vanilla glyphs are fine
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Board] Tektur unavailable, using default font: {}",
                    throwable.toString());
        }
        body = regularStyle;
        heading = boldStyle;
    }

    private static ResourceLocation registerFace(Object manager, Object face) throws ReflectiveOperationException {
        List<?> families = (List<?>) face.getClass().getMethod("getFamilies").invoke(face);
        if (families == null || families.isEmpty()) {
            throw new IllegalStateException("font has no families");
        }
        Object family = families.get(0);
        String name = (String) family.getClass().getMethod("getFamilyName").invoke(family);
        if (name == null || !name.startsWith("Tektur")) {
            throw new IllegalStateException("Unexpected family " + name);
        }
        manager.getClass().getMethod("onFontRegistered", family.getClass()).invoke(manager, family);
        return new ResourceLocation("modernui",
                name.toLowerCase(Locale.ROOT).replace(' ', '-'));
    }
}
