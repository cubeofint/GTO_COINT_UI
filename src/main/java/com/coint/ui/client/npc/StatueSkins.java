package com.coint.ui.client.npc;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Resolves and caches player skins for {@code /coint npc statue}. */
public final class StatueSkins {

    private static final Map<UUID, ResourceLocation> CACHE = new HashMap<>();
    private static final Set<UUID> LOADING = new HashSet<>();

    private StatueSkins() {}

    public static ResourceLocation get(String rawUuid, String name) {
        UUID uuid = parseUuid(rawUuid, name);
        ResourceLocation cached = CACHE.get(uuid);
        if (cached != null) return cached;

        try {
            var connection = Minecraft.getInstance().getConnection();
            var info = connection == null ? null : connection.getPlayerInfo(uuid);
            if (info != null) {
                ResourceLocation skin = info.getSkinLocation();
                if (skin != null) {
                    CACHE.put(uuid, skin);
                    return skin;
                }
            }
        } catch (Throwable ignored) {
            // fall through to the skin manager
        }

        if (LOADING.add(uuid)) {
            try {
                GameProfile profile = new GameProfile(uuid, name == null ? "" : name);
                Minecraft.getInstance().getSkinManager().registerSkins(profile,
                        (type, location, texture) -> {
                            if (type == MinecraftProfileTexture.Type.SKIN) {
                                CACHE.put(uuid, location);
                            }
                        }, false);
            } catch (Throwable ignored) {
                // Default skin below.
            }
        }
        return DefaultPlayerSkin.getDefaultSkin(uuid);
    }

    private static UUID parseUuid(String raw, String name) {
        try {
            return UUID.fromString(raw);
        } catch (Throwable ignored) {
            String nick = name == null || name.isBlank() ? "player" : name;
            return UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick)
                    .getBytes(StandardCharsets.UTF_8));
        }
    }
}
