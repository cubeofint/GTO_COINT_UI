package com.coint.integration;

import com.coint.ui.CointUiMod;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.playerinfo.Privilege;
import com.coint.ui.playerinfo.PrivilegeOverrides;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Grants a paid privilege (LuckPerms group) to a player, optionally for a limited number of days.
 *
 * <p>The main path is LuckPerms: first through its Java API (works with local LuckPerms and
 * LuckPerms-compatible providers), then by dispatching the standard {@code /lp parent addtemp}
 * command. When LuckPerms is unavailable (dev/test single-player) the local privilege override is
 * updated instead so the reward still activates in the COINT profile UI.</p>
 */
public final class PrivilegeGrants {
    public enum Result { LUCKPERMS, COMMAND, LOCAL, FAILED }

    private PrivilegeGrants() {}

    public static Result grant(ServerPlayer player, String group, int days) {
        if (player == null || group == null || group.isBlank()) return Result.FAILED;
        String key = CaseCatalog.normalizePrivilegeKey(group);
        if (key.isEmpty()) key = group.trim().toLowerCase(java.util.Locale.ROOT);
        int safeDays = Math.max(0, Math.min(3650, days));

        if (tryLuckPermsApi(player.getUUID(), key, safeDays)) {
            return Result.LUCKPERMS;
        }
        if (tryLuckPermsCommand(player, key, safeDays)) {
            return Result.COMMAND;
        }
        try {
            MinecraftServer server = player.getServer();
            if (server != null) {
                PrivilegeOverrides overrides = PrivilegeOverrides.get(server);
                String existing = overrides.group(player.getUUID());
                Privilege newPrivilege = Privilege.of(key);
                Privilege oldPrivilege = Privilege.of(existing);
                if (existing == null || existing.isBlank() || newPrivilege.weight >= oldPrivilege.weight) {
                    overrides.set(player.getUUID(), key);
                }
                return Result.LOCAL;
            }
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[Privilege] local fallback failed: {}", t.toString());
        }
        return Result.FAILED;
    }

    /** Human label for chat messages, e.g. "Quantum". */
    public static String label(String group) {
        String key = CaseCatalog.normalizePrivilegeKey(group);
        Privilege privilege = Privilege.of(key.isEmpty() ? group : key);
        return privilege == Privilege.PLAYER && key.isEmpty() ? group : privilege.label;
    }

    private static boolean tryLuckPermsApi(UUID id, String group, int days) {
        try {
            Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
            Object api = provider.getMethod("get").invoke(null);
            Object userManager = api.getClass().getMethod("getUserManager").invoke(api);
            Class<?> consumerClass = Class.forName("java.util.function.Consumer");
            Method modify = findMethod(userManager.getClass(), "modifyUser", UUID.class, consumerClass);
            if (modify == null) return false;
            Class<?> nodeClass = Class.forName("net.luckperms.api.node.Node");
            Class<?> inheritanceClass = Class.forName("net.luckperms.api.node.types.InheritanceNode");
            Class<?> instantClass = Class.forName("java.time.Instant");

            // Same shape AzLink uses for its privilege backend: InheritanceNode group + expiry Instant
            // written through UserManager.modifyUser(uuid, user -> ...).
            java.util.function.Consumer<Object> mutator = user -> {
                try {
                    Object builder = findMethod(inheritanceClass, "builder", String.class)
                            .invoke(null, group);
                    if (days > 0) {
                        Object expires = instantClass.getMethod("now").invoke(null);
                        expires = instantClass.getMethod("plusSeconds", long.class)
                                .invoke(expires, days * 86_400L);
                        Method expiry = findMethod(builder.getClass(), "expiry", instantClass);
                        if (expiry != null) expiry.invoke(builder, expires);
                    }
                    Object node = findMethod(builder.getClass(), "build").invoke(builder);
                    Object data = findMethod(user.getClass(), "data").invoke(user);
                    Method add = findMethod(data.getClass(), "add", nodeClass);
                    if (add == null) throw new IllegalStateException("LuckPerms UserData.add not found");
                    add.invoke(data, node);
                } catch (Throwable t) {
                    throw new RuntimeException(t);
                }
            };
            Object future = modify.invoke(userManager, id, mutator);
            if (future == null) return false;
            Method get = findMethod(future.getClass(), "get", long.class, java.util.concurrent.TimeUnit.class);
            if (get != null) get.invoke(future, 15L, java.util.concurrent.TimeUnit.SECONDS);
            return true;
        } catch (Throwable t) {
            // LuckPerms API not present or changed; try the command path next
            return false;
        }
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... params) {
        Class<?> c = type;
        while (c != null) {
            try {
                Method m = c.getMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
                for (Class<?> iface : c.getInterfaces()) {
                    try { return iface.getMethod(name, params); } catch (Throwable ignored2) { }
                }
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private static boolean tryLuckPermsCommand(ServerPlayer player, String group, int days) {
        try {
            MinecraftServer server = player.getServer();
            if (server == null || server.getCommands() == null) return false;
            String name = player.getGameProfile().getName();
            String command = days > 0
                    ? "lp user " + name + " parent addtemp " + group + " " + days + "d"
                    : "lp user " + name + " parent add " + group;
            CommandSourceStack source = server.createCommandSourceStack()
                    .withPermission(4)
                    .withSuppressedOutput();
            int result = server.getCommands().performPrefixedCommand(source, command);
            return result > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
