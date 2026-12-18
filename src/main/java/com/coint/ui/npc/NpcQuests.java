package com.coint.ui.npc;

import com.coint.ui.data.BpData;
import com.coint.economy.trade.Wallet;
import com.coint.integration.EconomyBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Daily contract boards. Every NPC has its own five hidden slots, its own three picks and its own
 * reset at 00:00 MSK.
 *
 * <p>Contracts may require several lines at once: plain items and/or a fluid amount. Fluids are
 * paid from any container item (cells of every size, drums, universal cells), so the board never
 * forces one specific container.</p>
 */
@Mod.EventBusSubscriber(modid = com.coint.ui.CointUiMod.MOD_ID)
public final class NpcQuests {

    public static final int SLOTS = 5;
    public static final int PICKS = 3;
    /** Premium players may open every card on the board. */
    public static final int PREMIUM_PICKS = 5;
    /** Engineer shop price of one Trade Token: 150 gluons in milli-gluon units. */
    public static final long TRADE_TOKEN_PRICE = 150L * 1000L;
    public static final int TRADE_TOKEN_MAX_QTY = 64;

    private static final String ROOT = "coint_npc";
    private static final String DAY = "day";
    private static final String PICKS_USED = "picks";
    private static final String DONE = "done";
    private static final String DECK = "deck";
    private static final String DECK_POS = "deckPos";
    private static final String DECK_VER = "deckVer";
    /** Bump when the pool changes enough that old rotations should be rebuilt. */
    private static final int DECK_VERSION = 4;
    private static final ZoneId MSK = ZoneId.of("Europe/Moscow");

    public enum Result {
        OK("ok"), NPC("npc"), SLOT("slot"), HIDDEN("hidden"), ALREADY("already"),
        LIMIT("limit"), DONE("done"), TIER("tier"), ITEMS("items"), FLUIDS("fluids"),
        ECONOMY("economy"), NO_FUNDS("nofunds"), FULL("full");

        private final String key;
        Result(String key) { this.key = key; }
        public String key() { return key; }
    }

    private NpcQuests() {}

    /** Admin: regenerate every NPC board right now (fresh 5 hidden slots, 3 picks each). */
    public static void resetContracts(ServerPlayer player) {
        CompoundTag root = root(player);
        for (NpcKind kind : NpcKind.values()) {
            String key = NpcKind.key(kind.id());
            CompoundTag board = new CompoundTag();
            root.put(key, board);
            resetBoard(player, board, LocalDate.now(MSK).toString(), kind.id());
        }
    }

    /** Admin: regenerate one NPC board (known id or a custom admin id). */
    public static void resetContracts(ServerPlayer player, String npcId) {
        CompoundTag root = root(player);
        CompoundTag board = new CompoundTag();
        root.put(NpcKind.key(npcId), board);
        resetBoard(player, board, LocalDate.now(MSK).toString(), npcId);
    }

