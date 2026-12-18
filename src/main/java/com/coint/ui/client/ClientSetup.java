package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    // Bindable in Controls → COINT → "COINT Menu". Default = physical N (RU "у" / EN "n").
    public static final KeyMapping OPEN_HUD = new KeyMapping(
            "key.coint_ui.open",
            InputConstants.KEY_N,
            "category.coint_ui"
    );
    private ClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            com.coint.ui.client.mui.MuiUi.preload();
            com.coint.ui.client.L10n.warm();
        });
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_HUD);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        com.coint.ui.client.menu.CointServerStatus.tick();

        if (mc.screen instanceof icyllis.modernui.mc.MuiScreen screen
                && screen.getFragment() instanceof com.coint.ui.client.menu.PauseFragment pause) {
            icyllis.modernui.mc.MuiModApi.postToUiThread(pause::updateRewards);
        }

        // Data refresh only (online count / names / ping). Menu decoration is static by design.
        if (mc.screen instanceof icyllis.modernui.mc.MuiScreen screen
                && screen.getFragment() instanceof com.coint.ui.client.menu.TitleFragment title) {
            icyllis.modernui.mc.MuiModApi.postToUiThread(title::updateStatus);
        }

        if (mc.level == null) {
            com.coint.ui.client.mui.ItemIcons.clear();
            com.coint.ui.client.mui.MuiTabWarmup.invalidate();
            return;
        }

        // Warm image drawables and tab views on the idle ModernUI UI thread while playing.
        if (mc.screen == null && mc.player != null) {
            com.coint.ui.client.mui.MuiAssets.pump(mc);
            com.coint.ui.client.mui.MuiTabWarmup.pump(mc);
        }

        if (OPEN_HUD.consumeClick() && mc.screen == null) {
            // Shift+N is the radio combo by default; do not open the HUD on it as well.
            if (com.coint.ui.client.radio.RadioKeys.blocksHudKey()) return;
            com.coint.ui.client.mui.MuiDashboard.open();
        }
    }

    /** Replaces the vanilla title with the COINT menu (FancyMenu's old title layout is bypassed). */
    @SubscribeEvent
    public static void onScreenOpening(net.minecraftforge.client.event.ScreenEvent.Opening event) {
        com.coint.ui.client.menu.CointTitleHook.handle(event);
        com.coint.ui.client.menu.CointPauseHook.handle(event);
        com.coint.ui.client.menu.CointWorldLoading.onOpening(event);
        com.coint.ui.client.menu.MenuClickGuard.onScreenOpening(event);
    }

    /** Bakes one queued item icon per rendered menu frame: the GUI state is valid here. */
    @SubscribeEvent
    public static void onScreenRender(net.minecraftforge.client.event.ScreenEvent.Render.Post event) {
        com.coint.ui.client.mui.ItemIcons.pump();
    }

    /** Pre-bakes queued item icons slowly while the HUD is drawn (no menu open). */
    @SubscribeEvent
    public static void onRenderGui(net.minecraftforge.client.event.RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() == null || event.getOverlay().id() == null) return;
        if (!"hotbar".equals(event.getOverlay().id().getPath())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) com.coint.ui.client.mui.ItemIcons.pumpIdle();
    }

    /** Menu hotkeys: ← → page the battle pass / switch tabs, Tab cycles tabs. */
    @SubscribeEvent
    public static void onKeyPressed(net.minecraftforge.client.event.ScreenEvent.KeyPressed.Pre event) {
        int key = event.getKeyCode();
        if (!(event.getScreen() instanceof icyllis.modernui.mc.MuiScreen screen)) return;

        // Case reel: SPACE skips the animation and shows the reward immediately.
        if (screen.getFragment() instanceof com.coint.ui.client.mui.CaseOpenFragment caseOpen) {
            if (key == 32) {
                // ModernUI views/animators must run on their own UI thread, not the render thread.
                icyllis.modernui.mc.MuiModApi.postToUiThread(caseOpen::skipReel);
                event.setCanceled(true);
            }
            return;
        }

        if (key != 258 && key != 262 && key != 263) return;
        // Only our own menu. Canceling Tab on every screen killed vanilla command completion.
        if (!(screen.getFragment() instanceof com.coint.ui.client.mui.DesignFragment)) return;
        // A focused text field keeps its keys: arrows move the caret instead of switching tabs.
        if (com.coint.ui.client.mui.DesignFragment.isTextInputFocused()) return;
        // ModernUI animators must run on its own UI thread, never on the render thread.
        icyllis.modernui.mc.MuiModApi.postToUiThread(
                () -> com.coint.ui.client.mui.DesignFragment.handleKey(key));
        event.setCanceled(true);
    }
}
