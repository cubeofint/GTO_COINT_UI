package com.coint.ui.command;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Player-facing helpers of the unified {@code /coint} tree plus the {@code /trade} shortcut.
 */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class CointUiCommand {
    private CointUiCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        // Player shortcuts: /trade <player>, /trade accept|decline <from>, /trade rate <token> up|down.
        event.getDispatcher().register(
                Commands.literal("trade")
                        .then(Commands.argument("target",
                                        net.minecraft.commands.arguments.EntityArgument.player())
                                .executes(CointUiCommand::tradeRequest))
                        .then(Commands.literal("accept")
                                .then(Commands.argument("from",
                                                com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .executes(ctx -> tradeAnswer(ctx, true))))
                        .then(Commands.literal("decline")
                                .then(Commands.argument("from",
                                                com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .executes(ctx -> tradeAnswer(ctx, false))))
                        .then(Commands.literal("rate")
                                .then(Commands.argument("token",
                                                com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .then(Commands.literal("up")
                                                .executes(ctx -> ReputationCommand.rate(ctx, true)))
                                        .then(Commands.literal("down")
                                                .executes(ctx -> ReputationCommand.rate(ctx, false)))))
        );
    }

    static int setTitle(
            com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только для игрока."));
            return 0;
        }
        String text = com.mojang.brigadier.arguments.StringArgumentType
                .getString(ctx, "text").trim();
        if (text.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Пустой текст."));
            return 0;
        }
        com.coint.ui.npc.TextLabelEntity label = com.coint.ui.npc.NpcRegistry.TEXT_LABEL
                .get().create(player.serverLevel());
        if (label == null) {
            ctx.getSource().sendFailure(Component.literal("Не удалось создать надпись."));
            return 0;
        }
        label.setText(text);
        label.moveTo(player.getX(), player.getEyeY(), player.getZ(), 0.0F, 0.0F);
        player.serverLevel().addFreshEntity(label);
        ctx.getSource().sendSuccess(() -> Component.literal("Надпись добавлена."), true);
        return 1;
    }

    static int removeTitle(
            com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только для игрока."));
            return 0;
        }
        java.util.List<com.coint.ui.npc.TextLabelEntity> labels =
                player.serverLevel().getEntitiesOfClass(
                        com.coint.ui.npc.TextLabelEntity.class,
                        player.getBoundingBox().inflate(2.0D), label -> true);
        if (labels.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Рядом нет надписей."));
            return 0;
        }
        com.coint.ui.npc.TextLabelEntity nearest = labels.stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr))
                .orElse(labels.get(0));
        nearest.discard();
        ctx.getSource().sendSuccess(() -> Component.literal("Надпись удалена."), true);
        return 1;
    }

    static int tradeRequest(
            com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только для игрока."));
            return 0;
        }
        ServerPlayer target;
        try {
            target = net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "target");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            ctx.getSource().sendFailure(Component.literal("Игрок не в сети."));
            return 0;
        }
        if (target == player) {
            ctx.getSource().sendFailure(Component.literal("Нельзя обменяться с собой."));
            return 0;
        }
        com.coint.economy.trade.TradeRequests.request(player, target.getScoreboardName());
        return 1;
    }

    static int tradeAnswer(
            com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, boolean accept) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String from = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "from");
        com.coint.economy.trade.TradeRequests.answer(player, from, accept);
        return 1;
    }

    static int resetAchievements(
            com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx,
            ServerPlayer target) {
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Укажите игрока."));
            return 0;
        }
        com.coint.ui.data.Achievements.reset(target);
        com.coint.ui.network.BpNetwork.sendAchievements(target);
        ctx.getSource().sendSuccess(() -> Component.literal("Достижения сброшены: ")
                .append(target.getName()).withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    static int notifyAll(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        String text = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "text");
        com.coint.ui.network.BpNetwork.notifyAll(text);
        ctx.getSource().sendSuccess(() -> Component.literal("Уведомление отправлено всем")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    static int notifyOne(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        String text = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "text");
        ServerPlayer target;
        try {
            target = net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "target");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден."));
            return 0;
        }
        com.coint.ui.network.BpNetwork.notify(target, text);
        ctx.getSource().sendSuccess(() -> Component.literal("Уведомление отправлено: ")
                .append(target.getName()).withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    static int reset(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx,
                             boolean daily, ServerPlayer target) {
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Укажите игрока."));
            return 0;
        }
        if (daily) {
            com.coint.ui.data.Quests.resetDaily(target);
        } else {
            com.coint.ui.data.Quests.resetWeekly(target);
        }
        com.coint.ui.network.BpNetwork.sendQuests(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        (daily ? "Ежедневные задания сброшены: " : "Недельные задания сброшены: ")
                                + target.getScoreboardName())
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    static int open(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только для игрока."));
            return 0;
        }
        com.coint.ui.network.BpNetwork.openUi(player);
        ctx.getSource().sendSuccess(() -> Component.literal("Открываю COINT меню")
                .withStyle(ChatFormatting.GOLD), false);
        return 1;
    }
}
