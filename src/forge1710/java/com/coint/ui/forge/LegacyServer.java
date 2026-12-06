package com.coint.ui.forge;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;

public final class LegacyServer {

    private LegacyServer() {}

    public static List<EntityPlayerMP> players() {
        MinecraftServer server = MinecraftServer.getServer();
        return server == null || server.getConfigurationManager() == null ? List.of()
            : server.getConfigurationManager().playerEntityList;
    }

    public static EntityPlayerMP player(UUID id) {
        if (id != null) for (EntityPlayerMP player : players()) {
            if (id.equals(player.getUniqueID())) return player;
        }
        return null;
    }

    public static EntityPlayerMP player(String name) {
        if (name != null) for (EntityPlayerMP player : players()) {
            if (player.getCommandSenderName()
                .equalsIgnoreCase(name)) return player;
        }
        return null;
    }

    public static void tell(EntityPlayerMP player, String text) {
        player.addChatMessage(new ChatComponentText(text));
    }
}
