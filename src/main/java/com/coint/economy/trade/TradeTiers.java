package com.coint.economy.trade;

import com.coint.economy.economy.EconomyConfig;
import com.coint.integration.LuckPermsBridge;
import com.coint.ui.leaderboard.FtbRanksBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.permission.PermissionAPI;
import net.minecraftforge.server.permission.nodes.PermissionNode;
import net.minecraftforge.server.permission.nodes.PermissionTypes;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Progression gate for the trading exchanger.
 *
 * <p>The machine can require a GregTech tier (steam → max). A buyer may only purchase when their
 * own tier is at least the required one; each tier above the requirement gives a configured
 * discount. Tier checks go through Forge's {@link PermissionAPI}, so LuckPerms (or any other
 * permission handler) can grant {@code coint_economy.progression.<tier>} to a group.</p>
 */
public final class TradeTiers {
    private static final BigInteger TEN_THOUSAND = BigInteger.valueOf(10_000L);
    private static final Map<String, PermissionNode<Boolean>> NODES = new HashMap<>();

    private TradeTiers() {
    }

    /** Builds the permission nodes once; Forge publishes them via PermissionGatherEvent. */
    public static java.util.Collection<PermissionNode<?>> allNodes() {
        NODES.clear();
        for (String tier : EconomyConfig.tradeTiers()) {
            String id = normalize(tier);
            if (id.isEmpty() || NODES.containsKey(id)) {
                continue;
            }
            NODES.put(id, new PermissionNode<>(
                    "coint_economy", "progression." + id, PermissionTypes.BOOLEAN,
                    (player, uuid, context) -> false));
        }
        return new java.util.ArrayList<>(NODES.values());
    }

    public static String normalize(String tier) {
        return tier == null ? "" : tier.trim().toLowerCase(Locale.ROOT);
    }

    public static int index(String tier) {
        return EconomyConfig.tradeTiers().indexOf(normalize(tier));
    }

    public static String name(int index) {
        List<String> tiers = EconomyConfig.tradeTiers();
        return index >= 0 && index < tiers.size()
                ? tiers.get(index).toUpperCase(Locale.ROOT) : "—";
    }

    /** Consoles unlock at MV; every era above it grants more lots. */
    public static int minConsoleTier() {
        int mv = index("mv");
        return mv < 0 ? 0 : mv;
    }

    /** 8 lots at MV, +4 per era above it, up to the top era. */
    public static int maxLots(ServerPlayer player) {
        int tier = playerTier(player);
        int mv = minConsoleTier();
        if (tier < mv) {
            return 0;
        }
        int top = EconomyConfig.tradeTiers().size() - 1;
        return 8 + 4 * (Math.min(tier, top) - mv);
    }

    /** Highest tier the player holds, or -1 when they hold none. */
    public static int playerTier(ServerPlayer player) {
        if (player == null) {
            return -1;
        }
        // Automation placers (Modular Routers, deployers, formation planes) carry an
        // uninitialised permission capability; never query LuckPerms for them.
        if (player instanceof net.minecraftforge.common.util.FakePlayer) {
            return -1;
        }
        int highest = -1;
        List<String> tiers = EconomyConfig.tradeTiers();
        String prefix = EconomyConfig.tradeTierPermissionPrefix();

        // 1) LuckPerms groups / inherited groups (the server's TIERS track: stone..max).
        // This is the canonical source on servers that assign era groups directly.
        int lp = lpGroupTier(player.getUUID(), tiers);
        if (lp >= 0) highest = Math.max(highest, lp);

        // 2) Explicit Forge/LuckPerms permission nodes coint_economy.progression.<tier>.
        if (!prefix.isBlank()) {
            for (int i = 0; i < tiers.size(); i++) {
                PermissionNode<Boolean> node = node(prefix + tiers.get(i));
                if (node == null) continue;
                try {
                    if (Boolean.TRUE.equals(PermissionAPI.getPermission(player, node))) {
                        highest = Math.max(highest, i);
                    }
                } catch (Throwable ignored) {
                    // LuckPerms may not have its capability ready yet (early ticks / fake players).
                    break;
                }
            }
        }

        // 3) FTB Ranks fallback (packs where ranks replace LuckPerms groups).
        if (highest < 0) {
            for (String key : FtbRanksBridge.keys(player)) {
                int rank = index(key);
                if (rank >= 0) highest = Math.max(highest, rank);
            }
        }

        // 4) Scoreboard team fallback ("/team join MV <nick>").
        if (highest < 0 && EconomyConfig.tradeTiersFromTeam() && player.getTeam() != null) {
            String team = player.getTeam().getName();
            int teamTier = index(team);
            if (teamTier < 0) {
                teamTier = index(team.replaceAll("[^A-Za-z]", ""));
            }
            if (teamTier >= 0) {
                highest = teamTier;
            }
        }

        // 5) Operators only get MAX as a last resort when no era was resolved at all,
        // so a LuckPerms TIERS group always wins for an admin/player.
        if (highest < 0 && EconomyConfig.tradeOperatorsHaveMaxTier() && player.hasPermissions(2)) {
            highest = tiers.size() - 1;
        }
        return highest;
    }

