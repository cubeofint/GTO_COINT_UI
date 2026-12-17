package com.coint.ui.command;

import com.coint.ui.reputation.Reputation;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Trade reputation: {@code /coint rep show|top|reset} for admins, rating via {@code /trade rate}. */
public final class ReputationCommand {
    private ReputationCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("rep")
                .requires(src -> src.hasPermission(2))
                .executes(ReputationCommand::help)
                .then(Commands.literal("rate")
                        .then(Commands.argument("token", StringArgumentType.word())
                                .then(Commands.literal("up").executes(ctx -> rate(ctx, true)))
                                .then(Commands.literal("down").executes(ctx -> rate(ctx, false)))))
                .then(Commands.literal("show")
                        .executes(ctx -> show(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> show(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("top").executes(ReputationCommand::top))
                .then(Commands.literal("reset")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ReputationCommand::reset)));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        line(ctx, "/coint rep show [игрок] — репутация", ChatFormatting.GOLD);
        line(ctx, "/coint rep top — лучшие сделки", ChatFormatting.GOLD);
        line(ctx, "Оценка ставится кнопками в чате после обмена.", ChatFormatting.GRAY);
        return 1;
    }

    static int rate(CommandContext<CommandSourceStack> ctx, boolean positive) {
        ServerPlayer player;
        try {
            player = ctx.getSource().getPlayerOrException();
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Только игрок может ставить оценку."));
            return 0;
        }
        String token = StringArgumentType.getString(ctx, "token");
        int code = Reputation.rate(player, token, positive);
        if (code == 0) {
            int[] scores = Reputation.get(player.getServer()).scores(player.getUUID());
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "Спасибо! Ваша репутация: +" + scores[0] + " / -" + scores[1])
                    .withStyle(ChatFormatting.GREEN), false);
            return 1;
        }
        String text = switch (code) {
            case 2 -> "Эта кнопка выдана другому игроку.";
            case 3 -> "Оценка просрочена (даётся на 30 минут).";
            default -> "Ссылка на оценку не найдена или уже использована.";
        };
        ctx.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private static int show(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (target == null) return 0;
        int[] scores = Reputation.get(ctx.getSource().getServer()).scores(target.getUUID());
        int score = scores[0] - scores[1];
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Репутация " + target.getScoreboardName() + ": +" + scores[0]
                                + " / -" + scores[1] + "  (итог " + (score >= 0 ? "+" : "") + score + ")")
                .withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int top(CommandContext<CommandSourceStack> ctx) {
        List<Reputation.Row> rows = Reputation.get(ctx.getSource().getServer()).top(10);
        if (rows.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Пока нет оценок. Оценивайте сделки кнопками в чате."), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Репутация по сделкам:")
                .withStyle(ChatFormatting.GOLD), false);
        int place = 1;
        for (Reputation.Row row : rows) {
            int index = place++;
            ctx.getSource().sendSuccess(() -> Component.literal(" " + index + ". " + row.name()
                    + " — +" + row.up() + " / -" + row.down()
                    + " (итог " + (row.score() >= 0 ? "+" : "") + row.score() + ")"), false);
        }
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        Reputation.get(ctx.getSource().getServer()).reset(target.getUUID());
        com.coint.ui.network.BpNetwork.sendReputation(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Репутация сброшена: " + target.getScoreboardName()), true);
        return 1;
    }

    private static void line(CommandContext<CommandSourceStack> ctx, String text, ChatFormatting color) {
        ctx.getSource().sendSuccess(() -> Component.literal(text).withStyle(color), false);
    }
}
