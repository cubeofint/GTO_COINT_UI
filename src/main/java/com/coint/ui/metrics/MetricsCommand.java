package com.coint.ui.metrics;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /coint metrics} — OP-only UI with premium purchases and case statistics. */
public final class MetricsCommand {
    private MetricsCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("metrics")
                .requires(src -> src.hasPermission(2))
                .executes(MetricsCommand::open);
    }

    private static int open(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Available to players only."));
            return 0;
        }
        com.coint.ui.network.MetricsNetwork.send(player, MetricsData.toJson(ctx.getSource().getServer()));
        return 1;
    }
}
