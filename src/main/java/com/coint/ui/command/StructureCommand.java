package com.coint.ui.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /coint structure export} — dumps a cuboid as a GT-style multiblock pattern.
 *
 * <p>Without arguments it reads the player's WorldEdit selection (wand), so the workflow is:
 * select the built structure with the axe, run the command, send the generated file back.
 * Coordinates can also be passed explicitly as {@code <from> <to>}.</p>
 */
public final class StructureCommand {
    private static final int MAX_SIDE = 48;
    private static final long MAX_VOLUME = 60_000L;

    private StructureCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("structure")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("export")
                        .executes(StructureCommand::exportSelection)
                        .then(Commands.argument("from", BlockPosArgument.blockPos())
                                .then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .executes(StructureCommand::exportCorners))));
    }

    /* ------------------------------------------------------------- entry points */

    private static int exportSelection(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int[] selection = worldEditSelection(player);
        if (selection == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "Нет выделения WorldEdit. Выдели структуру топором (//wand) или укажи координаты: "
                            + "/coint structure export <from> <to>"));
            return 0;
        }
        return write(ctx, player.serverLevel(), selection[0], selection[1], selection[2],
                selection[3], selection[4], selection[5], "worldedit");
    }

    private static int exportCorners(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos a = BlockPosArgument.getLoadedBlockPos(ctx, "from");
        BlockPos b = BlockPosArgument.getLoadedBlockPos(ctx, "to");
        return write(ctx, ctx.getSource().getLevel(),
                Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()),
                "corners");
    }

    /* ------------------------------------------------------------------- writer */

    private static int write(CommandContext<CommandSourceStack> ctx, ServerLevel level,
                             int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                             String source) {
        int sx = maxX - minX + 1, sy = maxY - minY + 1, sz = maxZ - minZ + 1;
        if (sx > MAX_SIDE || sy > MAX_SIDE || sz > MAX_SIDE || (long) sx * sy * sz > MAX_VOLUME) {
            ctx.getSource().sendFailure(Component.literal(
                    "Слишком большой объём: " + sx + "x" + sy + "x" + sz + " (максимум "
                            + MAX_SIDE + " по стороне, " + MAX_VOLUME + " блоков)."));
            return 0;
        }

        Map<String, Character> chars = new LinkedHashMap<>();
        chars.put("minecraft:air", ' ');
        List<String> layers = new ArrayList<>();
        BlockPos controller = null;
        char next = 'A';

        for (int y = minY; y <= maxY; y++) {
            List<String> rows = new ArrayList<>();
            for (int z = minZ; z <= maxZ; z++) {
                StringBuilder row = new StringBuilder();
                for (int x = minX; x <= maxX; x++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    String key = describe(state);
                    Character ch = chars.get(key);
                    if (ch == null) {
                        if (next > 'Z') {
                            ctx.getSource().sendFailure(Component.literal(
                                    "Слишком много разных блоков для одного паттерна (максимум 26)."));
                            return 0;
                        }
                        ch = next++;
                        chars.put(key, ch);
                    }
                    row.append(ch.charValue());
                    if (controller == null && state.getBlock().getDescriptionId().contains("stargate")) {
                        controller = pos;
                    }
                }
                rows.add(row.toString());
            }
            layers.add(String.join("\n", rows));
        }

        StringBuilder out = new StringBuilder();
        out.append("# COINT structure export v1\n");
        out.append("source=").append(source).append('\n');
        out.append("world=").append(level.dimension().location()).append('\n');
        out.append("size=").append(sx).append(',').append(sy).append(',').append(sz).append('\n');
        out.append("min=").append(minX).append(',').append(minY).append(',').append(minZ).append('\n');
        out.append("max=").append(maxX).append(',').append(maxY).append(',').append(maxZ).append('\n');
        if (ctx.getSource().getEntity() instanceof ServerPlayer player) {
            out.append("player_facing=").append(player.getDirection().getName()).append('\n');
        }
        if (controller != null) {
            out.append("controller=").append(controller.getX()).append(',')
                    .append(controller.getY()).append(',').append(controller.getZ()).append('\n');
        }
        out.append("legend:\n");
        for (Map.Entry<String, Character> entry : chars.entrySet()) {
            out.append("  '").append(entry.getValue()).append("' = ").append(entry.getKey()).append('\n');
        }
        out.append("layers (y ascending, rows north->south, chars west->east):\n");
        for (int i = 0; i < layers.size(); i++) {
            out.append("y=").append(minY + i).append('\n').append(layers.get(i)).append('\n');
        }

        Path file = FMLPaths.CONFIGDIR.get().resolve("coint_ui/structure_export.txt");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ctx.getSource().sendFailure(Component.literal("Не смог записать файл: " + e.getMessage()));
            return 0;
        }

        int blocks = chars.size() - 1;
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Паттерн выгружен: " + sx + "x" + sy + "x" + sz + " · блоков: " + blocks)
                .withStyle(ChatFormatting.GREEN), false);
        ctx.getSource().sendSuccess(() -> Component.literal(file.toString())
                .withStyle(ChatFormatting.AQUA)
                .withStyle(style -> style
                        .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, file.toString()))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Скопировать путь")))), false);
        return 1;
    }

    /* ----------------------------------------------------------- WorldEdit bridge */

    /** Reads the WorldEdit selection through reflection: {minX,minY,minZ,maxX,maxY,maxZ} or null. */
    private static int[] worldEditSelection(ServerPlayer player) {
        try {
            Class<?> worldEditClass = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object worldEdit = worldEditClass.getMethod("getInstance").invoke(null);
            Object sessions = worldEditClass.getMethod("getSessionManager").invoke(worldEdit);
            Object session = sessions.getClass()
                    .getMethod("findByName", String.class)
                    .invoke(sessions, player.getGameProfile().getName());
            if (session == null) return null;

            Class<?> adapter = Class.forName("com.sk89q.worldedit.forge.ForgeAdapter");
            Object weWorld = adapter.getMethod("adapt", ServerLevel.class).invoke(null, player.serverLevel());
            Class<?> weWorldClass = Class.forName("com.sk89q.worldedit.world.World");
            Method getSelection = session.getClass().getMethod("getSelection", weWorldClass);
            Object region = getSelection.invoke(session, weWorld);
            if (region == null) return null;

            Object min = region.getClass().getMethod("getMinimumPoint").invoke(region);
            Object max = region.getClass().getMethod("getMaximumPoint").invoke(region);
            int minX = (int) min.getClass().getMethod("getX").invoke(min);
            int minY = (int) min.getClass().getMethod("getY").invoke(min);
            int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
            int maxX = (int) max.getClass().getMethod("getX").invoke(max);
            int maxY = (int) max.getClass().getMethod("getY").invoke(max);
            int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);
            return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
        } catch (Throwable ignored) {
            return null;
        }
    }

    /* ------------------------------------------------------------------- helpers */

    private static String describe(BlockState state) {
        StringBuilder id = new StringBuilder(ForgeRegistries.BLOCKS.getKey(state.getBlock()).toString());
        if (!state.getProperties().isEmpty()) {
            id.append('[');
            boolean first = true;
            for (Property<?> property : state.getProperties()) {
                if (!first) id.append(',');
                first = false;
                id.append(property.getName()).append('=').append(value(state, property));
            }
            id.append(']');
        }
        return id.toString();
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property)).toLowerCase(Locale.ROOT);
    }
}
