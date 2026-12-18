package com.coint.ui.client.mui;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.ClientSetup;
import com.coint.ui.client.KeyCapture;
import icyllis.modernui.ModernUI;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.View;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

/**
 * Pre-builds the dashboard tabs on the ModernUI UI thread while the player is already in the
 * world. The UI thread is idle without an open screen, so construction (views, text measuring,
 * gradients) is paid before the menu opens instead of during the first tab click.
 *
 * <p>The set is signature-checked against the current scale and preferences on take and is
 * dropped when the menu closes; the next join/menu-close warms a fresh one.</p>
 */
public final class MuiTabWarmup {
    private static final Object LOCK = new Object();
    /** Order puts the heaviest tabs first so they are ready earliest. */
    private static final int[] ORDER = {1, 2, 3, 6, 4, 5, 7};

    private static volatile WarmSet set;
    private static volatile boolean busy;
    private static volatile boolean failed;
    private static int cooldownTicks;

    private MuiTabWarmup() {}

    private static final class WarmSet {
        final Context ctx;
        final float scale;
        final String sig;
        final Map<Integer, View> views = new HashMap<>();
        int next;

        WarmSet(Context ctx, float scale, String sig) {
            this.ctx = ctx;
            this.scale = scale;
            this.sig = sig;
        }
    }

