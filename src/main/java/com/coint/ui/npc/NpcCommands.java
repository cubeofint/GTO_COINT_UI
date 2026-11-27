package com.coint.ui.npc;

import com.coint.ui.CointUiMod;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * NPC administration under {@code /coint npc}: spawn, remove, list, teleport and reset boards.
 */
public final class NpcCommands {

    private static final SuggestionProvider<CommandSourceStack> KIND_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    List.of("Engineer", "Chemist", "Geologist", "Witch"), builder);

    /** Suggests the standard ids plus every NPC/statue actually present in the world. */
    private static final SuggestionProvider<CommandSourceStack> ALL_IDS =
            (ctx, builder) -> {
                java.util.Set<String> ids = new java.util.LinkedHashSet<>(
                        List.of("Engineer", "Chemist", "Geologist", "Witch"));
                for (ServerLevel level : ctx.getSource().getServer().getAllLevels()) {
                    for (Entity entity : level.getEntities().getAll()) {
                        if (entity instanceof NpcEntity npc) ids.add(npc.getNpcId());
                    }
                }
                String prefix = builder.getRemainingLowerCase();
                for (String id : ids) {
                    if (prefix.isEmpty() || id.toLowerCase(java.util.Locale.ROOT).startsWith(prefix)) {
                        builder.suggest(id);
                    }
                }
                return builder.buildFuture();
            };

    private NpcCommands() {}

    /** Node attached to the unified {@code /coint} tree. */
    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("npc")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(KIND_IDS)
                                .executes(NpcCommands::spawn)))
                .then(Commands.literal("remove")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(ALL_IDS)
                                .executes(NpcCommands::remove)))
                .then(Commands.literal("list")
                        .executes(NpcCommands::list))
                .then(Commands.literal("statue")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (ServerPlayer player : ctx.getSource().getServer()
                                            .getPlayerList().getPlayers()) {
                                        builder.suggest(player.getGameProfile().getName());
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(NpcCommands::statueName)
                                .then(Commands.argument("subtitle",
                                                StringArgumentType.greedyString())
                                        .executes(NpcCommands::statueSubtitle))))
                .then(Commands.literal("tp")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(ALL_IDS)
                                .executes(NpcCommands::teleport)))
                .then(Commands.literal("reset")
                        .executes(ctx -> reset(ctx, self(ctx), null))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> reset(ctx,
                                        EntityArgument.getPlayers(ctx, "players"), null))
                                .then(Commands.argument("npc", StringArgumentType.word())
                                        .suggests(ALL_IDS)
                                        .executes(ctx -> reset(ctx,
                                                EntityArgument.getPlayers(ctx, "players"),
                                                StringArgumentType.getString(ctx, "npc"))))));
    }

    /* ------------------------------------------------------------------ spawn */

    private static int spawn(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Спавн NPC — только от игрока: стань на место."));
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "id").trim();
        if (id.isEmpty() || id.length() > 32) {
            source.sendFailure(Component.literal("Некорректный id NPC."));
            return 0;
        }

        HitResult hit = player.pick(6.0D, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("Наведись на блок (до 6 блоков)."));
            return 0;
        }

        BlockPos pos = blockHit.getBlockPos().relative(blockHit.getDirection());
        ServerLevel level = player.serverLevel();
        if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) {
            source.sendFailure(Component.literal("Здесь нет места для NPC."));
            return 0;
        }

        boolean moved = false;
        List<NpcEntity> existing = new ArrayList<>();
        for (ServerLevel lvl : source.getServer().getAllLevels()) {
            for (Entity entity : lvl.getEntities().getAll()) {
                if (entity instanceof NpcEntity npc && npc.getNpcId().equalsIgnoreCase(id)) {
                    existing.add(npc);
                }
            }
        }
        for (NpcEntity npc : existing) {
            npc.discard();
            moved = true;
        }

        NpcEntity npc = NpcRegistry.NPC.get().create(level);
        if (npc == null) {
            source.sendFailure(Component.literal("Не удалось создать NPC."));
            return 0;
        }
        npc.setNpcId(id);
        npc.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                player.getMainHandItem().copy());
        npc.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                player.getYRot(), 0.0F);
        npc.setYHeadRot(player.getYRot());
        npc.setYBodyRot(player.getYRot());
        level.addFreshEntity(npc);

        String verb = moved ? "перемещён" : "создан";
        source.sendSuccess(() -> Component.literal("NPC " + id + " " + verb + "."), true);
        return 1;
    }

    /* ----------------------------------------------------------------- statue */

    private static int statueName(CommandContext<CommandSourceStack> ctx) {
        return statue(ctx, "");
    }

    private static int statueSubtitle(CommandContext<CommandSourceStack> ctx) {
        return statue(ctx, StringArgumentType.getString(ctx, "subtitle"));
    }

    private static int statue(CommandContext<CommandSourceStack> ctx, String rawSubtitle) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Статую ставят только от игрока."));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name").trim();
        if (name.isEmpty()) {
            source.sendFailure(Component.literal("Укажи ник игрока."));
            return 0;
        }

        ServerPlayer online = source.getServer().getPlayerList().getPlayerByName(name);
        com.mojang.authlib.GameProfile profile = online != null
                ? online.getGameProfile()
                : source.getServer().getProfileCache() == null ? null
                : source.getServer().getProfileCache().get(name).orElse(null);
        java.util.UUID uuid = profile != null ? profile.getId()
                : java.util.UUID.nameUUIDFromBytes(
                        ("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String display = profile != null ? profile.getName() : name;

        HitResult hit = player.pick(6.0D, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) {
            source.sendFailure(Component.literal("Наведись на блок (до 6 блоков)."));
            return 0;
        }
        BlockPos pos = blockHit.getBlockPos().relative(blockHit.getDirection());
        ServerLevel level = player.serverLevel();
        if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) {
            source.sendFailure(Component.literal("Здесь нет места для статуи."));
            return 0;
        }

        String id = "statue_" + display;
        for (ServerLevel lvl : source.getServer().getAllLevels()) {
            for (Entity entity : lvl.getEntities().getAll()) {
                if (entity instanceof NpcEntity npc && npc.getNpcId().equalsIgnoreCase(id)) {
                    npc.discard();
                }
            }
        }

        NpcEntity statue = NpcRegistry.NPC.get().create(level);
        if (statue == null) {
            source.sendFailure(Component.literal("Не удалось создать статую."));
            return 0;
        }
        String subtitle = rawSubtitle == null ? "" : rawSubtitle.trim();
        if (subtitle.startsWith("\\n")) subtitle = subtitle.substring(2).trim();
        subtitle = subtitle.replace("\\n", " ").replace("\n", " ").trim();

        statue.setStatueIdentity(uuid, display, subtitle);
        statue.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                net.minecraft.world.item.ItemStack.EMPTY);
        statue.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                player.getYRot(), 0.0F);
        statue.setYHeadRot(player.getYRot());
        statue.setYBodyRot(player.getYRot());
        level.addFreshEntity(statue);

        source.sendSuccess(() -> Component.literal("Статуя " + display + " поставлена."), true);
        return 1;
    }

    /* ----------------------------------------------------------------- remove */

    private static int remove(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        String id = StringArgumentType.getString(ctx, "id").trim();
        int removed = 0;
        for (ServerLevel lvl : source.getServer().getAllLevels()) {
            for (Entity entity : lvl.getEntities().getAll()) {
                if (entity instanceof NpcEntity npc && npc.getNpcId().equalsIgnoreCase(id)) {
                    npc.discard();
                    removed++;
                }
            }
        }
        if (removed == 0) {
            source.sendFailure(Component.literal("NPC " + id + " не найден."));
            return 0;
        }
        final int count = removed;
        source.sendSuccess(() -> Component.literal("NPC " + id + " удалён (" + count + ")."), true);
        return 1;
    }

    /* ------------------------------------------------------------------- list */

    private static int list(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer viewer = source.getPlayer();
        List<String> lines = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) {
            for (Entity entity : level.getEntities().getAll()) {
                if (!(entity instanceof NpcEntity npc)) continue;
                BlockPos pos = npc.blockPosition();
                String line = npc.getNpcId()
                        + " — " + level.dimension().location()
                        + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
                if (viewer != null && viewer.level() == level) {
                    line += " (" + Math.round(Math.sqrt(viewer.distanceToSqr(npc))) + " м)";
                }
                lines.add(line);
            }
        }
        if (lines.isEmpty()) {
            source.sendFailure(Component.literal("NPC не найдены."));
            return 0;
        }
        lines.sort(String::compareToIgnoreCase);
        source.sendSuccess(() -> Component.literal("NPC: " + lines.size())
                .withStyle(ChatFormatting.GOLD), false);
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal("  " + line)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return lines.size();
    }

    /* --------------------------------------------------------------------- tp */

    private static int teleport(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Телепорт к NPC — только от игрока."));
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "id").trim();
        NpcEntity npc = find(source, id);
        if (npc == null) {
            source.sendFailure(Component.literal("NPC " + id + " не найден."));
            return 0;
        }
        if (!(npc.level() instanceof ServerLevel level)) {
            source.sendFailure(Component.literal("NPC в недоступном измерении."));
            return 0;
        }
        player.teleportTo(level, npc.getX(), npc.getY(), npc.getZ(),
                player.getYRot(), player.getXRot());
        source.sendSuccess(() -> Component.literal("Телепорт к NPC " + id)
                .withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /* ------------------------------------------------------------------ reset */

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игроков (@a) или запусти от игрока."));
            return List.of();
        }
        return List.of(player);
    }

    private static int reset(CommandContext<CommandSourceStack> ctx,
                             Collection<ServerPlayer> targets, String npcId) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            if (npcId == null || npcId.isBlank()) {
                NpcQuests.resetContracts(target);
            } else {
                NpcQuests.resetContracts(target, npcId);
            }
        }
        String who = npcId == null || npcId.isBlank() ? "все NPC" : npcId;
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Контракты сброшены (" + who + "): " + targets.size() + " игр.")
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    /* ---------------------------------------------------------------- helpers */

    private static NpcEntity find(CommandSourceStack source, String id) {
        for (ServerLevel level : source.getServer().getAllLevels()) {
            for (Entity entity : level.getEntities().getAll()) {
                if (entity instanceof NpcEntity npc && npc.getNpcId().equalsIgnoreCase(id)) {
                    return npc;
                }
            }
        }
        return null;
    }
}
