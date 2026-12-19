package com.coint.ui.client.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Title screen shortcuts.
 *
 * <p>The COINT main menu replaced the vanilla one and has no "Mods" button, so the pack's
 * developer-mode switch (GTOCore config in Forge's mod list) became unreachable. {@code Shift+M}
 * opens the vanilla mod list from the title screen.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TitleShortcuts {

    private TitleShortcuts() {}

    @SubscribeEvent
    public static void onKey(ScreenEvent.KeyPressed.Post event) {
        if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) {
            CointTitleHook.showRoutes(false);
            return;
        }
        if (event.getKeyCode() != GLFW.GLFW_KEY_M) return;
        if ((event.getModifiers() & GLFW.GLFW_MOD_SHIFT) == 0) return;

        Screen title = CointTitleHook.currentTitle();
        Minecraft minecraft = Minecraft.getInstance();
        if (title == null || minecraft.screen != title) return;

        try {
            minecraft.setScreen(new net.minecraftforge.client.gui.ModListScreen(title));
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] cannot open mod list: {}", t.toString());
        }
    }
}
