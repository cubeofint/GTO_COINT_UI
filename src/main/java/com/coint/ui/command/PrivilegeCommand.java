package com.coint.ui.command;

import com.coint.ui.playerinfo.Privilege;
import com.coint.ui.playerinfo.PrivilegeOverrides;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code /coint priv set|clear|list} — local privilege overrides.
 * Used on servers without LuckPerms (or to force a tier for a screenshot); LuckPerms always wins
 * when no override is set.
 */
public final class PrivilegeCommand {
    private PrivilegeCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("priv")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .then(Commands.argument("group", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        java.util.Arrays.stream(Privilege.values())
                                                                .filter(v -> v != Privilege.PLAYER && v != Privilege.PREMIUM)
                                                                .map(v -> v.name().toLowerCase(Locale.ROOT))
                                                                .toList(), builder))
                                        .executes(PrivilegeCommand::set))))
                .then(Commands.literal("clear")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(PrivilegeCommand::clear)))
                .then(Commands.literal("list").executes(PrivilegeCommand::list));
    }

    private static int set(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        String name = StringArgumentType.getString(ctx, "player");
        String group = StringArgumentType.getString(ctx, "group");
        UUID id = resolve(server, name);
        if (id == null) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден: " + name));
            return 0;
        }
        Privilege privilege = Privilege.of(group);
        PrivilegeOverrides.get(server).set(id, group);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        name + " → " + privilege.label + " (override: " + group + ")")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        String name = StringArgumentType.getString(ctx, "player");
        UUID id = resolve(server, name);
        if (id == null) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден: " + name));
            return 0;
        }
        PrivilegeOverrides.get(server).set(id, null);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Override снят: " + name + " (теперь LuckPerms/дефолт)")
                .withStyle(ChatFormatting.GRAY), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        Map<UUID, String> all = PrivilegeOverrides.get(server).all();
        if (all.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Override'ов нет — используется LuckPerms / Premium / Игрок.")
                    .withStyle(ChatFormatting.GRAY), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Override'ы привилегий: " + all.size()).withStyle(ChatFormatting.GOLD), false);
        for (Map.Entry<UUID, String> entry : all.entrySet()) {
            String name = nameOf(server, entry.getKey());
            ctx.getSource().sendSuccess(() -> Component.literal(
                    " · " + name + " → " + entry.getValue()), false);
        }
        return 1;
    }

    private static String nameOf(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return online.getScoreboardName();
        try {
            Optional<GameProfile> profile = server.getProfileCache() == null
                    ? Optional.empty() : server.getProfileCache().get(id);
            if (profile.isPresent() && profile.get().getName() != null) {
                return profile.get().getName();
            }
        } catch (Throwable ignored) { }
        return id.toString().substring(0, 8);
    }

    private static UUID resolve(MinecraftServer server, String name) {
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) return online.getUUID();
        try {
            Optional<GameProfile> profile = server.getProfileCache() == null
                    ? Optional.empty() : server.getProfileCache().get(name);
            if (profile.isPresent() && profile.get().getId() != null) {
                return profile.get().getId();
            }
        } catch (Throwable ignored) { }
        return null;
    }
}