    /** Called from the client tick while the player is in the world with no screen open. */
    public static void pump(Minecraft mc) {
        if (failed || mc == null || mc.player == null || mc.screen != null) return;
        if (!MuiAssets.isIdle()) return;
        if (busy) return;
        if (icyllis.modernui.core.Core.getUiHandlerAsync() == null
                || icyllis.modernui.core.Core.peekUiRecordingContext() == null) return;
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return;
        }
        cooldownTicks = 2;
        busy = true;
        try {
            MuiModApi.postToUiThread(MuiTabWarmup::buildNext);
        } catch (Throwable t) {
            busy = false;
            failed = true;
            CointUiMod.LOGGER.warn("[MUI] tab warmup disabled: {}", t.toString());
        }
    }

    private static void buildNext() {
        try {
            WarmSet ws = ensureSet();
            if (ws == null) return;
            int tab;
            synchronized (LOCK) {
                if (set != ws || ws.next >= ORDER.length) return;
                tab = ORDER[ws.next++];
            }
            View view = createTab(tab, ws.ctx, ws.scale);
            if (view != null) {
                synchronized (LOCK) {
                    if (set == ws) ws.views.put(tab, view);
                }
            }
        } catch (Throwable t) {
            failed = true;
            CointUiMod.LOGGER.warn("[MUI] tab warmup failed: {}", t.toString());
        } finally {
            busy = false;
        }
    }

    private static WarmSet ensureSet() {
        Context ctx;
        try {
            ctx = ModernUI.getInstance();
        } catch (Throwable t) {
            return null;
        }
        if (ctx == null) return null;
        float scale = computeScale(ctx);
        String sig = prefsSignature();
        synchronized (LOCK) {
            WarmSet current = set;
            if (current == null
                    || Math.abs(current.scale - scale) > 1e-4F
                    || !current.sig.equals(sig)) {
                if (current != null) current.views.clear();
                current = new WarmSet(ctx, scale, sig);
                set = current;
            }
            return current;
        }
    }

    /**
     * Takes a pre-built tab view if it matches the current menu scale/preferences.
     * Must be called on the ModernUI UI thread.
     */
    public static View take(int tab, Context ctx, float scale) {
        String sig = prefsSignature();
        synchronized (LOCK) {
            WarmSet ws = set;
            if (ws == null) return null;
            if (Math.abs(ws.scale - scale) > 1e-4F || !ws.sig.equals(sig)) {
                ws.views.clear();
                set = null;
                return null;
            }
            return ws.views.remove(tab);
        }
    }

    /** Drops the warm set (menu closed / left the world); a fresh one starts on the next tick. */
    public static void invalidate() {
        synchronized (LOCK) {
            if (set != null) {
                set.views.clear();
                set = null;
            }
        }
    }

    /** Builds one tab view with all dashboard callbacks wired to the active menu. */
    public static View createTab(int tab, Context ctx, float s) {
        TooltipSurface tooltip = MuiUi.sharedTooltip(ctx);
        return switch (tab) {
            case 1 -> new BpTabView(ctx, s, tooltip,
                    (tier, premium) -> DesignFragment.claimRewardToCurrent(tier, premium));
            case 2 -> new CasesTabView(ctx, s, lines -> tooltip.setText(lines));
            case 3 -> new QuestsTabView(ctx, s, tooltip);
            case 4 -> new AchievementsTabView(ctx, s, lines -> tooltip.setText(lines));
            case 5 -> new ExchangeTabView(ctx, s);
            case 6 -> new WalletTabView(ctx, s, tooltip);
            case 7 -> new SettingsTabView(ctx, s,
                    DesignFragment::rebuildCurrentScreen,
                    DesignFragment::previewOpacityCurrent,
                    null);
            default -> null;
        };
    }

    private static float computeScale(Context ctx) {
        int vw = 0;
        int vh = 0;
        try {
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            vw = dm.widthPixels;
            vh = dm.heightPixels;
        } catch (Throwable ignored) {
            // fall back to the window size below
        }
        if (vw <= 0 || vh <= 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getWindow() != null) {
                vw = mc.getWindow().getWidth();
                vh = mc.getWindow().getHeight();
            }
        }
        float s = Math.min(vw / 1920F, vh / 1080F) * ClientPrefs.uiScale();
        return s <= 0F ? 1F : s;
    }

    /**
     * Everything that changes how a pre-built view looks or which static data it baked in.
     * Kept in one place so a settings/radio/key change never leaves a stale warm view.
     */
    private static String prefsSignature() {
        StringBuilder sb = new StringBuilder(160);
        sb.append(MuiFonts.current()).append('|')
                .append(ClientPrefs.textSize()).append('|')
                .append(ClientPrefs.language()).append('|')
                .append(ClientPrefs.uiScalePct()).append('|')
                .append(ClientPrefs.menuOpacityPct()).append('|')
                .append(ClientPrefs.motionFx()).append('|')
                .append(ClientPrefs.ambientFx()).append('|')
                .append(ClientPrefs.pageAnimation()).append('|')
                .append(ClientPrefs.hudDnd()).append('|')
                .append(ClientPrefs.hideOtherCosmetics()).append('|')
                .append(ClientPrefs.soundMaster()).append('|')
                .append(ClientPrefs.soundSetting(ClientPrefs.Sound.LEVEL_UP)).append('|')
                .append(ClientPrefs.soundSetting(ClientPrefs.Sound.QUESTS)).append('|')
                .append(ClientPrefs.soundSetting(ClientPrefs.Sound.NOTICES)).append('|')
                .append(ClientPrefs.soundSetting(ClientPrefs.Sound.CLICKS)).append('|')
                .append(ClientPrefs.hudToasts()).append('|')
                .append(ClientPrefs.tradeNotifications()).append('|')
                .append(ClientPrefs.vanillaWidgets()).append('|')
                .append(com.coint.ui.client.radio.RadioPlayer.isOn()).append('|')
                .append(ClientPrefs.radioVolume()).append('|')
                .append(ClientPrefs.radioKey()).append('|')
                .append(ClientPrefs.radioMods()).append('|')
                .append(safeKey(ClientSetup.OPEN_HUD)).append('|');
        try {
            KeyMapping travel = KeyCapture.travelMapping();
            if (travel != null) sb.append(safeKey(travel));
        } catch (Throwable ignored) {
            // travel key is optional
        }
        return sb.toString();
    }

    private static String safeKey(KeyMapping mapping) {
        try {
            return KeyCapture.bindingName(mapping);
        } catch (Throwable t) {
            return "?";
        }
    }
}
