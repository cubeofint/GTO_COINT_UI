package com.coint.ui.command;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.cases.CaseInventory;
import com.coint.ui.network.CaseNetwork;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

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
                .then(Commands.literal("reload").executes(CaseCommands::reload));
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
            CaseNetwork.sync(player);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Кейсы перезагружены: " + CaseCatalog.all().size()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }
}
