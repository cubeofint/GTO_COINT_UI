package com.coint.ui.command;

import com.coint.ui.leaderboard.LeaderboardPayload;
import com.coint.ui.leaderboard.LeaderboardScreenEntity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** Admin tools for the in-world leaderboard screens. */
public final class BoardCommand {
    private BoardCommand() {}

    /** Panel width in blocks, must match LeaderboardRenderer.SCREEN_W. */
    private static final double PANEL_W = 11.0D;
    private static final int DEFAULT_ANGLE = 30;

    private static final List<String> TYPES = List.of(
            LeaderboardPayload.COMBINED, LeaderboardPayload.WEALTH, LeaderboardPayload.ONLINE);

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("board")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("place")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests((ctx, builder) ->
                                        net.minecraft.commands.SharedSuggestionProvider.suggest(TYPES, builder))
                                .executes(BoardCommand::place)))
                .then(Commands.literal("trio")
                        .executes(BoardCommand::trio)
                        .then(Commands.argument("angle", IntegerArgumentType.integer(-80, 80))
                                .executes(BoardCommand::trio)
                                .then(Commands.argument("distance", IntegerArgumentType.integer(3, 32))
                                        .executes(BoardCommand::trio))))
                .then(Commands.literal("remove").executes(BoardCommand::remove))
                .then(Commands.literal("clear").executes(BoardCommand::clear))
                .then(Commands.literal("refresh").executes(BoardCommand::refresh))
                .then(Commands.literal("list").executes(BoardCommand::list))
                .then(Commands.literal("tech")
                        .executes(BoardCommand::techInfo)
                        .then(Commands.argument("player",
                                        net.minecraft.commands.arguments.EntityArgument.player())
                                .executes(BoardCommand::techInfo)));
    }

    /** Prints everything the tech-race pipeline sees for a player (why they are or are not on the board). */
    private static int techInfo(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer target = ctx.getSource().getPlayer();
        try {
            target = net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "player");
        } catch (Throwable ignored) {
            // no argument: inspect the sender
        }
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игрока: /coint board tech <игрок>"));
            return 0;
        }
        final net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        final java.util.UUID id = target.getUUID();
        StringBuilder out = new StringBuilder();
        out.append("[TechRace] coint_ui ")
                .append(net.minecraftforge.fml.ModList.get().getModContainerById("coint_ui")
                        .map(container -> container.getModInfo().getVersion().toString())
                        .orElse("?"))
                .append(" | ").append(target.getScoreboardName()).append('\n');
        out.append("  lp groups: ")
                .append(com.coint.integration.LuckPermsBridge.groups(id)).append('\n');
        out.append("  lp inherited: ")
                .append(com.coint.integration.LuckPermsBridge.inheritedGroups(id)).append('\n');
        out.append("  ftb ranks: ")
                .append(com.coint.ui.leaderboard.FtbRanksBridge.keys(target)).append('\n');
        out.append("  tiers: ")
                .append(com.coint.economy.economy.EconomyConfig.tradeTiers()).append('\n');
        int epoch = com.coint.ui.leaderboard.TechRaceService.epochOf(target);
        out.append("  epoch: ").append(epoch).append(" (")
                .append(com.coint.ui.leaderboard.TechRaceService.epochName(epoch)).append(")\n");
        out.append("  staff hidden: ")
                .append(com.coint.ui.leaderboard.LeaderboardService.isStaffHidden(id))
                .append('\n');
        out.append("  ftb owner: ")
                .append(com.coint.ui.leaderboard.FTBTeamsBridge.ownerOf(id)).append('\n');
        var entry = com.coint.ui.leaderboard.TechRaceData.get(server).entry(id);
        out.append("  recorded: ").append(entry == null ? "none"
                : (entry.epochName + " (" + entry.epoch + ") @" + entry.reachedSeconds + "s")).append('\n');
        var leaders = com.coint.ui.leaderboard.TechRaceService.leaders(server);
        out.append("  leaders: ").append(leaders.size());
        for (var leader : leaders) {
            out.append(" | ").append(leader.name()).append(' ').append(leader.epochName())
                    .append(' ').append(leader.seconds() / 3600L).append("h");
        }
        for (String line : out.toString().split("\n")) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    private static int place(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            String type = StringArgumentType.getString(ctx, "type").toLowerCase(java.util.Locale.ROOT);
            if (!TYPES.contains(type)) {
                ctx.getSource().sendFailure(Component.literal("Тип: combined, wealth или online."));
                return 0;
            }
            Vec3 pos = placementPos(player);
            // Snap to 45-degree steps so a slightly off crosshair does not rotate the board.
            float yaw = Math.round(player.getYRot() / 45.0F) * 45.0F + 180.0F;
            boolean created = placePanel(player, pos, player.getY() + 0.4D, yaw, type);
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "Экран рейтинга (" + type + (created ? ") поставлен." : ") обновлён."))
                    .withStyle(ChatFormatting.GREEN), true);
            return 1;
        } catch (Throwable throwable) {
            com.coint.ui.CointUiMod.LOGGER.warn("[Board] place failed", throwable);
            ctx.getSource().sendFailure(Component.literal(
                    "Не удалось поставить экран: " + throwable.getClass().getSimpleName()));
            return 0;
        }
    }

    /**
     * Places the three boards as a triptych \__/ : the two side panels meet the centre panel
     * edge to edge and are turned towards the viewer by {@code angle} degrees.
     * Positive angle bends the wings towards the player, negative bends them away (a niche).
     */
    private static int trio(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            int requested = DEFAULT_ANGLE;
            try {
                requested = IntegerArgumentType.getInteger(ctx, "angle");
            } catch (IllegalArgumentException noArgument) {
                // default
            }
            final int angle = requested;
            int requestedDistance = 8;
            try {
                requestedDistance = IntegerArgumentType.getInteger(ctx, "distance");
            } catch (IllegalArgumentException noArgument) {
                // default
            }
            final int distance = requestedDistance;
            double y = player.getY() + 0.4D;
            Vec3 centre = player.getEyePosition().add(player.getLookAngle().scale(distance));
            // Snap the anchor to 0/45/90... so the whole triptych lines up with the build grid.
            float centreYaw = Math.round(player.getYRot() / 45.0F) * 45.0F + 180.0F;
            double yr = Math.toRadians(centreYaw);
            double rx = Math.cos(yr);
            double rz = Math.sin(yr);

            float leftYaw = centreYaw - angle;
            double lr = Math.toRadians(leftYaw);
            Vec3 left = new Vec3(
                    centre.x - PANEL_W / 2.0D * rx - PANEL_W / 2.0D * Math.cos(lr), y,
                    centre.z - PANEL_W / 2.0D * rz - PANEL_W / 2.0D * Math.sin(lr));

            float rightYaw = centreYaw + angle;
            double rr = Math.toRadians(rightYaw);
            Vec3 right = new Vec3(
                    centre.x + PANEL_W / 2.0D * rx + PANEL_W / 2.0D * Math.cos(rr), y,
                    centre.z + PANEL_W / 2.0D * rz + PANEL_W / 2.0D * Math.sin(rr));

            placePanel(player, left, y, leftYaw, LeaderboardPayload.ONLINE);
            placePanel(player, centre, y, centreYaw, LeaderboardPayload.COMBINED);
            placePanel(player, right, y, rightYaw, LeaderboardPayload.WEALTH);

            // Keep the silhouette tidy: mirror-symmetric panels should sit on the same arc.
            com.coint.ui.CointUiMod.LOGGER.info(
                    "[Board] trio placed (angle={}, distance={}, centre={}, {}, {} yaw={})",
                    angle, distance,
                    String.format(java.util.Locale.ROOT, "%.2f", centre.x),
                    String.format(java.util.Locale.ROOT, "%.2f", y),
                    String.format(java.util.Locale.ROOT, "%.2f", centre.z),
                    String.format(java.util.Locale.ROOT, "%.1f", centreYaw));
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "Трио: онлайн \\ общий / богатство, угол " + angle
                                    + "°, дистанция " + distance + ", yaw " + Math.round(centreYaw) + "°.")
                    .withStyle(ChatFormatting.GREEN), true);
            return 1;
        } catch (Throwable throwable) {
            com.coint.ui.CointUiMod.LOGGER.warn("[Board] trio failed", throwable);
            ctx.getSource().sendFailure(Component.literal(
                    "Не удалось поставить трио: " + throwable.getClass().getSimpleName()));
            return 0;
        }
    }

    private static Vec3 placementPos(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 pos = player.getEyePosition().add(look.scale(3.2D));
        net.minecraft.world.phys.HitResult hit = player.pick(6.0D, 0.0F, false);
        if (hit instanceof net.minecraft.world.phys.BlockHitResult blockHit
                && blockHit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            pos = blockHit.getLocation().add(Vec3.atLowerCornerOf(
                    blockHit.getDirection().getNormal()).scale(0.03D));
        }
        return pos;
    }

    /**
     * Moves/creates one screen. An existing screen of the same type nearby is reused, so repeated
     * commands never stack panels on top of each other.
     */
    private static boolean placePanel(ServerPlayer player, Vec3 pos, double y, float yaw, String type) {
        LeaderboardScreenEntity board = existing(player, pos, type);
        boolean created = board == null;
        if (created) {
            board = com.coint.ui.npc.NpcRegistry.LEADERBOARD.get().create(player.level());
            if (board == null) return false;
        }
        board.moveTo(pos.x, y, pos.z, yaw, 0.0F);
        board.setBoardType(type);
        board.rebuild();
        if (created) {
            player.level().addFreshEntity(board);
        }
        com.coint.ui.CointUiMod.LOGGER.info("[Board] {} {} at {},{},{} yaw={} ({})",
                created ? "placed" : "moved", type,
                String.format(java.util.Locale.ROOT, "%.2f", pos.x),
                String.format(java.util.Locale.ROOT, "%.2f", y),
                String.format(java.util.Locale.ROOT, "%.2f", pos.z),
                String.format(java.util.Locale.ROOT, "%.1f", yaw),
                created ? "new" : "reused");
        return created;
    }

    /** Re-uses a screen of the same type nearby, so repeated place calls never stack panels. */
    private static LeaderboardScreenEntity existing(ServerPlayer player, Vec3 pos, String type) {
        return player.level().getEntitiesOfClass(LeaderboardScreenEntity.class,
                        net.minecraft.world.phys.AABB.ofSize(pos, 24.0D, 24.0D, 24.0D))
                .stream()
                .filter(board -> type.equals(board.getBoardType()))
                .filter(board -> board.position().distanceToSqr(pos) <= 36.0D)
                .min(Comparator.comparingDouble(board -> board.position().distanceToSqr(pos)))
                .orElse(null);
    }

    private static LeaderboardScreenEntity nearest(ServerPlayer player) {
        return player.level().getEntitiesOfClass(LeaderboardScreenEntity.class,
                        player.getBoundingBox().inflate(16.0D))
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player;
        try {
            player = ctx.getSource().getPlayerOrException();
        } catch (Exception e) {
            return 0;
        }
        LeaderboardScreenEntity board = nearest(player);
        if (board == null) {
            ctx.getSource().sendFailure(Component.literal("Рядом нет экрана рейтинга."));
            return 0;
        }
        board.discard();
        ctx.getSource().sendSuccess(() -> Component.literal("Экран удалён.")
                .withStyle(ChatFormatting.GRAY), true);
        return 1;
    }

    /** Removes every leaderboard screen around the player (cleans up panels stacked by old builds). */
    private static int clear(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player;
        try {
            player = ctx.getSource().getPlayerOrException();
        } catch (Exception e) {
            return 0;
        }
        List<LeaderboardScreenEntity> boards = player.level().getEntitiesOfClass(
                LeaderboardScreenEntity.class, player.getBoundingBox().inflate(64.0D));
        for (LeaderboardScreenEntity board : boards) {
            board.discard();
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Удалено экранов: " + boards.size())
                .withStyle(ChatFormatting.GRAY), true);
        return boards.isEmpty() ? 0 : 1;
    }

    private static int refresh(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player;
        try {
            player = ctx.getSource().getPlayerOrException();
        } catch (Exception e) {
            return 0;
        }
        LeaderboardScreenEntity.refreshAll(player.getServer());
        int count = LeaderboardScreenEntity.tracked().size();
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Обновлено экранов: " + count)
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        List<LeaderboardScreenEntity> boards = LeaderboardScreenEntity.tracked();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Экранов рейтинга: " + boards.size()).withStyle(ChatFormatting.GOLD), false);
        for (LeaderboardScreenEntity board : boards) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    " · " + board.getBoardType() + " @ "
                            + board.blockPosition().toShortString()
                            + " yaw " + Math.round(board.getYRot())), false);
        }
        return 1;
    }
}
