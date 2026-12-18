package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.network.S2CSyncCosmeticPacket;
import com.coint.cosmetics.network.S2CTuneCosmeticPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Client-only packet handling, split out so the common network code never loads it on a dedicated server.
 */
public final class CosmeticClientPacketHandler {
    private CosmeticClientPacketHandler() {
    }

    public static void handleSync(S2CSyncCosmeticPacket packet) {
        // The menu reads the cache every frame, so no explicit refresh is needed.
        ClientCosmeticCache.set(packet.playerId(), packet.worn());
    }

    public static void handleOpenMenu(java.util.List<String> allowedMedals) {
        handleOpenMenu(allowedMedals, java.util.List.of(), false);
    }

    public static void handleOpenMenu(java.util.List<String> allowedMedals, boolean tune) {
        handleOpenMenu(allowedMedals, java.util.List.of(), tune);
    }

    public static void handleOpenMenu(java.util.List<String> allowedMedals,
                                      java.util.List<String> usable, boolean tune) {
        ClientMenuData.set(allowedMedals, usable);
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) {
            return;
        }
        boolean opened;
        try {
            opened = com.coint.cosmetics.client.mui.CosmeticMui.open(tune);
        } catch (Throwable t) {
            opened = false;
        }
        if (!opened) {
            CosmeticMod.LOGGER.warn("[COS] ModernUI menu unavailable, cannot open cosmetics");
        }
    }

    /** Dev tuner: apply the sent placement (or clear it) and report the result in chat. */
    public static void handleTune(S2CTuneCosmeticPacket packet) {
        String id = packet.itemId();
        if (packet.clear()) {
            ClientOffsetOverrides.reset(id);
            ClientOffsetOverrides.debugItem = null;
            message(Component.literal("[XYZ] " + id + ": override cleared").withStyle(ChatFormatting.GRAY));
            return;
        }
        ClientOffsetOverrides.debugItem = id;
        // Values 0,0,0 with scale 0 mean "no numbers in the command": just show the axis helper.
        if (packet.scale() > 0.0F) {
            ClientOffsetOverrides.setRaw(id, packet.x(), packet.y(), packet.z(), packet.scale());
        }
        ClientOffsetOverrides.printCurrent(id);
    }

    private static void message(Component component) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(component, false);
        }
    }

    /** Server asked for the tuner values (debug confirm): reply with them. */
    public static void handleConfirmRequest() {
        var placements = ClientOffsetOverrides.export();
        if (placements.isEmpty()) {
            message(Component.literal("[XYZ] Nothing to confirm - no tuned placements").withStyle(ChatFormatting.GRAY));
            return;
        }
        com.coint.cosmetics.network.CosmeticNetwork.sendConfirm(
                new com.coint.cosmetics.network.C2SConfirmPlacementsPacket(placements));
    }

    /** Server-confirmed placements: keep them for every cosmetic render. */
    public static void handlePlacementSync(java.util.Map<String, float[]> placements) {
        ClientPlacementSync.setAll(placements);
    }

    /** One-shot availability answer (after an explicit refresh request). */
    public static void handleUsableUpdate(java.util.List<String> allowedMedals,
                                         java.util.List<String> usable) {
        ClientMenuData.set(allowedMedals, usable);
        try {
            com.coint.cosmetics.client.mui.CosmeticFragment.refreshAvailability();
        } catch (Throwable ignored) {
            // menu not open / ModernUI unavailable
        }
    }
}