    /** Admin: regenerate every NPC board for every online player (after editing contracts). */
    public static void resetAllOnline(net.minecraft.server.MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            resetContracts(player);
        }
    }

    /** How many contracts the player has turned in today across the four standard NPCs. */
    public static int doneToday(ServerPlayer player) {
        CompoundTag root = root(player);
        String today = LocalDate.now(MSK).toString();
        int total = 0;
        for (NpcKind kind : NpcKind.values()) {
            CompoundTag board = root.getCompound(NpcKind.key(kind.id()));
            if (today.equals(board.getString(DAY))) {
                total += Integer.bitCount(board.getInt(DONE) & 0x1F);
            }
        }
        return total;
    }

    public static NpcMenuData build(ServerPlayer player, String npcId) {
        CompoundTag board = board(player, npcId);
        ensureDay(player, board, npcId);

        int playerTier = NpcTiers.of(player);
        List<NpcMenuData.Entry> entries = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            CompoundTag slot = board.getCompound("s" + i);
            boolean revealed = slot.getBoolean("revealed");
            if (!revealed) {
                entries.add(new NpcMenuData.Entry(i, "", List.of(),
                        false, false, true, "", 0, 0, "", "", List.of()));
                continue;
            }
            String slotKind = slot.getString("kind");
            String tier = slot.getString("tier");
            int tierIndex = slot.getInt("tierIndex");
            List<NpcContracts.Line> lines = readLines(slot);
            List<NpcIngredient> ingredients = new ArrayList<>(lines.size());
            for (NpcContracts.Line line : lines) {
                int need = line.amount();
                int have = Math.min(countLine(player, line), need);
                ingredients.add(new NpcIngredient(line.itemId(), line.fluidId(), need, have,
                        line.stack() == null ? net.minecraft.world.item.ItemStack.EMPTY : line.stack()));
            }
            boolean done = (board.getInt(DONE) & (1 << i)) != 0;
            boolean tierOk = playerTier < 0 || playerTier >= tierIndex;
            entries.add(new NpcMenuData.Entry(i, slotKind, List.copyOf(ingredients),
                    true, done, tierOk, tier, slot.getInt("xp"), slot.getInt("g"),
                    slot.getString("title"), slot.getString("desc"), readRewards(slot)));
        }
        int picksLeft = Math.max(0, picksTotal(player) - board.getInt(PICKS_USED));
        return new NpcMenuData(npcId, NpcTiers.name(playerTier), playerTier,
                picksLeft, picksTotal(player), entries);
    }

    private static int picksTotal(ServerPlayer player) {
        return com.coint.ui.data.BpData.isPremium(player) ? PREMIUM_PICKS : PICKS;
    }

    public static Result reveal(ServerPlayer player, String npcId, int slot) {
        if (npcNear(player, npcId) == null) return Result.NPC;
        if (slot < 0 || slot >= SLOTS) return Result.SLOT;
        CompoundTag board = board(player, npcId);
        ensureDay(player, board, npcId);
        CompoundTag entry = board.getCompound("s" + slot);
        if (entry.getBoolean("revealed")) return Result.ALREADY;
        if (board.getInt(PICKS_USED) >= picksTotal(player)) return Result.LIMIT;
        entry.putBoolean("revealed", true);
        board.put("s" + slot, entry);
        board.putInt(PICKS_USED, board.getInt(PICKS_USED) + 1);
        return Result.OK;
    }

    public static Result claim(ServerPlayer player, String npcId, int slot) {
        if (npcNear(player, npcId) == null) return Result.NPC;
        if (slot < 0 || slot >= SLOTS) return Result.SLOT;
        CompoundTag board = board(player, npcId);
        ensureDay(player, board, npcId);
        CompoundTag entry = board.getCompound("s" + slot);
        if (!entry.getBoolean("revealed")) return Result.HIDDEN;
        if ((board.getInt(DONE) & (1 << slot)) != 0) return Result.DONE;

        int playerTier = NpcTiers.of(player);
        int tierIndex = entry.getInt("tierIndex");
        if (playerTier >= 0 && playerTier < tierIndex) return Result.TIER;

        List<NpcContracts.Line> lines = readLines(entry);
        if (lines.isEmpty()) return Result.HIDDEN;

        boolean missingFluid = false;
        for (NpcContracts.Line line : lines) {
            boolean enough = countLine(player, line) >= line.amount();
            if (!enough) {
                if (line.fluid()) missingFluid = true;
                else return Result.ITEMS;
            }
        }
        if (missingFluid) return Result.FLUIDS;
        int xp = entry.getInt("xp");
        int g = entry.getInt("g");
        if (g > 0 && !EconomyBridge.available()) return Result.ECONOMY;

        List<NpcContracts.Line> removedLines = new ArrayList<>(lines.size());
        for (NpcContracts.Line line : lines) {
            if (!removeLine(player, line)) {
                giveBackLines(player, removedLines);
                return Result.ITEMS;
            }
            removedLines.add(line);
        }

        if (g > 0 && !EconomyBridge.credit(player.getUUID(), g * 1000L, "contract")) {
            giveBackLines(player, removedLines);
            return Result.ECONOMY;
        }

        if (xp > 0) {
            int gained = BpData.addXp(player, xp, BpData.Source.CONTRACT);
            com.coint.ui.network.BpNetwork.sync(player);
            if (gained > 0) {
                com.coint.ui.network.BpNetwork.fx(player, com.coint.ui.network.BpNetwork.FX_LEVEL_UP);
            }
        }
        giveRewardItems(player, readRewards(entry));
        Wallet.sendState(player);
        com.coint.ui.data.Achievements.add(player,
                com.coint.ui.data.Quests.Metric.CONTRACTS, 1);
        String contractTitle = entry.getString("title");
        if (contractTitle == null || contractTitle.isBlank()) contractTitle = entry.getString("kind");
        if (contractTitle == null || contractTitle.isBlank()) contractTitle = "контракт";
        StringBuilder contractLog = new StringBuilder();
        contractLog.append("Игрок: **").append(player.getGameProfile().getName()).append("**\n")
                .append("NPC: `").append(npcId).append("`\n")
                .append("Контракт: **").append(contractTitle).append("**\n")
                .append("Условия:\n");
        int shown = 0;
        for (NpcContracts.Line line : lines) {
            if (shown >= 10) {
                contractLog.append("• … ещё ").append(lines.size() - shown).append("\n");
                break;
            }
            contractLog.append("• ").append(conditionText(line)).append("\n");
            shown++;
        }
        contractLog.append("Награда: +").append(xp).append(" XP")
                .append(g > 0 ? ", +" + g + " G" : "");
        com.coint.ui.discord.DiscordLog.quests("Контракт NPC выполнен", contractLog.toString());
        board.putInt(DONE, board.getInt(DONE) | (1 << slot));
        return Result.OK;
    }

    /**
     * Engineer-only shop purchase: buys 1..64 Trade Tokens for 150 gluons each.
     * The balance is checked, space is verified before the ledgered debit and the token stack
     * is placed into the main inventory (offhand is never used by {@code Inventory#add}).
     */
    public static Result buyToken(ServerPlayer player, String npcId, int quantity) {
        if (player == null) return Result.NPC;
        NpcEntity npc = npcNear(player, npcId);
        if (npc == null || !NpcKind.ENGINEER.matches(npc.getNpcId())) return Result.NPC;
        int qty = Math.max(1, Math.min(TRADE_TOKEN_MAX_QTY, quantity));
        if (!EconomyBridge.available()) return Result.ECONOMY;
        Item token = com.coint.economy.trade.TradeRegistry.TRADE_TOKEN.get();
        long cost = TRADE_TOKEN_PRICE * qty;
        if (EconomyBridge.balance(player.getUUID()) < cost) return Result.NO_FUNDS;
        if (!canFitToken(player, token, qty)) return Result.FULL;
        if (!EconomyBridge.debit(player.getUUID(), cost, "token_purchase")) {
            return Result.NO_FUNDS;
        }
        ItemStack stack = new ItemStack(token, qty);
        if (!player.getInventory().add(stack)) {
            EconomyBridge.credit(player.getUUID(), cost, "token_purchase-refund");
            return Result.FULL;
        }
        player.containerMenu.broadcastChanges();
        if (player.inventoryMenu != player.containerMenu) {
            player.inventoryMenu.broadcastChanges();
        }
        Wallet.sendState(player);
        com.coint.ui.discord.DiscordLog.economy("Покупка торгового токена",
                "Покупатель: **" + player.getGameProfile().getName() + "**\n"
                        + "Токенов: " + qty + "\n"
                        + "Сумма: **" + com.coint.economy.economy.GluonMath.format(cost) + " G**");
        return Result.OK;
    }

    /** Mirrors the slots vanilla {@code Inventory#add} uses (main 36 slots, not offhand). */
    private static boolean canFitToken(ServerPlayer player, Item item, int count) {
        if (item == null || count <= 0) return false;
        int max = Math.min(64, new ItemStack(item).getMaxStackSize());
        int left = count;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.items.size() && left > 0; i++) {
            ItemStack stack = inv.items.get(i);
            if (stack.isEmpty()) {
                left -= max;
            } else if (stack.is(item)) {
                left -= Math.max(0, stack.getMaxStackSize() - stack.getCount());
            }
        }
        return left <= 0;
    }

    public static NpcEntity npcNear(ServerPlayer player, String npcId) {
        if (player == null || npcId == null) return null;
        return player.serverLevel()
                .getEntitiesOfClass(NpcEntity.class, player.getBoundingBox().inflate(8.0D),
                        npc -> npcId.equalsIgnoreCase(npc.getNpcId()))
                .stream().findFirst().orElse(null);
    }

    /* --------------------------------------------------------------- day */

    private static void ensureDay(ServerPlayer player, CompoundTag board, String npcId) {
        String today = LocalDate.now(MSK).toString();
        if (!today.equals(board.getString(DAY)) || !board.contains("s0", Tag.TAG_COMPOUND)
                || !board.contains(DECK, Tag.TAG_LIST)
                || board.getInt(DECK_VER) != DECK_VERSION
                || !validBoard(board)) {
            resetBoard(player, board, today, npcId);
        }
    }

    /** A board generated by an older version (single item) is rebuilt once after the update. */
    private static boolean validBoard(CompoundTag board) {
        for (int i = 0; i < SLOTS; i++) {
            CompoundTag slot = board.getCompound("s" + i);
            if (!slot.contains("ing", Tag.TAG_LIST)) return false;
            List<NpcContracts.Line> lines = readLines(slot);
            if (lines.isEmpty()) return false;
            for (NpcContracts.Line line : lines) {
                if (line.fluid() ? !NpcContracts.fluidExists(line.fluidId())
                        : !NpcContracts.itemExists(line.itemId())) {
                    return false;
                }
            }
            if (slot.getInt("xp") < 0 || slot.getInt("g") < 0) return false;
        }
        return true;
    }

    private static NpcContracts.Proto fallbackProto(int era) {
        int stone = NpcTiers.index("stone");
        if (stone < 0) stone = 0;
        int steam = NpcTiers.index("steam");
        if (steam < 0) steam = stone + 1;
        if (era <= steam && NpcContracts.itemExists("minecraft:cobblestone")) {
            return new NpcContracts.Proto("stone_rock",
                    List.of(new NpcContracts.Line("minecraft:cobblestone", "", 64)),
                    45, 20, "STONE", stone);
        }
        int lv = lvIndex();
        if (NpcContracts.itemExists("gtceu:lv_electric_motor")) {
            return new NpcContracts.Proto("motor",
                    List.of(new NpcContracts.Line("gtceu:lv_electric_motor", "", 8)),
                    100, 50, "LV", lv);
        }
        return new NpcContracts.Proto("geo_stone",
                List.of(new NpcContracts.Line("minecraft:stone", "", 64)),
                60, 30, "LV", lv);
    }

    /** Stable identity of a generated contract, used by the no-repeat deck. */
    private static String signature(NpcContracts.Proto proto) {
        StringBuilder sb = new StringBuilder(proto.kind());
        sb.append('|').append(proto.title()).append('|').append(proto.xp())
                .append(':').append(proto.g());
        for (NpcContracts.Line line : proto.lines()) {
            sb.append('|').append(line.itemId())
                    .append(':').append(line.fluidId() == null ? "" : line.fluidId())
                    .append(':').append(line.amount());
        }
        for (net.minecraft.world.item.ItemStack reward : proto.rewardItems()) {
            sb.append('|').append(reward.getItem()).append(':').append(reward.getCount());
        }
        return sb.toString();
    }

    private static List<String> readDeck(CompoundTag board) {
        List<String> out = new ArrayList<>();
        if (!board.contains(DECK, Tag.TAG_LIST)) return out;
        ListTag tag = board.getList(DECK, Tag.TAG_STRING);
        for (int i = 0; i < tag.size(); i++) out.add(tag.getString(i));
        return out;
    }

    private static ListTag toDeckTag(List<String> deck) {
        ListTag tag = new ListTag();
        for (String sig : deck) tag.add(StringTag.valueOf(sig));
        return tag;
    }

    private static void resetBoard(ServerPlayer player, CompoundTag board, String today, String npcId) {
        int playerTier = NpcTiers.of(player);
        int lv = lvIndex();
        int start = playerTier < 0 ? lv : playerTier;

        List<NpcContracts.Proto> pool = new ArrayList<>(
                ContractStore.offers(NpcKind.of(npcId), start));
        Map<String, NpcContracts.Proto> bySig = new LinkedHashMap<>();
        for (NpcContracts.Proto proto : pool) {
            bySig.putIfAbsent(signature(proto), proto);
        }
        if (bySig.isEmpty()) {
            NpcContracts.Proto fallback = fallbackProto(start);
            bySig.put(signature(fallback), fallback);
        }

        // The deck holds the remaining signatures of the current no-repeat cycle. Every deal
        // samples from it with era weights, so lower-era contracts become rarer at HV+.
        List<String> remaining = readDeck(board);
        if (board.getInt(DECK_VER) != DECK_VERSION || remaining.isEmpty()) {
            remaining = new ArrayList<>(bySig.keySet());
        } else {
            remaining.removeIf(sig -> !bySig.containsKey(sig));
            for (String sig : bySig.keySet()) {
                if (!remaining.contains(sig)) remaining.add(sig);
            }
            if (remaining.isEmpty()) remaining.addAll(bySig.keySet());
        }

        List<NpcContracts.Proto> chosen = new ArrayList<>(SLOTS);
        Set<String> usedSigs = new HashSet<>();
        Set<String> usedKinds = new HashSet<>();
        while (chosen.size() < SLOTS && !remaining.isEmpty()) {
            List<String> candidates = candidateSigs(remaining, bySig, usedSigs, usedKinds, true);
            if (candidates.isEmpty()) {
                candidates = candidateSigs(remaining, bySig, usedSigs, usedKinds, false);
            }
            if (candidates.isEmpty()) break;
            String sig = pickWeighted(candidates, bySig, playerTier);
            NpcContracts.Proto proto = bySig.get(sig);
            if (proto == null) {
                remaining.remove(sig);
                continue;
            }
            chosen.add(proto);
            usedSigs.add(sig);
            usedKinds.add(proto.kind());
            remaining.remove(sig);
        }
        if (chosen.isEmpty()) {
            chosen.add(bySig.values().iterator().next());
        }
        while (chosen.size() < SLOTS) {
            chosen.add(chosen.get(chosen.size() % chosen.size()));
        }
        board.put(DECK, toDeckTag(remaining));
        board.putInt(DECK_VER, DECK_VERSION);
        board.putInt(DECK_POS, 0);

        for (int i = 0; i < SLOTS; i++) {
            NpcContracts.Proto proto = chosen.get(i);
            CompoundTag slot = new CompoundTag();
            slot.putString("kind", proto.kind());
            slot.putString("tier", proto.tier());
            slot.putInt("tierIndex", proto.tierIndex());
            slot.putInt("xp", proto.xp());
            slot.putInt("g", proto.g());
            slot.putString("title", proto.title() == null ? "" : proto.title());
            slot.putString("desc", proto.description() == null ? "" : proto.description());
            slot.putBoolean("revealed", false);
            ListTag list = new ListTag();
            for (NpcContracts.Line line : proto.lines()) {
                CompoundTag ing = new CompoundTag();
                ing.putString("item", line.itemId());
                ing.putString("fluid", line.fluidId() == null ? "" : line.fluidId());
                ing.putInt("n", line.amount());
                ing.putString("snbt", NpcContracts.snbt(
                        line.stack() == null ? net.minecraft.world.item.ItemStack.EMPTY
                                : line.stack().copyWithCount(1)));
                list.add(ing);
            }
            slot.put("ing", list);
            ListTag rewards = new ListTag();
            for (net.minecraft.world.item.ItemStack reward : proto.rewardItems()) {
                if (reward == null || reward.isEmpty()) continue;
                CompoundTag tag = new CompoundTag();
                reward.save(tag);
                rewards.add(tag);
            }
            slot.put("rew", rewards);
            board.put("s" + i, slot);
        }
        board.putString(DAY, today);
        board.putInt(PICKS_USED, 0);
        board.putInt(DONE, 0);
    }

    private static List<String> candidateSigs(List<String> remaining,
                                              Map<String, NpcContracts.Proto> bySig,
                                              Set<String> usedSigs, Set<String> usedKinds,
                                              boolean requireNewKind) {
        List<String> out = new ArrayList<>();
        for (String sig : remaining) {
            if (usedSigs.contains(sig)) continue;
            NpcContracts.Proto proto = bySig.get(sig);
            if (proto == null) continue;
            if (requireNewKind && usedKinds.contains(proto.kind())) continue;
            out.add(sig);
        }
        return out;
    }

    /**
     * Weighted pick inside one board deal. Aggregate weight is assigned per era (geometric by
     * era gap), then divided by the number of candidate contracts of that era, so a large old-era
     * pool cannot drown the player's current era. From HV onwards the decay gets steeper with
     * every player era, lowering the chance of lower-era contracts.
     */
    private static String pickWeighted(List<String> candidates,
                                       Map<String, NpcContracts.Proto> bySig, int playerTier) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (String sig : candidates) {
            NpcContracts.Proto proto = bySig.get(sig);
            if (proto == null) continue;
            counts.merge(proto.tierIndex(), 1, Integer::sum);
        }
        double[] weights = new double[candidates.size()];
        double total = 0D;
        for (int i = 0; i < candidates.size(); i++) {
            NpcContracts.Proto proto = bySig.get(candidates.get(i));
            if (proto == null) continue;
            int gap = playerTier < 0 ? 0 : Math.max(0, playerTier - proto.tierIndex());
            double eraWeight = eraTotalWeight(playerTier, gap);
            double w = eraWeight / Math.max(1, counts.getOrDefault(proto.tierIndex(), 1));
            weights[i] = w;
            total += w;
        }
        if (total <= 0D) return candidates.get(0);
        double roll = java.util.concurrent.ThreadLocalRandom.current().nextDouble(total);
        for (int i = 0; i < candidates.size(); i++) {
            roll -= weights[i];
            if (roll <= 0D) return candidates.get(i);
        }
        return candidates.get(candidates.size() - 1);
    }

    private static double eraTotalWeight(int playerTier, int gap) {
        if (playerTier < 0 || gap <= 0) return 1D;
        int hv = NpcTiers.index("hv");
        if (hv < 0) hv = 5;
        double decay;
        if (playerTier < hv) {
            decay = 0.55D;
        } else {
            decay = Math.max(0.10D, 0.48D - 0.055D * (playerTier - hv));
        }
        return Math.pow(decay, gap);
    }

    /* ------------------------------------------------------------ storage */

    private static List<NpcContracts.Line> readLines(CompoundTag slot) {
        if (!slot.contains("ing", Tag.TAG_LIST)) return List.of();
        ListTag list = slot.getList("ing", Tag.TAG_COMPOUND);
        List<NpcContracts.Line> lines = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag ing = list.getCompound(i);
            String item = ing.getString("item");
            String fluid = ing.getString("fluid");
            int amount = ing.getInt("n");
            if (amount <= 0 || item.isBlank()) continue;
            net.minecraft.world.item.ItemStack stack = ContractStore.parseStack(ing.getString("snbt"));
            lines.add(new NpcContracts.Line(item, fluid, amount, stack));
        }
        return lines;
    }

    private static List<net.minecraft.world.item.ItemStack> readRewards(CompoundTag slot) {
        if (!slot.contains("rew", Tag.TAG_LIST)) return List.of();
        ListTag list = slot.getList("rew", Tag.TAG_COMPOUND);
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            net.minecraft.world.item.ItemStack stack =
                    net.minecraft.world.item.ItemStack.of(list.getCompound(i));
            if (stack != null && !stack.isEmpty()) out.add(stack);
        }
        return out;
    }

    /* --------------------------------------------------------------- items */

    private static Item item(String id) {
        if (id == null || id.isBlank()) return null;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item == Items.AIR ? null : item;
    }

    private static int countItem(Player player, String id) {
        Item item = item(id);
        if (item == null) return 0;
        int total = 0;
        Inventory inv = player.getInventory();
        for (ItemStack stack : inv.items) {
            if (stack.is(item)) total += stack.getCount();
        }
        for (ItemStack stack : inv.offhand) {
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static boolean removeItem(Player player, Item item, int amount) {
        int left = amount;
        Inventory inv = player.getInventory();
        for (ItemStack stack : inv.items) {
            if (left <= 0) break;
            if (!stack.is(item)) continue;
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
        for (ItemStack stack : inv.offhand) {
            if (left <= 0) break;
            if (!stack.is(item)) continue;
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
        inv.setChanged();
        return left == 0;
    }

    private static int countLine(Player player, NpcContracts.Line line) {
        if (line.fluid()) return countFluid(player, line.fluidId());
        ItemStack template = line.stack();
        if (template != null && !template.isEmpty()) {
            return countStack(player, template);
        }
        return countItem(player, line.itemId());
    }

    private static boolean removeLine(Player player, NpcContracts.Line line) {
        if (line.fluid()) {
            if (countFluid(player, line.fluidId()) < line.amount()) return false;
            int taken = takeFluid(player, line.fluidId(), line.amount());
            if (taken < line.amount()) {
                if (taken > 0) giveBackFluid(player, line.fluidId(), taken);
                return false;
            }
            return true;
        }
        ItemStack template = line.stack();
        if (template != null && !template.isEmpty()) {
            if (countStack(player, template) < line.amount()) return false;
            return removeStack(player, template, line.amount());
        }
        Item item = item(line.itemId());
        if (item == null || countItem(player, line.itemId()) < line.amount()) return false;
        return removeItem(player, item, line.amount());
    }

    private static int countStack(Player player, ItemStack template) {
        int total = 0;
        Inventory inv = player.getInventory();
        for (ItemStack stack : inv.items) {
            if (ItemStack.isSameItemSameTags(stack, template)) total += stack.getCount();
        }
        for (ItemStack stack : inv.offhand) {
            if (ItemStack.isSameItemSameTags(stack, template)) total += stack.getCount();
        }
        return total;
    }

    private static boolean removeStack(Player player, ItemStack template, int amount) {
        int left = amount;
        Inventory inv = player.getInventory();
        for (ItemStack stack : inv.items) {
            if (left <= 0) break;
            if (!ItemStack.isSameItemSameTags(stack, template)) continue;
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
        for (ItemStack stack : inv.offhand) {
            if (left <= 0) break;
            if (!ItemStack.isSameItemSameTags(stack, template)) continue;
            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }
        inv.setChanged();
        return left == 0;
    }

    private static void giveRewardItems(Player player, List<ItemStack> rewards) {
        for (ItemStack reward : rewards) {
            if (reward == null || reward.isEmpty()) continue;
            ItemStack copy = reward.copy();
            if (!player.getInventory().add(copy)) player.drop(copy, false);
        }
    }

    /* -------------------------------------------------------------- fluids */

    private static Fluid fluid(String id) {
        if (id == null || id.isBlank()) return null;
        ResourceLocation key = new ResourceLocation(id);
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(key);
        if (fluid == null || !key.equals(ForgeRegistries.FLUIDS.getKey(fluid))) return null;
        return fluid;
    }

    private static int countFluid(Player player, String fluidId) {
        Fluid fluid = fluid(fluidId);
        if (fluid == null) return 0;
        long total = 0L;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            int per = drainable(stack, fluid);
            if (per <= 0) continue;
            total += (long) per * stack.getCount();
            if (total >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        }
        return (int) total;
    }

    private static int drainable(ItemStack stack, Fluid fluid) {
        if (stack.isEmpty()) return 0;
        ItemStack probe = stack.copyWithCount(1);
        IFluidHandlerItem handler = probe.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
                .resolve().orElse(null);
        if (handler == null) return 0;
        FluidStack sim = handler.drain(new FluidStack(fluid, Integer.MAX_VALUE),
                IFluidHandler.FluidAction.SIMULATE);
        return sim.isEmpty() ? 0 : sim.getAmount();
    }

    /**
     * Drains fluid from any container items in the inventory. A single large tank item can cover
     * the whole contract; small cells are consumed one by one.
     */
    private static int takeFluid(Player player, String fluidId, int amount) {
        Fluid fluid = fluid(fluidId);
        if (fluid == null) return 0;
        int left = amount;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            // A slot may hold a stack of small cells; keep draining it until it is empty.
            for (int guard = 0; guard < 4096 && left > 0; guard++) {
                ItemStack stack = inv.getItem(i);
                if (stack.isEmpty()) break;
                int have = drainable(stack, fluid);
                if (have <= 0) break;

                ItemStack one = stack.copyWithCount(1);
                IFluidHandlerItem handler = one.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
                        .resolve().orElse(null);
                if (handler == null) break;
                FluidStack drained = handler.drain(new FluidStack(fluid, Math.min(left, have)),
                        IFluidHandler.FluidAction.EXECUTE);
                if (drained.isEmpty()) break;
                left -= drained.getAmount();

                ItemStack out = handler.getContainer();
                stack.shrink(1);
                if (out.isEmpty()) continue;
                if (stack.isEmpty()) {
                    inv.setItem(i, out);
                } else if (!inv.add(out)) {
                    player.drop(out, false);
                }
            }
        }
        inv.setChanged();
        return amount - left;
    }

    /** Best-effort rollback: refill containers with what was just taken. */
    private static void giveBackFluid(Player player, String fluidId, int amount) {
        Fluid fluid = fluid(fluidId);
        if (fluid == null) return;
        int left = amount;
        int guard = 0;
        while (left > 0 && guard++ < 256) {
            String cellId = NpcContracts.cellFor(left);
            Item item = item(cellId);
            if (item == null) return;
            ItemStack stack = new ItemStack(item);
            IFluidHandlerItem handler = stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
                    .resolve().orElse(null);
            if (handler == null) return;
            int filled = handler.fill(new FluidStack(fluid, left), IFluidHandler.FluidAction.EXECUTE);
            if (filled <= 0) return;
            ItemStack out = handler.getContainer();
            if (!player.getInventory().add(out)) player.drop(out, false);
            left -= filled;
        }
    }

    private static void giveBackLines(Player player, List<NpcContracts.Line> lines) {
        for (NpcContracts.Line line : lines) {
            if (line.fluid()) {
                giveBackFluid(player, line.fluidId(), line.amount());
                continue;
            }
            ItemStack stack = line.stack();
            if (stack == null || stack.isEmpty()) {
                Item item = item(line.itemId());
                if (item == null) continue;
                stack = new ItemStack(item, line.amount());
            } else {
                stack = stack.copy();
                stack.setCount(Math.max(1, line.amount()));
            }
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    /* --------------------------------------------------------------- nbt */

    private static CompoundTag board(Player player, String npcId) {
        CompoundTag root = root(player);
        String key = NpcKind.key(npcId);
        if (!root.contains(key, Tag.TAG_COMPOUND)) root.put(key, new CompoundTag());
        return root.getCompound(key);
    }

    private static CompoundTag root(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(ROOT, Tag.TAG_COMPOUND)) data.put(ROOT, new CompoundTag());
        return data.getCompound(ROOT);
    }

    private static int lvIndex() {
        int lv = NpcTiers.index("lv");
        return lv < 0 ? 0 : lv;
    }

    private static String conditionText(NpcContracts.Line line) {
        if (line.fluid()) {
            String id = line.fluidId();
            String name = id;
            try {
                net.minecraft.resources.ResourceLocation rl =
                        net.minecraft.resources.ResourceLocation.tryParse(id);
                net.minecraft.world.level.material.Fluid fluid =
                        net.minecraftforge.registries.ForgeRegistries.FLUIDS.getValue(rl);
                if (fluid != null) {
                    name = new net.minecraftforge.fluids.FluidStack(fluid,
                            Math.max(1, line.amount())).getDisplayName().getString();
                }
            } catch (Throwable ignored) {
            }
            return line.amount() + " mB **" + name + "** (`" + id + "`)";
        }
        net.minecraft.world.item.ItemStack stack = line.stack();
        String name = stack != null && !stack.isEmpty()
                ? com.coint.economy.trade.ItemNames.display(stack)
                : line.itemId();
        return line.amount() + " × **" + name + "** (`" + line.itemId() + "`)";
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer to)) return;
        CompoundTag original = event.getOriginal().getPersistentData();
        if (original.contains(ROOT, Tag.TAG_COMPOUND)) {
            to.getPersistentData().put(ROOT, original.getCompound(ROOT).copy());
        }
    }
}
