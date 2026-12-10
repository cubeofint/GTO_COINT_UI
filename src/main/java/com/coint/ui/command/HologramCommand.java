package com.coint.ui.command;

import com.coint.ui.hologram.Holograms;
import com.coint.ui.network.BpNetwork;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** {@code /coint hologram moon|remove} — decorative God Forge neutron star. */
public final class HologramCommand {
    private static final double REMOVE_RADIUS = 64.0D;

    private HologramCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("hologram")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("moon")
                        .executes(ctx -> moon(ctx, 0.15F))
                        .then(Commands.argument("scale", FloatArgumentType.floatArg(0.02F, 20F))
                                .executes(ctx -> moon(ctx,
                                        FloatArgumentType.getFloat(ctx, "scale")))))
                .then(Commands.literal("remove")
                        .executes(HologramCommand::remove)
                        .then(Commands.literal("all").executes(HologramCommand::removeAll)));
    }

    private static int moon(CommandContext<CommandSourceStack> ctx, float scale)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        // Anchor at the player's centre, not in front of the camera: the hologram is a world object.
        Vec3 pos = player.getBoundingBox().getCenter();
        Holograms.add(player.getServer(), level, pos, scale, 0F);
        BpNetwork.broadcastHolograms(player.getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Голограмма Кузницы Богов: " + fmt(pos) + " · масштаб " + scale)
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Holograms.Entry removed = Holograms.removeNearest(
                player.getServer(), player.serverLevel(), player.position(), REMOVE_RADIUS);
        if (removed == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "Рядом нет голограмм (радиус " + (int) REMOVE_RADIUS + " блоков)."));
            return 0;
        }
        BpNetwork.broadcastHolograms(player.getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Голограмма удалена: " + String.format(java.util.Locale.ROOT,
                                "%.1f %.1f %.1f", removed.x(), removed.y(), removed.z()))
                .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int removeAll(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int removed = Holograms.removeAll(player.getServer(), player.serverLevel());
        if (removed <= 0) {
            ctx.getSource().sendFailure(Component.literal(
                    "В этом измерении нет голограмм."));
            return 0;
        }
        BpNetwork.broadcastHolograms(player.getServer());
        int count = removed;
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Удалено голограмм: " + count)
                .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static String fmt(Vec3 pos) {
        return String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", pos.x, pos.y, pos.z);
    }
}
