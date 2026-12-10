package com.coint.ui.command;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.cases.CaseInventory;
import com.coint.ui.network.CaseNetwork;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** {@code /coint cases ...} — temporary local inventory while the website API is being built. */
public final class CaseCommands {
    private CaseCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("cases")
                .requires(src -> src.hasPermission(2))
                .executes(CaseCommands::list)
                .then(Commands.literal("list").executes(CaseCommands::list))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(
                                                        CaseCatalog.all().stream()
                                                                .map(def -> def.id).toList(), builder))
                                        .then(Commands.argument("count",
                                                        IntegerArgumentType.integer(1, 999))
                                                .executes(CaseCommands::give)))))
                .then(Commands.literal("take")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(
                                                        CaseCatalog.all().stream()
                                                                .map(def -> def.id).toList(), builder))
                                        .then(Commands.argument("count",
                                                        IntegerArgumentType.integer(1, 999))
                                                .executes(CaseCommands::take)))))
                .then(Commands.literal("reload").executes(CaseCommands::reload))
                .then(Commands.literal("create")
                        .then(Commands.argument("case", StringArgumentType.word())
                                .suggests((ctx, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                CaseCatalog.all().stream()
                                                        .map(def -> def.id).toList(), builder))
                                .executes(ctx -> create(ctx, null))
                                .then(Commands.argument("grade", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(GRADES.stream(), builder))
                                        .executes(ctx -> create(ctx,
                                                StringArgumentType.getString(ctx, "grade"))))));
    }

    /** {@code /coint case ...} alias for the online-reward testing commands. */
    public static LiteralArgumentBuilder<CommandSourceStack> aliasSubtree() {
        return Commands.literal("case")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("give_daily")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(CaseCommands::giveDaily)))
                .then(Commands.literal("reset_daily")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(CaseCommands::resetDaily)));
    }

    private static int giveDaily(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        com.coint.ui.event.PlayRewards.giveDaily(target.getServer(), target.getUUID());
        com.coint.ui.network.BpNetwork.sendPlayRewards(target,
                com.coint.ui.event.PlayRewards.snapshot(target.getServer(), target.getUUID()));
        ctx.getSource().sendSuccess(() -> Component.literal(
                        target.getGameProfile().getName()
                                + ": ежедневный кейс готов — забрать в меню (ESC)")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int resetDaily(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        com.coint.ui.event.PlayRewards.resetDaily(target.getServer(), target.getUUID());
        com.coint.ui.network.BpNetwork.sendPlayRewards(target,
                com.coint.ui.event.PlayRewards.snapshot(target.getServer(), target.getUUID()));
        ctx.getSource().sendSuccess(() -> Component.literal(
                        target.getGameProfile().getName() + ": дневной прогресс наград сброшен")
                .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static final List<String> GRADES =
            List.of("common", "uncommon", "rare", "epic", "legendary");
    /** Inventory rows 9-17 / 18-26 / 27-35 map to these reward tiers. */
    private static final String[] ROW_RARITY = {"common", "rare", "legendary"};

    private static int create(CommandContext<CommandSourceStack> ctx, String gradeArg)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String caseId = StringArgumentType.getString(ctx, "case").trim().toLowerCase(Locale.ROOT);
        if (!caseId.matches("[a-z0-9_\\-]{2,32}")) {
            ctx.getSource().sendFailure(Component.literal(
                    "id кейса: только a-z, 0-9, _ и -, 2-32 символа."));
            return 0;
        }
        String grade = gradeArg == null ? null : gradeArg.trim().toLowerCase(Locale.ROOT);
        if (grade != null && !GRADES.contains(grade)) {
            ctx.getSource().sendFailure(Component.literal(
                    "Редкость кейса: " + String.join(", ", GRADES)));
            return 0;
        }

        List<CaseDefinition.Reward> pool = new ArrayList<>();
        int[] perRow = new int[ROW_RARITY.length];
        int[][] rowRange = new int[ROW_RARITY.length][2];
        for (int row = 0; row < ROW_RARITY.length; row++) {
            rowRange[row][0] = pool.size();
            for (int col = 0; col < 9; col++) {
                ItemStack stack = player.getInventory().getItem(9 + row * 9 + col);
                if (stack.isEmpty()) continue;
                ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
                if (itemId == null) continue;
                CaseDefinition.Reward reward = new CaseDefinition.Reward();
                reward.item = itemId.toString();
                reward.min = Math.max(1, Math.min(64, stack.getCount()));
                reward.max = reward.min;
                reward.weight = 1;
                reward.rarity = ROW_RARITY[row];
                pool.add(reward);
                perRow[row]++;
            }
            rowRange[row][1] = pool.size();
        }
        // Row tiers keep their intended rarity: ~60% common, ~30% rare, ~10% legendary,
        // split evenly between the items placed in that row.
        int[] tierWeight = {60, 30, 10};
        for (int row = 0; row < ROW_RARITY.length; row++) {
            if (perRow[row] <= 0) continue;
            int weight = Math.max(1, Math.round(tierWeight[row] / (float) perRow[row]));
            for (int i = rowRange[row][0]; i < rowRange[row][1]; i++) {
                pool.get(i).weight = weight;
            }
        }
        if (pool.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(
                    "Пусто. Положи награды в первые три строки инвентаря (слоты 9-35): "
                            + "1-я — обычные, 2-я — редкие, 3-я — легендарные. Хотбар не читается."));
            return 0;
        }

        CaseDefinition def = CaseCatalog.byId(caseId);
        boolean created = def == null;
        if (def == null) {
            def = new CaseDefinition();
            def.id = caseId;
            def.name = caseId;
            def.rolls = 1;
            def.grade = grade == null ? "common" : grade;
        } else if (grade != null) {
            def.grade = grade;
        }
        if (def.icon == null || def.icon.isBlank()) def.icon = pool.get(0).item;
        def.pool = new ArrayList<>(pool);
        CaseCatalog.put(def);
        CaseDefinition result = def;
        boolean saved = CaseCatalog.save();

        for (ServerPlayer online : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            CaseNetwork.syncCatalog(online);
            CaseNetwork.sync(online);
        }
        String verb = created ? "создан" : "обновлён";
        String tail = saved ? "" : " · ОШИБКА записи config/coint_ui/cases.json";
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Пул кейса «" + result.id + "» " + verb + ": обычных " + perRow[0]
                                + ", редких " + perRow[1] + ", легендарных " + perRow[2] + tail)
                .withStyle(saved ? ChatFormatting.GREEN : ChatFormatting.RED), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var cases = CaseCatalog.all();
        if (cases.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Кейсы не загружены."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Кейсы (" + cases.size() + "):")
                .withStyle(ChatFormatting.GOLD), false);
        for (CaseDefinition def : cases) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "  " + def.id + " — " + def.name + " · " + CaseCatalog.gradeLabel(def.grade)
                            + " · " + def.pool.size() + " наград"), false);
        }
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String caseId = StringArgumentType.getString(ctx, "case");
        int count = IntegerArgumentType.getInteger(ctx, "count");
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестный кейс: " + caseId));
            return 0;
        }
        CaseInventory.add(target, def.id, count);
        CaseNetwork.sync(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                target.getGameProfile().getName() + " +" + count + " × " + def.name)
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int take(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String caseId = StringArgumentType.getString(ctx, "case");
        int count = IntegerArgumentType.getInteger(ctx, "count");
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестный кейс: " + caseId));
            return 0;
        }
        int owned = CaseInventory.count(target, def.id);
        int removed = Math.min(owned, count);
        if (removed <= 0) {
            ctx.getSource().sendFailure(Component.literal(
                    target.getGameProfile().getName() + " не имеет " + def.name));
            return 0;
        }
        CaseInventory.add(target, def.id, -removed);
        CaseNetwork.sync(target);
        int finalRemoved = removed;
        ctx.getSource().sendSuccess(() -> Component.literal(
                target.getGameProfile().getName() + " -" + finalRemoved + " × " + def.name)
                .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        CaseCatalog.reload();
        for (ServerPlayer player : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            CaseNetwork.syncCatalog(player);
            CaseNetwork.sync(player);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Кейсы перезагружены: " + CaseCatalog.all().size()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }
}
