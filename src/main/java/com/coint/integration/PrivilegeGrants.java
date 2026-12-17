package com.coint.integration;

import com.coint.ui.CointUiMod;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.playerinfo.Privilege;
import com.coint.ui.playerinfo.PrivilegeOverrides;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Grants a paid privilege (LuckPerms group) to a player, optionally for a limited number of days.
 *
 * <p>The main path is LuckPerms: first through its Java API (works with local LuckPerms and
 * LuckPerms-compatible providers), then by dispatching the standard {@code /lp parent addtemp}
 * command. When LuckPerms is unavailable (dev/test single-player) the local privilege override is
 * updated instead so the reward still activates in the COINT profile UI.</p>
 *
 * <p>Repeated drops of the same privilege extend an active temporary node: the new expiry is
 * {@code max(now, currentExpiry) + days}, so 30d + 30d = 60d instead of two parallel nodes.</p>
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
            // written through UserManager.modifyUser(uuid, user -> ...). Repeated grants extend the
            // latest active temp node instead of creating a parallel one.
            java.util.function.Consumer<Object> mutator = user -> {
                try {
                    Instant now = Instant.now();
                    Object data = findMethod(user.getClass(), "data").invoke(user);
                    List<Object> nodes = readNodes(user, data);
                    boolean permanent = false;
                    Instant latest = null;
                    for (Object node : nodes) {
                        if (!isGroupNode(node, group) || isNegated(node)) continue;
                        Instant expiry = nodeExpiry(node);
                        if (expiry == null) {
                            permanent = true;
                        } else if (latest == null || expiry.isAfter(latest)) {
                            latest = expiry;
                        }
                    }
                    // A permanent grant already covers any temporary drop.
                    if (permanent) return;
                    Instant newExpiry = null;
                    if (days > 0) {
                        Instant base = latest != null && latest.isAfter(now) ? latest : now;
                        newExpiry = base.plusSeconds(days * 86_400L);
                    }

                    Object builder = findMethod(inheritanceClass, "builder", String.class)
                            .invoke(null, group);
                    if (newExpiry != null) {
                        Object expires = instantClass.getMethod("ofEpochSecond", long.class)
                                .invoke(null, newExpiry.getEpochSecond());
                        Method expiry = findMethod(builder.getClass(), "expiry", instantClass);
                        if (expiry != null) expiry.invoke(builder, expires);
                    }
                    Object node = findMethod(builder.getClass(), "build").invoke(builder);

                    // Remove obsolete temporary nodes of this same group so only one remains.
                    Method remove = findMethod(data.getClass(), "remove", nodeClass);
                    if (remove != null) {
                        for (Object old : nodes) {
                            if (!isGroupNode(old, group)) continue;
                            if (nodeExpiry(old) == null) continue;
                            try {
                                remove.invoke(data, old);
                            } catch (Throwable ignored) {
                                // best effort cleanup; the new node already has the later expiry
                            }
                        }
                    }

                    Method add = findMethod(data.getClass(), "add", nodeClass);
                    if (add == null) throw new IllegalStateException("LuckPerms UserData.add not found");
                    add.invoke(data, node);
                    CointUiMod.LOGGER.info("[Privilege] {} {}",
                            newExpiry == null ? "granted permanently:" : "granted/extended until " + newExpiry + ":",
                            group);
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

    /** Reads the user's nodes across LuckPerms API shapes (NodeMap/Collection/Map). */
    private static List<Object> readNodes(Object user, Object data) {
        List<Object> out = new ArrayList<>();
        collectNodes(invokeNoArg(user, "getNodes"), out, 0);
        if (out.isEmpty() && data != null) collectNodes(invokeNoArg(data, "getNodes"), out, 0);
        return out;
    }

    private static void collectNodes(Object raw, List<Object> out, int depth) {
        if (raw == null || depth > 2) return;
        if (isNode(raw)) {
            out.add(raw);
            return;
        }
        if (raw instanceof Map<?, ?> map) {
            for (Object key : map.keySet()) collectNodes(key, out, depth + 1);
            for (Object value : map.values()) collectNodes(value, out, depth + 1);
            return;
        }
        if (raw instanceof Iterable<?> iterable) {
            for (Object item : iterable) collectNodes(item, out, depth + 1);
            return;
        }
        Object collection = invokeNoArg(raw, "toCollection");
        if (collection == null) collection = invokeNoArg(raw, "toSet");
        if (collection != null && collection != raw) collectNodes(collection, out, depth + 1);
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) return null;
        try {
            Method method = findMethod(target.getClass(), name);
            return method == null ? null : method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isNode(Object value) {
        if (value == null) return false;
        try {
            return findMethod(value.getClass(), "getKey") != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String nodeKey(Object node) {
        Object value = invokeNoArg(node, "getKey");
        return value == null ? "" : value.toString();
    }

    private static boolean isGroupNode(Object node, String group) {
        String key = nodeKey(node);
        if (key.isEmpty()) return false;
        String wanted = "group." + group;
        return key.equalsIgnoreCase(wanted) || key.equalsIgnoreCase(group);
    }

    private static boolean isNegated(Object node) {
        Object value = invokeNoArg(node, "getValue");
        return value instanceof Boolean bool && !bool;
    }

    private static Instant nodeExpiry(Object node) {
        Object value = invokeNoArg(node, "getExpiry");
        return value instanceof Instant instant ? instant : null;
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
