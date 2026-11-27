package com.coint.cosmetics.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.permission.PermissionAPI;
import net.minecraftforge.server.permission.nodes.PermissionNode;
import net.minecraftforge.server.permission.nodes.PermissionTypes;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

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

    private CosmeticAccess() {
    }

    /** Server-side check: may this player equip the cosmetic? */
    public static boolean canUse(ServerPlayer player, CosmeticItem cosmetic) {
        String id = ForgeRegistries.ITEMS.getKey((net.minecraft.world.item.Item) cosmetic).getPath();
        if (CosmeticOwnership.has(player, id)) {
            return true;
        }
        if (!cosmetic.isPremium()) {
            return true;
        }
        if (CosmeticOwnership.isSimulated(player)) {
            return false;
        }
        return player.hasPermissions(2) || player.isCreative() || PREMIUM_USERS.contains(player.getUUID());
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

    /**
     * Whether a player counts as staff. Ops and creative players always qualify; on a server the
     * {@code coint_cosmetics.staff} permission node (provided by e.g. LuckPerms) is checked.
     */
    public static boolean isStaff(ServerPlayer player) {
        return player.hasPermissions(2) || player.isCreative()
                || Boolean.TRUE.equals(PermissionAPI.getPermission(player, STAFF_NODE));
    }

    /** Staff medal registry ids, in menu order. */
    public static final String[] STAFF_MEDAL_IDS = {
            "medal_admin", "medal_curator", "medal_glmod",
            "medal_moderator", "medal_helper", "medal_trainee"
    };

    /** LuckPerms rank suffix for each medal (matches the group names on GTO). */
    private static final String[] STAFF_MEDAL_RANKS = {
            "admin", "curator", "headmoderator", "moderator", "helper", "trainee"
    };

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

    /** All permission nodes to register with Forge. */
    public static PermissionNode<Boolean>[] allPermissionNodes() {
        PermissionNode<Boolean>[] all = new PermissionNode[MEDAL_NODES.length + 1];
        all[0] = STAFF_NODE;
        System.arraycopy(MEDAL_NODES, 0, all, 1, MEDAL_NODES.length);
        return all;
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
        if (player.hasPermissions(2) || player.isCreative()) {
            return true;
        }
        for (int i = 0; i < STAFF_MEDAL_IDS.length; i++) {
            if (STAFF_MEDAL_IDS[i].equals(medalId)) {
                return Boolean.TRUE.equals(PermissionAPI.getPermission(player, MEDAL_NODES[i]));
            }
        }
        return false;
    }
}
