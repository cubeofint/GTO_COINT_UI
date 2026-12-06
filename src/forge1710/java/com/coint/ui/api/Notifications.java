package com.coint.ui.api;

import net.minecraft.entity.player.EntityPlayerMP;

import com.coint.ui.network.BpNetwork;

public final class Notifications {

    private Notifications() {}

    public static void to(EntityPlayerMP player, String message) {
        if (player != null && message != null) BpNetwork.notice(player, message);
    }
}
