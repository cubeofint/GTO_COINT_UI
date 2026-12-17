package com.coint.ui.command;

import com.coint.blocks.stargate.StargateGizmo;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /coint stargate gizmo ...} — live tuning of the gate model placement. */
public final class StargateCommand {

    private StargateCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("stargate")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("gizmo")
                        .executes(StargateCommand::show)
                        .then(Commands.literal("show").executes(StargateCommand::show))
                        .then(Commands.literal("reset").executes(ctx -> {
                            StargateGizmo.Data d = StargateGizmo.get();
                            d.scale = 0.95F;
                            d.offsetX = 0.5F;
                            d.offsetY = 0F;
                            d.offsetZ = 0.5F;
                            d.yaw = 180F;
                            d.pitch = 0F;
                            d.ringTopUnits = 109F;
                            StargateGizmo.save();
                            return feedback(ctx, "gizmo: сброшено");
                        }))
                        .then(Commands.literal("scale")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0.01F, 5F))
                                        .executes(ctx -> {
                                            StargateGizmo.get().scale = FloatArgumentType.getFloat(ctx, "value");
                                            StargateGizmo.save();
                                            return feedback(ctx, "scale = " + StargateGizmo.get().scale);
                                        })))
                        .then(Commands.literal("offset")
                                .then(Commands.argument("x", FloatArgumentType.floatArg(-32F, 32F))
                                        .then(Commands.argument("y", FloatArgumentType.floatArg(-32F, 32F))
                                                .then(Commands.argument("z", FloatArgumentType.floatArg(-32F, 32F))
                                                        .executes(ctx -> {
                                                            StargateGizmo.Data d = StargateGizmo.get();
                                                            d.offsetX = FloatArgumentType.getFloat(ctx, "x");
                                                            d.offsetY = FloatArgumentType.getFloat(ctx, "y");
                                                            d.offsetZ = FloatArgumentType.getFloat(ctx, "z");
                                                            StargateGizmo.save();
                                                            return feedback(ctx, "offset = "
                                                                    + d.offsetX + " " + d.offsetY + " " + d.offsetZ);
                                                        })))))
                        .then(Commands.literal("rotate")
                                .then(Commands.argument("yaw", FloatArgumentType.floatArg(-360F, 360F))
                                        .executes(ctx -> {
                                            StargateGizmo.get().yaw = FloatArgumentType.getFloat(ctx, "yaw");
                                            StargateGizmo.save();
                                            return feedback(ctx, "yaw = " + StargateGizmo.get().yaw);
                                        })
                                        .then(Commands.argument("pitch", FloatArgumentType.floatArg(-180F, 180F))
                                                .executes(ctx -> {
                                                    StargateGizmo.Data d = StargateGizmo.get();
                                                    d.yaw = FloatArgumentType.getFloat(ctx, "yaw");
                                                    d.pitch = FloatArgumentType.getFloat(ctx, "pitch");
                                                    StargateGizmo.save();
                                                    return feedback(ctx, "yaw = " + d.yaw + ", pitch = " + d.pitch);
                                                }))))
                        .then(Commands.literal("ringtop")
                                .then(Commands.argument("units", FloatArgumentType.floatArg(0F, 400F))
                                        .executes(ctx -> {
                                            StargateGizmo.get().ringTopUnits = FloatArgumentType.getFloat(ctx, "units");
                                            StargateGizmo.save();
                                            return feedback(ctx, "ringTop = " + StargateGizmo.get().ringTopUnits);
                                        }))));
    }

    private static int show(CommandContext<CommandSourceStack> ctx) {
        StargateGizmo.Data d = StargateGizmo.get();
        return feedback(ctx, "scale=" + d.scale + " offset=" + d.offsetX + " " + d.offsetY + " " + d.offsetZ
                + " yaw=" + d.yaw + " pitch=" + d.pitch + " ringTop=" + d.ringTopUnits);
    }

    private static int feedback(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }
}
