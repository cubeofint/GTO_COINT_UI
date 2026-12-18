package com.coint.ui.command;

import com.coint.ui.data.BpData;
import com.coint.ui.network.BpNetwork;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
/** Admin command tree: /coint bp ... */
public final class CointBpCommand {
    private CointBpCommand() {}

    /** Node attached to the unified {@code /coint} tree. */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> subtree() {
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> bp =
                Commands.literal("bp").requires(src -> src.hasPermission(2));

        bp.then(Commands.literal("set")
                .then(levelArg()
                        .executes(ctx -> setLevel(ctx, single(ctx), level(ctx)))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> setLevel(ctx, EntityArgument.getPlayers(ctx, "players"),
                                        level(ctx))))));

        bp.then(Commands.literal("add")
                .then(Commands.argument("amount", IntegerArgumentType.integer(-1000, 1000))
                        .executes(ctx -> addLevels(ctx, single(ctx),
                                IntegerArgumentType.getInteger(ctx, "amount")))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> addLevels(ctx, EntityArgument.getPlayers(ctx, "players"),
                                        IntegerArgumentType.getInteger(ctx, "amount"))))));

        bp.then(Commands.literal("reset")
                .executes(ctx -> resetMany(ctx, single(ctx)))
                .then(Commands.argument("players", EntityArgument.players())
                        .executes(ctx -> resetMany(ctx, EntityArgument.getPlayers(ctx, "players")))));

        bp.then(Commands.literal("premium")
                .then(premiumNode("on", true))
                .then(premiumNode("off", false)));

        bp.then(awardNode());

        bp.then(Commands.literal("unclaim")
                .then(levelArg()
                        .executes(ctx -> unclaimMany(ctx, single(ctx), level(ctx), false))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> unclaimMany(ctx, EntityArgument.getPlayers(ctx, "players"),
                                        level(ctx), false))
                                .then(Commands.literal("premium")
                                        .executes(ctx -> unclaimMany(ctx,
                                                EntityArgument.getPlayers(ctx, "players"),
                                                level(ctx), true))))
                        .then(Commands.literal("premium")
                                .executes(ctx -> unclaimMany(ctx, single(ctx), level(ctx), true))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> unclaimMany(ctx,
                                                EntityArgument.getPlayers(ctx, "players"),
                                                level(ctx), true))))));

        bp.then(Commands.literal("exp")
                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1_000_000))
                        .executes(ctx -> expMany(ctx, single(ctx),
                                IntegerArgumentType.getInteger(ctx, "amount")))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> expMany(ctx, EntityArgument.getPlayers(ctx, "players"),
                                        IntegerArgumentType.getInteger(ctx, "amount"))))));

        bp.then(Commands.literal("slot")
                .then(Commands.literal("free").then(slotNode(false)))
                .then(Commands.literal("prem").then(slotNode(true))));

        bp.then(Commands.literal("pool")
                .then(Commands.literal("free").executes(ctx -> createPool(ctx, false)))
                .then(Commands.literal("prem").executes(ctx -> createPool(ctx, true))));

        bp.then(Commands.literal("dump")
                .then(Commands.literal("free").executes(ctx -> dumpPool(ctx, false)))
                .then(Commands.literal("prem").executes(ctx -> dumpPool(ctx, true)))
                .then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.literal("free")
                                .executes(ctx -> dumpPoolFor(ctx, false)))
                        .then(Commands.literal("prem")
                                .executes(ctx -> dumpPoolFor(ctx, true)))));

        bp.then(Commands.literal("create_json").executes(CointBpCommand::createJson));
        bp.then(Commands.literal("export").executes(CointBpCommand::exportTracks));
        bp.then(Commands.literal("editor").executes(CointBpCommand::openEditor));

        return bp;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> levelArg() {
        return Commands.argument("lvl", IntegerArgumentType.integer(1, com.coint.ui.data.BpRewards.MAX_TIER));
    }

    private static int level(CommandContext<CommandSourceStack> ctx) {
        return IntegerArgumentType.getInteger(ctx, "lvl");
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> premiumNode(
            String name, boolean on) {
        return Commands.literal(name)
                .executes(ctx -> premiumMany(ctx, single(ctx), on))
                .then(Commands.argument("players", EntityArgument.players())
                        .executes(ctx -> premiumMany(ctx, EntityArgument.getPlayers(ctx, "players"), on)));
    }

    /** {@code award <lvl> [players] [premium] [force]} with both flag orders. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> awardNode() {
        var lvl = levelArg();
        awardLeaf(lvl, false, false);

        var premium = Commands.literal("premium");
        awardLeaf(premium, true, false);

        var force = Commands.literal("force");
        awardLeaf(force, false, true);

        var premiumForce = Commands.literal("force");
        awardLeaf(premiumForce, true, true);
        premium.then(premiumForce);

        var forcePremium = Commands.literal("premium");
        awardLeaf(forcePremium, true, true);
        force.then(forcePremium);

        lvl.then(premium);
        lvl.then(force);
        return Commands.literal("award").then(lvl);
    }

    private static void awardLeaf(com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> node,
                                  boolean premium, boolean force) {
        node.executes(ctx -> awardMany(ctx, single(ctx), level(ctx), premium, force));

        var playersNode = Commands.argument("players", EntityArgument.players())
                .executes(ctx -> awardMany(ctx, players(ctx), level(ctx), premium, force));
        if (!premium) {
            var premiumNode = Commands.literal("premium")
                    .executes(ctx -> awardMany(ctx, players(ctx), level(ctx), true, force));
            if (!force) {
                premiumNode.then(Commands.literal("force")
                        .executes(ctx -> awardMany(ctx, players(ctx), level(ctx), true, true)));
            }
            playersNode.then(premiumNode);
        }
        if (!force) {
            var forceNode = Commands.literal("force")
                    .executes(ctx -> awardMany(ctx, players(ctx), level(ctx), premium, true));
            if (!premium) {
                forceNode.then(Commands.literal("premium")
                        .executes(ctx -> awardMany(ctx, players(ctx), level(ctx), true, true)));
            }
            playersNode.then(forceNode);
        }
        node.then(playersNode);
    }

    private static java.util.Collection<ServerPlayer> players(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        return EntityArgument.getPlayers(ctx, "players");
    }

    private static com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> slotNode(boolean premium) {
        return levelArg()
                .then(Commands.argument("amount", IntegerArgumentType.integer(0, 10_000_000))
                        .executes(ctx -> setGluonsSlot(ctx, premium, level(ctx),
                                IntegerArgumentType.getInteger(ctx, "amount"))));
    }

    /* ------------------------------------------------------------------ target helpers */

    private static java.util.Collection<ServerPlayer> single(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игроков или запусти команду от игрока."));
            return java.util.List.of();
        }
        return java.util.List.of(player);
    }

    private static String names(java.util.Collection<ServerPlayer> players) {
        String joined = players.stream()
                .map(p -> p.getGameProfile().getName())
                .limit(8)
                .collect(java.util.stream.Collectors.joining(", "));
        return players.size() > 8 ? joined + " и ещё " + (players.size() - 8) : joined;
    }

    private static int setLevel(CommandContext<CommandSourceStack> ctx,
                                java.util.Collection<ServerPlayer> targets, int lvl) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            BpData.setLevel(target, lvl);
            BpNetwork.sync(target);
            BpNetwork.fx(target, BpNetwork.FX_LEVEL_UP);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Уровень BP " + lvl + ": " + names(targets))
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    private static int addLevels(CommandContext<CommandSourceStack> ctx,
                                 java.util.Collection<ServerPlayer> targets, int amount) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            int next = Math.max(1, Math.min(BpData.maxLevel(), BpData.getLevel(target) + amount));
            BpData.setLevel(target, next);
            BpNetwork.sync(target);
            BpNetwork.fx(target, BpNetwork.FX_LEVEL_UP);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        (amount >= 0 ? "+" : "") + amount + " уровней BP: " + names(targets))
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    private static int resetMany(CommandContext<CommandSourceStack> ctx,
                                 java.util.Collection<ServerPlayer> targets) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            BpData.reset(target);
            BpNetwork.sync(target);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("BP сброшен: " + names(targets))
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    private static int premiumMany(CommandContext<CommandSourceStack> ctx,
                                   java.util.Collection<ServerPlayer> targets, boolean on) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            boolean was = BpData.isPremium(target);
            BpData.setPremium(target, on);
            BpNetwork.sync(target);
            if (on && !was) BpNetwork.fx(target, BpNetwork.FX_PREMIUM);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        (on ? "Премиум включён: " : "Премиум выключен: ") + names(targets))
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    private static int awardMany(CommandContext<CommandSourceStack> ctx,
                                 java.util.Collection<ServerPlayer> targets, int tier,
                                 boolean premium, boolean force) {
        if (targets.isEmpty()) return 0;
        int ok = 0;
        int skipped = 0;
        for (ServerPlayer target : targets) {
            if (BpNetwork.grantTier(target, tier, premium, force) == BpNetwork.AwardResult.OK) ok++;
            else skipped++;
        }
        final int done = ok;
        final int missed = skipped;
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Награда BP " + tier + (premium ? " (premium)" : "")
                                + ": выдано " + done + ", пропущено " + missed
                                + (missed > 0 ? " (уже получено/нет места)" : ""))
                .withStyle(ChatFormatting.GOLD), true);
        return ok;
    }

    private static int unclaimMany(CommandContext<CommandSourceStack> ctx,
                                   java.util.Collection<ServerPlayer> targets, int tier, boolean premium) {
        if (targets.isEmpty()) return 0;
        if (BpNetwork.rewardOf(tier, premium).isGluons()) {
            ctx.getSource().sendFailure(Component.literal(
                    "Уровень " + tier + " — глюоны, откат запрещён (иначе эмиссия)."));
            return 0;
        }
        int ok = 0;
        for (ServerPlayer target : targets) {
            if (BpData.unclaim(target, tier, premium)) ok++;
            BpNetwork.sync(target);
        }
        final int done = ok;
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Снята отметка «получено» (уровень " + tier + "): " + done + " игр.")
                .withStyle(ChatFormatting.GOLD), false);
        return ok;
    }

    private static int expMany(CommandContext<CommandSourceStack> ctx,
                               java.util.Collection<ServerPlayer> targets, int amount) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            if (BpData.addXp(target, amount) > 0) BpNetwork.fx(target, BpNetwork.FX_LEVEL_UP);
            BpNetwork.sync(target);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "XP +" + amount + ": " + names(targets))
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    private static int setGluonsSlot(CommandContext<CommandSourceStack> ctx, boolean premium,
                                     int tier, int gluons) {
        long units = gluons * com.coint.ui.client.WalletFormat.UNITS_PER_GLUON;
        com.coint.ui.data.RewardPools.setGluons(premium, tier, units);
        BpNetwork.broadcastRewards();
        String track = premium ? "премиум" : "бесплатный";
        ctx.getSource().sendSuccess(() -> Component.literal(gluons > 0
                        ? "Уровень " + tier + " (" + track + "): " + com.coint.ui.data.BpReward.money(units)
                        : "Уровень " + tier + " (" + track + "): денежная награда снята")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    /** Raytrace the chest the player looks at and read slots 0..143 as tiers 1..144. */
    /** Tag markers used to keep virtual rewards editable inside a chest. */
    private static final String TAG_KIND = "coint_bp";
    private static final String TAG_TIER = "coint_bp_tier";
    private static final String TAG_UNITS = "coint_bp_units";
    private static final String TAG_CASE = "coint_bp_case";
    private static final String TAG_COUNT = "coint_bp_count";

    /** Reads/writes a container the player is looking at (vanilla or GT crate). */
    private static final class EditTarget {
        int size;
        java.util.function.IntFunction<ItemStack> read;
        java.util.function.BiConsumer<Integer, ItemStack> write;
    }

    private static EditTarget target(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только игрок может работать с ящиком."));
            return null;
        }
        net.minecraft.world.phys.HitResult hit = player.pick(6.0D, 0.0F, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult bhr)
                || bhr.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            ctx.getSource().sendFailure(Component.literal("Посмотрите на сундук/ящик."));
            return null;
        }
        net.minecraft.world.level.block.entity.BlockEntity be =
                player.level().getBlockEntity(bhr.getBlockPos());
        EditTarget t = new EditTarget();
        if (be instanceof net.minecraft.world.Container container) {
            t.size = container.getContainerSize();
            t.read = container::getItem;
            t.write = container::setItem;
            return t;
        }
        if (be != null) {
            var cap = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null);
            var handler = cap.orElse(null);
            if (handler != null) {
                t.size = handler.getSlots();
                t.read = handler::getStackInSlot;
                if (handler instanceof net.minecraftforge.items.IItemHandlerModifiable modifiable) {
                    t.write = modifiable::setStackInSlot;
                } else {
                    t.write = (slot, stack) -> {
                        handler.extractItem(slot, 64, false);
                        handler.insertItem(slot, stack, false);
                    };
                }
                return t;
            }
        }
        ctx.getSource().sendFailure(Component.literal("Это не контейнер."));
        return null;
    }

    private static ItemStack placeholder(com.coint.ui.data.BpReward reward, int tier) {
        ItemStack stack;
        if (reward.isCase()) {
            // Inert placeholder: a book (not a real case item, cannot be used).
            stack = new ItemStack(net.minecraft.world.item.Items.BOOK);
            stack.setCount(1);
            stack.getOrCreateTag().putString(TAG_KIND, "case");
            stack.getOrCreateTag().putString(TAG_CASE, reward.caseId());
            stack.getOrCreateTag().putInt(TAG_COUNT, reward.caseCount());
            stack.setHoverName(Component.literal("Кейс БП: " + reward.caseId() + " ×" + reward.caseCount()));
        } else if (reward.isGluons()) {
            stack = new ItemStack(net.minecraft.world.item.Items.PAPER);
            stack.getOrCreateTag().putString(TAG_KIND, "gluons");
            stack.getOrCreateTag().putLong(TAG_UNITS, reward.units());
            stack.setHoverName(Component.literal("Глюоны БП: " + com.coint.ui.data.BpReward.money(reward.units())));
        } else {
            stack = reward.stack().copy();
            stack.getOrCreateTag().putString(TAG_KIND, "item");
        }
        stack.getOrCreateTag().putInt(TAG_TIER, tier);
        return stack;
    }

    private static com.coint.ui.data.BpReward decode(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return com.coint.ui.data.BpReward.empty();
        var tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_KIND)) {
            return com.coint.ui.data.BpReward.item(stack);
        }
        return switch (tag.getString(TAG_KIND)) {
            case "gluons" -> com.coint.ui.data.BpReward.gluons(tag.getLong(TAG_UNITS));
            case "case" -> com.coint.ui.data.BpReward.caseReward(tag.getString(TAG_CASE),
                    Math.max(1, tag.getInt(TAG_COUNT)));
            default -> com.coint.ui.data.BpReward.item(stack);
        };
    }

    /** Dumps a whole track into the chest the player looks at (one slot per tier). */
    private static int dumpPool(CommandContext<CommandSourceStack> ctx, boolean premium) {
        EditTarget target = target(ctx);
        if (target == null) return 0;
        int written = 0;
        int limit = Math.min(com.coint.ui.data.RewardPools.SIZE, target.size);
        for (int tier = 1; tier <= limit; tier++) {
            com.coint.ui.data.BpReward reward = com.coint.ui.data.RewardPools.isConfigured()
                    ? (premium ? com.coint.ui.data.RewardPools.premium(tier)
                        : com.coint.ui.data.RewardPools.free(tier))
                    : com.coint.ui.data.BpReward.empty();
            target.write.accept(tier - 1, reward.isEmpty()
                    ? ItemStack.EMPTY : placeholder(reward, tier));
            if (!reward.isEmpty()) written++;
        }
        final int count = written;
        ctx.getSource().sendSuccess(() -> Component.literal(
                (premium ? "Премиум" : "Бесплатный") + " трек выгружен в ящик: "
                        + count + " наград, слот = уровень. Редактируй и делай /coint bp pool."), true);
        return 1;
    }

    private static int dumpPoolFor(CommandContext<CommandSourceStack> ctx, boolean premium) {
        return dumpPool(ctx, premium);
    }

    private static int createPool(CommandContext<CommandSourceStack> ctx, boolean premium) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только игрок может читать сундук."));
            return 0;
        }
        net.minecraft.world.phys.HitResult hit = player.pick(6.0D, 0.0F, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult bhr)
                || bhr.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            ctx.getSource().sendFailure(Component.literal("Посмотрите на сундук с наградами."));
            return 0;
        }
        net.minecraft.world.level.block.entity.BlockEntity be =
                player.level().getBlockEntity(bhr.getBlockPos());

        java.util.function.IntFunction<ItemStack> read;
        int size;
        if (be instanceof net.minecraft.world.Container container) {
            size = container.getContainerSize();
            read = container::getItem;
        } else if (be != null) {
            // GT crates and most modded containers expose IItemHandler, not vanilla Container
            net.minecraftforge.items.IItemHandler handler = be
                    .getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null)
                    .orElse(null);
            if (handler == null) {
                ctx.getSource().sendFailure(Component.literal(
                        "Это не контейнер — нужен сундук, бочка или ящик."));
                return 0;
            }
            size = handler.getSlots();
            read = handler::getStackInSlot;
        } else {
            ctx.getSource().sendFailure(Component.literal("Здесь нет контейнера."));
            return 0;
        }

        ItemStack[] slots = new ItemStack[com.coint.ui.data.RewardPools.SIZE];
        int filled = 0;
        int limit = Math.min(com.coint.ui.data.RewardPools.SIZE, size);
        java.util.Map<Integer, com.coint.ui.data.BpReward> decoded = new java.util.HashMap<>();
        for (int i = 0; i < limit; i++) {
            ItemStack st = read.apply(i);
            if (st.isEmpty()) continue;
            if (st.getTag() != null && st.getTag().contains(TAG_KIND)) {
                int tier = st.getTag().contains(TAG_TIER) ? st.getTag().getInt(TAG_TIER) : i + 1;
                if (tier >= 1 && tier <= com.coint.ui.data.RewardPools.SIZE) {
                    decoded.put(tier, decode(st));
                    filled++;
                }
            } else {
                slots[i] = st.copy();
                filled++;
            }
        }
        if (filled == 0) {
            ctx.getSource().sendFailure(Component.literal("Сундук пуст — нечего сохранять."));
            return 0;
        }

        if (premium) {
            com.coint.ui.data.RewardPools.setPremium(slots);
        } else {
            com.coint.ui.data.RewardPools.setFree(slots);
        }
        for (var e : decoded.entrySet()) {
            com.coint.ui.data.RewardPools.setReward(premium, e.getKey(), e.getValue());
        }
        com.coint.ui.data.RewardPools.save();
        BpNetwork.broadcastRewards();

        final int count = filled;
        final int money = com.coint.ui.data.RewardPools.gluonSlots(premium);
        ctx.getSource().sendSuccess(() -> Component.literal(
                (premium ? "Премиум-пул" : "Бесплатный пул") + " создан: " + count
                        + " наград (слот N = уровень N)."
                        + (money > 0 ? " Денежных слотов сохранено: " + money + "." : ""))
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    /** Packs the current free/premium pools into config/coint_ui_rewards.json (web panel format). */
    /**
     * {@code /coint bp export} - dumps both battle-pass tracks into one JSON file
     * in {@code config/coint_ui/out_bp_<stamp>.json}.
     */
    private static int exportTracks(CommandContext<CommandSourceStack> ctx) {
        try {
            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.addProperty("version", 1);
            root.addProperty("maxTier", com.coint.ui.data.BpRewards.MAX_TIER);

            com.google.gson.JsonArray free = new com.google.gson.JsonArray();
            com.google.gson.JsonArray premium = new com.google.gson.JsonArray();
            for (int tier = 1; tier <= com.coint.ui.data.BpRewards.MAX_TIER; tier++) {
                free.add(entry(tier, com.coint.ui.data.BpRewards.free(tier)));
                premium.add(entry(tier, com.coint.ui.data.BpRewards.premium(tier)));
            }
            root.add("free", free);
            root.add("premium", premium);

            String stamp = java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            java.nio.file.Path dir = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                    .resolve("coint_ui");
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Path target = dir.resolve("out_bp_" + stamp + ".json");
            java.nio.file.Files.writeString(target, new com.google.gson.GsonBuilder()
                    .setPrettyPrinting().create().toJson(root),
                    java.nio.charset.StandardCharsets.UTF_8);

            ctx.getSource().sendSuccess(() -> Component.literal(
                            "Батл-пасс экспортирован: " + target.getFileName()
                                    + " (" + com.coint.ui.data.BpRewards.MAX_TIER + " тиров × 2 трека)")
                    .withStyle(ChatFormatting.GREEN), true);
            return com.coint.ui.data.BpRewards.MAX_TIER;
        } catch (Throwable t) {
            ctx.getSource().sendFailure(Component.literal("Экспорт не удался: " + t));
            return 0;
        }
    }

    private static com.google.gson.JsonObject entry(int tier, Item item) {
        com.google.gson.JsonObject json = new com.google.gson.JsonObject();
        json.addProperty("tier", tier);
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
        json.addProperty("item", id == null ? "minecraft:air" : id.toString());
        json.addProperty("count", com.coint.ui.data.BpRewards.count(tier));
        return json;
    }

    private static int createJson(CommandContext<CommandSourceStack> ctx) {
        boolean ok = com.coint.ui.data.RewardPools.export();
        if (!ok) {
            ctx.getSource().sendFailure(Component.literal(
                    "Не удалось записать config/coint_ui_rewards.json (нет прав на запись?)."));
            return 0;
        }
        int free = com.coint.ui.data.RewardPools.filledSlots(false);
        int prem = com.coint.ui.data.RewardPools.filledSlots(true);
        if (free == 0 && prem == 0) {
            ctx.getSource().sendFailure(Component.literal(
                    "Пулы пусты: сначала создайте их через /coint bp pool free|prem."));
            return 0;
        }
        String path = com.coint.ui.data.RewardPools.filePath();
        int tiers = com.coint.ui.data.RewardPools.maxTier();
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "JSON наград собран: " + path
                                + "\nfree: " + free + " · premium: " + prem
                                + " · уровней: " + tiers)
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int openEditor(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "Только игрок может открыть графический редактор БП."));
            return 0;
        }
        com.coint.ui.network.BpEditorNetwork.open(player);
        return 1;
    }

}
