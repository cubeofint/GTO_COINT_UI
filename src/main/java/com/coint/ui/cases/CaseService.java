package com.coint.ui.cases;

import com.coint.integration.CosmeticGrants;
import com.coint.integration.PrivilegeGrants;
import com.coint.ui.CointUiMod;
import com.coint.ui.network.CaseNetwork;
import com.coint.ui.playerinfo.Privilege;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Server-side case opening: weighted roll, inventory check, grant and reel generation. */
public final class CaseService {
    public static final int REEL_SIZE = 45;
    public static final int RESULT_INDEX = 40;
    /** Opens without a legendary before the next one is guaranteed. */
    public static final int GUARANTEE_OPENS = 10;

    private record Pending(String caseId, CaseDefinition.Reward pick, ItemStack reward, boolean mystical) {
    }

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private CaseService() {
    }

    public static void open(ServerPlayer player, String caseId) {
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (def == null) {
            CaseNetwork.error(player, "Кейс не найден.");
            return;
        }
        if (PENDING.containsKey(player.getUUID())) {
            CaseNetwork.error(player, "Сначала забери предыдущую награду.");
            return;
        }
        int owned = CaseInventory.count(player, def.id);
        if (owned <= 0) {
            CaseNetwork.error(player, "У тебя нет кейсов «" + def.name + "».");
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int pity = CaseInventory.pity(player, def.id);
        boolean guarantee = hasLegendary(def) && pity >= GUARANTEE_OPENS - 1;
        CaseDefinition.Reward picked = guarantee ? pickLegendary(def, random) : null;
        boolean guaranteed = picked != null;
        if (picked == null) picked = def.pick(random);
        if (picked == null) {
            CaseNetwork.error(player, "У кейса пустой пул наград.");
            return;
        }
        boolean inventoryReward = CaseCatalog.KIND_ITEM.equals(CaseCatalog.rewardKind(picked));
        int amount = inventoryReward ? def.amountFor(picked, random) : 1;
        ItemStack reward = CaseCatalog.stack(picked, amount);
        if (reward.isEmpty()) {
            CaseNetwork.error(player, "Награда недоступна в этой сборке.");
            return;
        }
        if (inventoryReward && !canFit(player, reward)) {
            CaseNetwork.error(player, "Инвентарь полон — освободи место и попробуй снова.");
            return;
        }

        if (!CaseInventory.consume(player, def.id)) {
            CaseNetwork.error(player, "Кейс уже израсходован.");
            return;
        }

        // The reward is reserved until the client finishes the reel and asks for it.
        String rarity = CaseCatalog.rewardRarity(picked, def.totalWeight());
        boolean mystical = "mystical".equalsIgnoreCase(rarity);
        PENDING.put(player.getUUID(), new Pending(def.id, picked.copy(), reward.copy(), mystical));
        if (hasLegendary(def)) {
            // Only the forced guarantee consumes the counter: a natural mystical drop
            // does not "burn" the progress the player already earned.
            int nextPity = guaranteed
                    ? 0 : Math.min(GUARANTEE_OPENS - 1, pity + 1);
            CaseInventory.setPity(player, def.id, nextPity);
        }
        List<ItemStack> reel = buildReel(def, reward, random, guaranteed);
        int remaining = CaseInventory.count(player, def.id);
        CaseNetwork.result(player, def.id, reward, RESULT_INDEX, reel, remaining);
        CaseNetwork.sync(player);
        com.coint.ui.metrics.MetricsData.caseOpened(player);

        CointUiMod.LOGGER.info(
                "[Cases] {} opening {} -> {} ({}) x{} nbt={} (left {}, pity {}{})",
                player.getGameProfile().getName(), def.id, picked.item,
                CaseCatalog.rewardKind(picked), amount,
                reward.hasTag() ? "yes(" + reward.getTag().toString().length() + ")" : "none",
                remaining, CaseInventory.pity(player, def.id),
                guaranteed ? ", guaranteed" : "");
    }

    public static void claim(ServerPlayer player, String caseId) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null || !pending.caseId().equals(caseId)) {
            CaseNetwork.error(player, "Награда не найдена.");
            return;
        }
        boolean inventoryReward = CaseCatalog.KIND_ITEM.equals(CaseCatalog.rewardKind(pending.pick()));
        if (inventoryReward && !canFit(player, pending.reward())) {
            CaseNetwork.error(player, "Инвентарь полон — освободи место и забери награду.");
            return;
        }
        PENDING.remove(player.getUUID());
        deliver(player, pending.caseId(), pending.pick(), pending.reward());
        CaseNetwork.claimed(player, caseId);
        CaseNetwork.sync(player);
        boolean privilegeReward = CaseCatalog.KIND_PRIVILEGE.equals(CaseCatalog.rewardKind(pending.pick()));
        if (pending.mystical() && !privilegeReward) {
            announceMystical(player, pending.caseId(), pending.reward());
        }
        CointUiMod.LOGGER.info("[Cases] {} claimed {} -> {} ({})",
                player.getGameProfile().getName(), pending.caseId(),
                pending.reward().getHoverName().getString(), CaseCatalog.rewardKind(pending.pick()));
    }

    /** Safety net: a player who disconnects mid-reel still receives the reserved reward. */
    public static void grantPending(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) return;
        deliver(player, pending.caseId(), pending.pick(), pending.reward());
        boolean privilegeReward = CaseCatalog.KIND_PRIVILEGE.equals(CaseCatalog.rewardKind(pending.pick()));
        if (pending.mystical() && !privilegeReward) {
            announceMystical(player, pending.caseId(), pending.reward());
        }
        CointUiMod.LOGGER.info("[Cases] {} pending auto-claimed {} -> {} ({})",
                player.getGameProfile().getName(), pending.caseId(),
                pending.reward().getHoverName().getString(), CaseCatalog.rewardKind(pending.pick()));
    }

    /** Delivers one picked reward: item to inventory, cosmetic unlock, or privilege activation. */
    private static void deliver(ServerPlayer player, String caseId, CaseDefinition.Reward pick,
                                ItemStack display) {
        String kind = CaseCatalog.rewardKind(pick);
        CaseDefinition def = CaseCatalog.byId(caseId);
        String caseName = def == null ? caseId : def.name;
        if (CaseCatalog.KIND_PRIVILEGE.equals(kind)) {
            PrivilegeGrants.Result result = PrivilegeGrants.grant(player, pick.privilege, pick.days);
            String label = PrivilegeGrants.label(pick.privilege);
            String when = pick.days <= 0 ? "навсегда" : "на " + pick.days + " дн.";
            if (result == PrivilegeGrants.Result.FAILED) {
                player.sendSystemMessage(Component.literal(
                                "[COINT] Не удалось активировать привилегию «" + label + "».")
                        .withStyle(ChatFormatting.RED));
            } else {
                player.sendSystemMessage(Component.literal(
                                "[COINT] Привилегия «" + label + "» активирована " + when + ".")
                        .withStyle(ChatFormatting.GOLD));
                announcePrivilege(player, caseId, pick, label, when);
            }
            return;
        }
        if (CaseCatalog.KIND_COSMETIC.equals(kind)) {
            String cosmeticId = CaseCatalog.cosmeticIdOf(pick);
            if (cosmeticId != null) {
                CosmeticGrants.unlock(player, cosmeticId, "Кейс: " + caseName);
            }
            player.sendSystemMessage(Component.literal(
                            "[COINT] Косметика разблокирована: " + display.getHoverName().getString())
                    .withStyle(ChatFormatting.GOLD));
            return;
        }
        ItemStack granted = display.copy();
        if (!player.getInventory().add(granted)) {
            player.drop(granted, false);
        }
    }

    /**
     * Chat-only announcement for a mystical drop (no sound). The case name takes the exact RGB
     * tint of its card ({@link CaseCatalog#gradeColor}); the mystical phrase uses a brighter gold
     * than the muted card accent ({@link CaseCatalog#rewardColor}) so it stands out in chat.
     */
    private static void announceMystical(ServerPlayer player, String caseId, ItemStack reward) {
        try {
            if (player.getServer() == null || reward == null || reward.isEmpty()) return;
            CaseDefinition def = CaseCatalog.byId(caseId);
            String caseName = def == null ? caseId : def.name;
            // The card accent (#C9A45C) reads dull on the chat background, so the chat line uses
            // a brighter gold with a lighter sparkle while keeping the same warm mystical hue.
            int mystical = 0xFFD166;
            int sparkle = 0xFFE28A;
            int caseTint = CaseCatalog.gradeColor(def == null ? null : def.grade) & 0xFFFFFF;
            // Empty root with default style so the reward's hover name does not inherit bold.
            net.minecraft.network.chat.MutableComponent line = net.minecraft.network.chat.Component.empty();
            line.append(chatPart("✦ ", sparkle, true));
            line.append(chatPart("Игрок ", 0xFFFFFF, false));
            line.append(chatPart(player.getScoreboardName(), 0x55FFFF, true));
            line.append(chatPart(" выбил ", 0xFFFFFF, false));
            line.append(chatPart("МИФИЧЕСКИЙ", mystical, true));
            line.append(chatPart(" предмет из кейса ", 0xFFFFFF, false));
            line.append(chatPart(caseName, caseTint, true));
            line.append(chatPart(": ", 0xFFFFFF, false));
            line.append(reward.getHoverName().copy());
            line.append(chatPart(" x" + reward.getCount(), 0xAAAAAA, false));
            player.getServer().getPlayerList().broadcastSystemMessage(line, false);
        } catch (Throwable ignored) {
            // announcement must never break the opening flow
        }
    }

    /** Global chat announcement when a player wins a privilege from a case. */
    private static void announcePrivilege(ServerPlayer player, String caseId,
                                          CaseDefinition.Reward pick, String label, String when) {
        try {
            if (player == null || player.getServer() == null || pick == null) return;
            CaseDefinition def = CaseCatalog.byId(caseId);
            String caseName = def == null ? caseId : (def.name == null || def.name.isBlank() ? def.id : def.name);
            Privilege privilege = Privilege.of(pick.privilege);
            int privColor = privilege == Privilege.PLAYER ? 0xFFD166 : (privilege.color & 0xFFFFFF);
            int caseTint = CaseCatalog.gradeColor(def == null ? null : def.grade) & 0xFFFFFF;
            net.minecraft.network.chat.MutableComponent line = Component.empty();
            line.append(chatPart("✦ ", 0xFFE28A, true));
            line.append(chatPart(player.getScoreboardName(), 0x55FFFF, true));
            line.append(chatPart(" выбил привилегию ", 0xFFFFFF, false));
            line.append(chatPart("«" + label + "»", privColor, true));
            line.append(chatPart(" из кейса ", 0xFFFFFF, false));
            line.append(chatPart(caseName, caseTint, true));
            line.append(chatPart(" (" + when + ")!", 0xAAAAAA, false));
            player.getServer().getPlayerList().broadcastSystemMessage(line, false);
        } catch (Throwable ignored) {
            // announcement must never break the opening flow
        }
    }

    private static net.minecraft.network.chat.MutableComponent chatPart(String text, int rgb, boolean bold) {
        net.minecraft.network.chat.MutableComponent part = net.minecraft.network.chat.Component.literal(text);
        part.setStyle(net.minecraft.network.chat.Style.EMPTY
                .withColor(net.minecraft.network.chat.TextColor.fromRgb(rgb & 0xFFFFFF))
                .withBold(bold));
        return part;
    }

    /** True when the whole stack can be merged into an existing stack or an empty slot. */
    public static boolean canFit(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return true;
        int remaining = stack.getCount();
        int max = Math.max(1, stack.getMaxStackSize());
        var inventory = player.getInventory();
        for (int i = 0; i < 36 && remaining > 0; i++) {
            ItemStack slot = inventory.getItem(i);
            if (slot.isEmpty()) {
                remaining -= max;
            } else if (ItemStack.isSameItemSameTags(slot, stack)) {
                int space = Math.max(0, max - slot.getCount());
                remaining -= Math.min(remaining, space);
            }
        }
        if (remaining > 0) {
            ItemStack offhand = inventory.getItem(40);
            if (offhand.isEmpty()) {
                remaining -= max;
            } else if (ItemStack.isSameItemSameTags(offhand, stack)) {
                remaining -= Math.min(remaining, Math.max(0, max - offhand.getCount()));
            }
        }
        return remaining <= 0;
    }

    /** True when the pool defines at least one valid legendary reward. */
    private static boolean hasLegendary(CaseDefinition def) {
        return CaseCatalog.hasLegendary(def);
    }

    /** Weighted pick restricted to mystical rewards (used on the guaranteed open). */
    private static CaseDefinition.Reward pickLegendary(CaseDefinition def, ThreadLocalRandom random) {
        int total = def.totalWeight();
        int weight = 0;
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward != null && reward.weight > 0
                    && CaseCatalog.GUARANTEE_RARITY.equals(CaseCatalog.rewardRarity(reward, total))
                    && !CaseCatalog.stack(reward, 1).isEmpty()) {
                weight += reward.weight;
            }
        }
        if (weight <= 0) return null;
        int roll = random.nextInt(weight);
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward == null || reward.weight <= 0
                    || !CaseCatalog.GUARANTEE_RARITY.equals(CaseCatalog.rewardRarity(reward, total))
                    || CaseCatalog.stack(reward, 1).isEmpty()) {
                continue;
            }
            roll -= reward.weight;
            if (roll < 0) return reward;
        }
        return null;
    }

    /** Every valid mystical reward; used as reel filler on a guaranteed open. */
    private static List<CaseDefinition.Reward> mysticalRewards(CaseDefinition def) {
        int total = def.totalWeight();
        List<CaseDefinition.Reward> list = new ArrayList<>();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward != null && reward.weight > 0
                    && CaseCatalog.GUARANTEE_RARITY.equals(CaseCatalog.rewardRarity(reward, total))
                    && !CaseCatalog.stack(reward, 1).isEmpty()) {
                list.add(reward);
            }
        }
        return list;
    }

    private static List<ItemStack> buildReel(CaseDefinition def, ItemStack result,
                                             ThreadLocalRandom random, boolean guaranteed) {
        List<CaseDefinition.Reward> mystical = guaranteed ? mysticalRewards(def) : List.of();
        List<ItemStack> reel = new ArrayList<>(REEL_SIZE);
        for (int i = 0; i < REEL_SIZE; i++) {
            if (i == RESULT_INDEX) {
                reel.add(result.copy());
                continue;
            }
            CaseDefinition.Reward decoy = mystical.isEmpty()
                    ? def.pick(random)
                    : mystical.get(random.nextInt(mystical.size()));
            ItemStack stack = decoy == null ? ItemStack.EMPTY
                    : CaseCatalog.stack(decoy, def.amountFor(decoy, random));
            reel.add(stack.isEmpty() ? result.copy() : stack);
        }
        return reel;
    }
}
