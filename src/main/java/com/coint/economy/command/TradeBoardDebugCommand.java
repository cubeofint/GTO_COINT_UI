package com.coint.economy.command;

import com.coint.economy.trade.TradeBoardGizmo;
import com.coint.ui.CointUiMod;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /coint econ exchange debugboard ...} - live tuning of the terminal board position.
 * Every successful command writes the current values to latest.log as a single
 * {@code [TRADEBOARD] right=... front=... up=... width=... height=...} line.
 */
public final class TradeBoardDebugCommand {
    private TradeBoardDebugCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree(String literal) {
        return Commands.literal(literal)
                .then(Commands.literal("debugboard")
                        .executes(TradeBoardDebugCommand::openUi)
                        .then(Commands.literal("ui").executes(TradeBoardDebugCommand::openUi))
                        .then(Commands.literal("show").executes(TradeBoardDebugCommand::show))
                        .then(Commands.literal("log").executes(TradeBoardDebugCommand::show))
                        .then(Commands.literal("reset").executes(ctx -> {
                            TradeBoardGizmo.reset();
                            return feedback(ctx);
                        }))
                        .then(Commands.literal("nudge")
                                .then(Commands.argument("dRight", DoubleArgumentType.doubleArg(-4D, 4D))
                                        .then(Commands.argument("dFront", DoubleArgumentType.doubleArg(-4D, 4D))
                                                .then(Commands.argument("dUp", DoubleArgumentType.doubleArg(-4D, 4D))
                                                        .executes(ctx -> {
                                                            TradeBoardGizmo.Data d = TradeBoardGizmo.get();
                                                            d.right += (float) DoubleArgumentType.getDouble(ctx, "dRight");
                                                            d.front += (float) DoubleArgumentType.getDouble(ctx, "dFront");
                                                            d.up += (float) DoubleArgumentType.getDouble(ctx, "dUp");
                                                            TradeBoardGizmo.save();
                                                            return feedback(ctx);
                                                        })))))
                        .then(Commands.literal("right")
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(-4D, 4D))
                                        .executes(ctx -> {
                                            TradeBoardGizmo.get().right = (float) DoubleArgumentType.getDouble(ctx, "value");
                                            TradeBoardGizmo.save();
                                            return feedback(ctx);
                                        })))
                        .then(Commands.literal("front")
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(-4D, 4D))
                                        .executes(ctx -> {
                                            TradeBoardGizmo.get().front = (float) DoubleArgumentType.getDouble(ctx, "value");
                                            TradeBoardGizmo.save();
                                            return feedback(ctx);
                                        })))
                        .then(Commands.literal("up")
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(-4D, 4D))
                                        .executes(ctx -> {
                                            TradeBoardGizmo.get().up = (float) DoubleArgumentType.getDouble(ctx, "value");
                                            TradeBoardGizmo.save();
                                            return feedback(ctx);
                                        })))
                        .then(Commands.literal("width")
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.1D, 4D))
                                        .executes(ctx -> {
                                            TradeBoardGizmo.get().width = (float) DoubleArgumentType.getDouble(ctx, "value");
                                            TradeBoardGizmo.save();
                                            return feedback(ctx);
                                        })))
                        .then(Commands.literal("height")
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.1D, 8D))
                                        .executes(ctx -> {
                                            TradeBoardGizmo.get().height = (float) DoubleArgumentType.getDouble(ctx, "value");
                                            TradeBoardGizmo.save();
                                            return feedback(ctx);
                                        }))));
    }

    private static int openUi(CommandContext<CommandSourceStack> ctx) {
        try {
            var player = ctx.getSource().getPlayer();
            if (player == null) {
                ctx.getSource().sendFailure(Component.literal("Только для игрока."));
                return 0;
            }
            com.coint.economy.network.EconomyNetwork.openBoardDebug(player);
            return 1;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[TRADEBOARD] cannot open UI: {}", t.toString());
            return feedback(ctx);
        }
    }

    private static int show(CommandContext<CommandSourceStack> ctx) {
        return feedback(ctx);
    }

    private static int feedback(CommandContext<CommandSourceStack> ctx) {
        String summary = TradeBoardGizmo.describe();
        CointUiMod.LOGGER.info(summary);
        ctx.getSource().sendSuccess(() -> Component.literal(summary).withStyle(ChatFormatting.AQUA), false);
        if (ctx.getSource().getPlayer() != null) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "debugboard: right — левее/правее, front — наружу/внутрь, up — выше/ниже")
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }
}
