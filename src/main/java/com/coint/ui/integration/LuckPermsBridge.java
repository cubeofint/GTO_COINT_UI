package com.coint.ui.integration;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * LuckPerms bridge: the API is optional, so it is reached through reflection and every failure
 * simply yields no groups (the card then shows the free tier or Premium).
 */
public final class LuckPermsBridge {
    private LuckPermsBridge() {}

    /** Primary group plus directly assigned group nodes; empty when LuckPerms is absent. */
    public static Set<String> groups(UUID id) {
        Set<String> out = new HashSet<>();
        if (id == null) return out;
        try {
            Object user = user(id);
            if (user == null) return out;

            Object primary = user.getClass().getMethod("getPrimaryGroup").invoke(user);
            if (primary instanceof String group && !group.isBlank()) out.add(group);

            Object nodes = user.getClass().getMethod("getNodes").invoke(user);
            if (nodes instanceof Collection<?> collection) {
                for (Object node : collection) {
                    try {
                        Object key = node.getClass().getMethod("getKey").invoke(node);
                        if (key instanceof String text && text.startsWith("group.")) {
                            out.add(text.substring("group.".length()));
                        }
                    } catch (Throwable ignored) { }
                }
            }
        } catch (Throwable ignored) {
            // LuckPerms not installed or API shape changed
        }
        return out;
    }

    /** Groups inherited through parents; used when a track group is inherited, not direct. */
    public static Set<String> inheritedGroups(UUID id) {
        Set<String> out = new HashSet<>();
        if (id == null) return out;
        try {
            Object user = user(id);
            if (user == null) return out;
            Class<?> queryClass = Class.forName("net.luckperms.api.query.QueryOptions");
            Object options = queryClass.getMethod("defaultContextualOptions").invoke(null);
            Object groups = user.getClass().getMethod("getInheritedGroups", queryClass)
                    .invoke(user, options);
            if (groups instanceof Collection<?> collection) {
                for (Object group : collection) {
                    try {
                        Object name = group.getClass().getMethod("getName").invoke(group);
                        if (name instanceof String text && !text.isBlank()) out.add(text);
                    } catch (Throwable ignored) { }
                }
            }
        } catch (Throwable ignored) {
            // older LuckPerms / API change
        }
        return out;
    }

    private static Object api() throws Exception {
        Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
        return provider.getMethod("get").invoke(null);
    }

    private static Object user(UUID id) throws Exception {
        Object api = api();
        Object userManager = api.getClass().getMethod("getUserManager").invoke(api);
        return userManager.getClass().getMethod("getUser", UUID.class).invoke(userManager, id);
    }

    /** Configured weight of a LuckPerms group, {@code 0} when unknown or LP is absent. */
    public static int groupWeight(UUID id, String group) {
        if (group == null || group.isBlank()) return 0;
        try {
            Object api = api();
            Object manager = api.getClass().getMethod("getGroupManager").invoke(api);
            Object loaded = manager.getClass().getMethod("getGroup", String.class)
                    .invoke(manager, group);
            if (loaded == null) {
                // loadGroup is async in LP5 but returns a CompletableFuture; getGroup is enough
                // for groups that were already loaded by inheritance.
                return 0;
            }
            Object weight = loaded.getClass().getMethod("getWeight").invoke(loaded);
            return weight instanceof Integer value ? value : 0;
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