    /** Highest tier found among LuckPerms direct and inherited groups. */
    public static int lpGroupTier(java.util.UUID id, List<String> tiers) {
        if (id == null || tiers == null || tiers.isEmpty()) return -1;
        java.util.Set<String> groups = new java.util.HashSet<>(LuckPermsBridge.groups(id));
        groups.addAll(LuckPermsBridge.inheritedGroups(id));
        int best = -1;
        for (String group : groups) {
            if (group == null || group.isBlank()) continue;
            String key = normalize(group);
            if ("sg".equals(key)) {
                best = Math.max(best, tiers.size() - 1);
                continue;
            }
            int idx = tiers.indexOf(key);
            if (idx >= 0) best = Math.max(best, idx);
        }
        return best;
    }

    /**
     * Guesses the GregTech era of an item: registry path tokens ({@code gtceu:lv_electric_motor})
     * first, then a parenthesised tier in the display name ({@code Электрический мотор (LV)}).
     * Returns an empty string when the item carries no era.
     */
    public static String detect(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id != null) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            String[] tokens = path.split("_");
            String bestTier = "";
            for (String token : tokens) {
                if ("stone".equals(token) || "steam".equals(token)) {
                    // "stone" is too common in ids; "steam" is only a fallback below.
                    continue;
                }
                String tier = normalize(token);
                if (!tier.isEmpty() && index(tier) >= 0
                        && (bestTier.isEmpty() || index(tier) > index(bestTier))) {
                    bestTier = tier;
                }
            }
            // An explicit voltage token always wins: hv_steam_turbine is HV, not STEAM.
            if (!bestTier.isEmpty()) {
                return bestTier;
            }
            for (String token : tokens) {
                if ("steam".equals(token)) {
                    return "steam";
                }
            }
        }
        String name = ItemNames.display(stack).toLowerCase(Locale.ROOT);
        for (String tier : EconomyConfig.tradeTiers()) {
            if (name.contains("(" + tier + ")")) {
                return tier;
            }
        }
        return "";
    }

    private static PermissionNode<Boolean> node(String fullNode) {
        String id = fullNode;
        int dot = id.lastIndexOf('.');
        if (dot >= 0) {
            id = id.substring(dot + 1);
        }
        return NODES.get(normalize(id));
    }

    public static Quote quote(ServerPlayer player, String requiredTierId,
                              long pricePerDeal, int deals) {
        long basePrice = Math.max(0L, pricePerDeal);
        int safeDeals = Math.max(1, deals);
        long baseTotal = Math.multiplyExact(basePrice, safeDeals);
        String required = normalize(requiredTierId);
        int playerIndex = playerTier(player);

        if (required.isEmpty()) {
            return new Quote(Status.UNRESTRICTED, required, -1, playerIndex, 0, baseTotal, baseTotal);
        }
        int requiredIndex = index(required);
        if (requiredIndex < 0) {
            return new Quote(Status.INVALID_REQUIRED_TIER, required, -1, playerIndex, 0,
                    baseTotal, baseTotal);
        }
        if (playerIndex < requiredIndex) {
            return new Quote(Status.BELOW_REQUIRED, required, requiredIndex, playerIndex, 0,
                    baseTotal, baseTotal);
        }
        int discount = EconomyConfig.tradeTierDiscounts()
                ? EconomyConfig.tradeDiscount(playerIndex - requiredIndex) : 0;
        long effective = applyDiscount(baseTotal, discount);
        return new Quote(Status.ELIGIBLE, required, requiredIndex, playerIndex, discount,
                baseTotal, effective);
    }

    /** Applies basis points (3300 = 33 %) with round-up, so the seller never loses a unit. */
    public static long applyDiscount(long baseAmount, int basisPoints) {
        long amount = Math.max(0L, baseAmount);
        int bps = Math.max(0, Math.min(10_000, basisPoints));
        if (amount == 0L || bps == 0) {
            return amount;
        }
        if (bps >= 10_000) {
            return 0L;
        }
        BigInteger numerator = BigInteger.valueOf(amount)
                .multiply(BigInteger.valueOf(10_000L - (long) bps))
                .add(TEN_THOUSAND.subtract(BigInteger.ONE));
        return numerator.divide(TEN_THOUSAND).longValueExact();
    }

    public enum Status {
        UNRESTRICTED,
        ELIGIBLE,
        BELOW_REQUIRED,
        INVALID_REQUIRED_TIER
    }

    public record Quote(Status status, String requiredTierId, int requiredTierIndex,
                        int playerTierIndex, int discountBasisPoints, long baseTotal,
                        long effectiveTotal) {
        public boolean allowed() {
            return status == Status.UNRESTRICTED || status == Status.ELIGIBLE;
        }

        public long discountAmount() {
            return Math.max(0L, baseTotal - effectiveTotal);
        }
    }
}
