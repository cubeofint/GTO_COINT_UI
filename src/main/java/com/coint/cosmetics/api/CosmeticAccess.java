package com.coint.cosmetics.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.permission.PermissionAPI;
import net.minecraftforge.server.permission.nodes.PermissionNode;
import net.minecraftforge.server.permission.nodes.PermissionTypes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Access control for cosmetics.
 * <p>
 * Ownership lives in {@link CosmeticOwnership} (granted via {@code /cointcosmetics givecos},
 * battle pass, events, shop...). This class only combines it with the always-free items and
 * the staff rank rules. All checks are server-side; the client just renders the result.
 * <p>
 * Default policy: free items are open to everyone, unlocked items are available to their owner,
 * everything else is open to ops and creative players (for testing) and to UUIDs explicitly
 * granted with {@link #grantPremium(UUID)}.
 */
public final class CosmeticAccess {
    private static final Set<UUID> PREMIUM_USERS = new HashSet<>();

    /** Permission-node cache for {@code coint_cosmetics.unlock.<id>} and category nodes. */
    private static final Map<String, PermissionNode<Boolean>> UNLOCK_NODES = new ConcurrentHashMap<>();

    /** LuckPerms wildcard: every cosmetic is usable. */
    private static final PermissionNode<Boolean> UNLOCK_ALL_NODE = unlockNode("*");

    /** Premium cosmetics access without the battle-pass flag. */
    private static final PermissionNode<Boolean> PREMIUM_NODE = new PermissionNode<>(
            "coint_cosmetics", "premium", PermissionTypes.BOOLEAN,
            (player, playerUUID, context) -> false);

    private CosmeticAccess() {
    }

    private static PermissionNode<Boolean> unlockNode(String suffix) {
        return UNLOCK_NODES.computeIfAbsent(suffix, key -> new PermissionNode<>(
                "coint_cosmetics", "unlock." + key, PermissionTypes.BOOLEAN,
                (player, playerUUID, context) -> false));
    }

    private static boolean granted(ServerPlayer player, PermissionNode<Boolean> node) {
        try {
            return Boolean.TRUE.equals(PermissionAPI.getPermission(player, node));
        } catch (Throwable ignored) {
            // a permissions handler must never break the cosmetics menu
            return false;
        }
    }

    /**
     * LuckPerms-driven unlock: {@code coint_cosmetics.unlock.<id>}, its category group
     * ({@code unlock.category.head|body|back|...}) or the global {@code unlock.*}.
     */
    private static boolean hasUnlockPermission(ServerPlayer player, CosmeticItem cosmetic, String id) {
        if (granted(player, UNLOCK_ALL_NODE) || granted(player, unlockNode(id))) {
            return true;
        }
        CosmeticCategory category = cosmetic.category();
        if (category == null) {
            return false;
        }
        if (granted(player, unlockNode("category." + category.id()))) {
            return true;
        }
        String group = categoryGroup(category);
        return !group.equals(category.id()) && granted(player, unlockNode("category." + group));
    }

    /** Menu-level grouping: HEAD_EXTRA/HEAD_FACE are part of "head", body anchors part of "body". */
    private static String categoryGroup(CosmeticCategory category) {
        return switch (category) {
            case HEAD_EXTRA, HEAD_FACE, HEAD_VISOR -> "head";
            case BODY_ANCHOR_1, BODY_ANCHOR_2, BODY_ANCHOR_3 -> "body";
            case MEDAL_ANCHOR -> "medal";
            default -> category.id();
        };
    }

    /** Server-side check: may this player equip the cosmetic? */
    public static boolean canUse(ServerPlayer player, CosmeticItem cosmetic) {
        var key = ForgeRegistries.ITEMS.getKey((net.minecraft.world.item.Item) cosmetic);
        if (key == null) return false;
        String id = key.getPath();
        if (CosmeticOwnership.has(player, id)) {
            return true;
        }
        if (!cosmetic.isPremium()) {
            return true;
        }
        try {
            if (hasUnlockPermission(player, cosmetic, id)) {
                return true;
            }
        } catch (Throwable ignored) {
            // unregistered/dynamic permission nodes must not fail the whole menu
        }
        if (CosmeticOwnership.isSimulated(player)) {
            return false;
        }
        return player.hasPermissions(2) || player.isCreative()
                || PREMIUM_USERS.contains(player.getUUID())
                || granted(player, PREMIUM_NODE);
    }

    /**
     * True when the cosmetic is actually owned/unlocked by this player (or is free), without the
     * OP/creative testing bypass. The menu uses this for its equip/buy state so an admin who has
     * not bought a donate cosmetic still sees "Buy" and the locked card, exactly like a regular
     * player, while {@link #canUse} remains the server-side equip check.
     */
    public static boolean canEquipFromMenu(ServerPlayer player, CosmeticItem cosmetic) {
        var key = ForgeRegistries.ITEMS.getKey((net.minecraft.world.item.Item) cosmetic);
        if (key == null) return false;
        String id = key.getPath();
        if (CosmeticOwnership.has(player, id)) {
            return true;
        }
        if (!cosmetic.isPremium()) {
            return true;
        }
        try {
            if (hasUnlockPermission(player, cosmetic, id)) {
                return true;
            }
        } catch (Throwable ignored) {
            // unregistered/dynamic permission nodes must not fail the whole menu
        }
        if (CosmeticOwnership.isSimulated(player)) {
            return false;
        }
        return PREMIUM_USERS.contains(player.getUUID()) || granted(player, PREMIUM_NODE);
    }

    /** Grant paid cosmetics to a specific player (e.g. after a store purchase). */
    public static void grantPremium(UUID playerId) {
        PREMIUM_USERS.add(playerId);
    }

    public static void revokePremium(UUID playerId) {
        PREMIUM_USERS.remove(playerId);
    }

    /** Registered Forge permission node for staff-only cosmetics. */
    public static final PermissionNode<Boolean> STAFF_NODE = new PermissionNode<>(
            "coint_cosmetics", "staff", PermissionTypes.BOOLEAN,
            (player, playerUUID, context) -> player != null && player.hasPermissions(2));

    /** Staff medal registry ids, in menu order. */
    public static final String[] STAFF_MEDAL_IDS = {
            "medal_admin", "medal_curator", "medal_glmod",
            "medal_moderator", "medal_helper", "medal_trainee"
    };

    /** LuckPerms rank suffix for each medal (matches the group names on GTO). */
    private static final String[] STAFF_MEDAL_RANKS = {
            "admin", "curator", "headmoderator", "moderator", "helper", "trainee"
    };

    /** Staff groups whose LuckPerms weight decides the player's rank. */
    private static final Set<String> STAFF_GROUPS = Set.of(
            "admin", "curator", "headmoderator", "moderator", "helper", "trainee");

    /** Ranks that own every staff medal. */
    private static final Set<String> MEDAL_SEE_ALL = Set.of("admin", "curator");

    private record RankCache(String rank, long at) {}

    private static final Map<UUID, RankCache> RANK_CACHE = new ConcurrentHashMap<>();
    private static final long RANK_TTL_MS = 3000L;

    /** Forget the cached staff rank (called when the menu opens, so promotions apply at once). */
    public static void invalidateRank(UUID id) {
        if (id != null) RANK_CACHE.remove(id);
    }

    /**
     * Highest-weight LuckPerms staff group of the player, or {@code ""} when none is known.
     * Direct and inherited groups are merged, weights come from the LuckPerms group config.
     */
    private static String staffRank(ServerPlayer player) {
        UUID id = player.getUUID();
        long now = System.currentTimeMillis();
        RankCache cached = RANK_CACHE.get(id);
        if (cached != null && now - cached.at() < RANK_TTL_MS) {
            return cached.rank();
        }
        String best = "";
        int bestWeight = Integer.MIN_VALUE;
        int bestPriority = Integer.MIN_VALUE;
        try {
            Set<String> groups = new HashSet<>(
                    com.coint.integration.LuckPermsBridge.groups(id));
            groups.addAll(com.coint.integration.LuckPermsBridge.inheritedGroups(id));
            for (String group : groups) {
                if (group == null) continue;
                String key = group.toLowerCase(java.util.Locale.ROOT);
                if (!STAFF_GROUPS.contains(key)) continue;
                int weight = com.coint.integration.LuckPermsBridge.groupWeight(id, group);
                int priority = rankPriority(key);
                if (weight > bestWeight || (weight == bestWeight && priority > bestPriority)) {
                    bestWeight = weight;
                    bestPriority = priority;
                    best = key;
                }
            }
        } catch (Throwable ignored) {
            return "";
        }
        RANK_CACHE.put(id, new RankCache(best, now));
        return best;
    }

    /** Fallback order when LuckPerms weights are unavailable: curator > admin > headmod > mod > helper > trainee. */
    private static int rankPriority(String rank) {
        return switch (rank) {
            case "curator" -> 6;
            case "admin" -> 5;
            case "headmoderator" -> 4;
            case "moderator" -> 3;
            case "helper" -> 2;
            case "trainee" -> 1;
            default -> 0;
        };
    }

    /** Medal id that belongs to a staff rank. */
    private static String medalForRank(String rank) {
        if (rank == null) return null;
        return switch (rank) {
            case "admin" -> "medal_admin";
            case "curator" -> "medal_curator";
            case "headmoderator" -> "medal_glmod";
            case "moderator" -> "medal_moderator";
            case "helper" -> "medal_helper";
            case "trainee" -> "medal_trainee";
            default -> null;
        };
    }

    /** Permission node cache for each rank (namespace coint_cosmetics, name medal.&lt;rank&gt;). */
    private static final PermissionNode<Boolean>[] MEDAL_NODES = createMedalNodes();

    @SuppressWarnings("unchecked")
    private static PermissionNode<Boolean>[] createMedalNodes() {
        PermissionNode<Boolean>[] nodes = new PermissionNode[STAFF_MEDAL_RANKS.length];
        for (int i = 0; i < STAFF_MEDAL_RANKS.length; i++) {
            final String rank = STAFF_MEDAL_RANKS[i];
            nodes[i] = new PermissionNode<>("coint_cosmetics", "medal." + rank, PermissionTypes.BOOLEAN,
                    (player, uuid, context) -> false); // default; LuckPerms overrides
        }
        return nodes;
    }

    /** All permission nodes to register with Forge (shown by /permissions and LuckPerms editors). */
    public static PermissionNode<Boolean>[] allPermissionNodes() {
        List<PermissionNode<Boolean>> all = new ArrayList<>();
        all.add(STAFF_NODE);
        all.addAll(List.of(MEDAL_NODES));
        all.add(PREMIUM_NODE);
        all.add(UNLOCK_ALL_NODE);
        Set<String> categories = new LinkedHashSet<>();
        for (CosmeticCategory category : CosmeticCategory.values()) {
            categories.add(category.id());
            categories.add(categoryGroup(category));
        }
        for (String category : categories) {
            all.add(unlockNode("category." + category));
        }
        // Per-item nodes: register them too, so permission handlers that validate node names
        // accept dynamic unlock.<id> checks at runtime.
        try {
            for (var item : com.coint.cosmetics.CosmeticMod.allCosmetics()) {
                var key = ForgeRegistries.ITEMS.getKey(item);
                if (key != null && item instanceof CosmeticItem) {
                    all.add(unlockNode(key.getPath()));
                }
            }
        } catch (Throwable ignored) {
            // items may not be registered yet during an early permission gather
        }
        return all.toArray(new PermissionNode[0]);
    }

    /**
     * May this player see / equip a specific staff medal?
     * OP and creative see all staff medals. Otherwise the per-rank node
     * {@code coint_cosmetics.medal.<rank>} (granted via LuckPerms) is checked.
     * Test mode ({@link CosmeticOwnership#toggleSimulated}) disables the OP bypass.
     */
    public static boolean canUseMedal(ServerPlayer player, String medalId) {
        if (CosmeticOwnership.isSimulated(player)) {
            return false;
        }
        // Staff medals are for staff only: OP, an explicit LuckPerms staff group, or an
        // explicitly granted coint_cosmetics.medal.<rank> permission. Creative mode alone
        // does not reveal them (a regular player testing in creative must not see staff cards).
        if (player.hasPermissions(2)) {
            return true;
        }
        String rank = staffRank(player);
        if (rank == null || rank.isBlank()) {
            // No LuckPerms staff group: keep the legacy per-node fallback for custom setups.
            for (int i = 0; i < STAFF_MEDAL_IDS.length; i++) {
                if (STAFF_MEDAL_IDS[i].equals(medalId)) {
                    try {
                        return Boolean.TRUE.equals(PermissionAPI.getPermission(player, MEDAL_NODES[i]));
                    } catch (Throwable ignored) {
                        return false;
                    }
                }
            }
            return false;
        }
        if (MEDAL_SEE_ALL.contains(rank)) {
            return true;
        }
        String own = medalForRank(rank);
        return own != null && own.equals(medalId);
    }
}
