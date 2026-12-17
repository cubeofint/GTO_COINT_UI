package com.coint.ui.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /coint card <player>} — sends the compact player card to the caller.
 * Server-side on purpose: chat click events run commands on the server, not on the client.
 */
public final class CardCommand {
    private CardCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("card")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider
                                .suggest(ctx.getSource().getServer().getPlayerNames(), builder))
                        .executes(CardCommand::open));
    }

    private static int open(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player;
        try {
            player = ctx.getSource().getPlayerOrException();
        } catch (Exception e) {
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "player");
        com.coint.ui.playerinfo.PlayerCardData card =
                com.coint.ui.playerinfo.PlayerCardData.build(player.getServer(), name);
        com.coint.ui.network.BpNetwork.sendCard(player, card);
        return card == null ? 0 : 1;
    }
}
