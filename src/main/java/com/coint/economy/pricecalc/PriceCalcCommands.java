package com.coint.economy.pricecalc;

import com.coint.economy.CointEconomyMod;
import com.coint.economy.economy.PriceImporter;
import com.coint.economy.network.EconomyNetwork;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "coint_ui",
   bus = Bus.FORGE
)
public final class PriceCalcCommands {
   public static final String PERMISSION = "coint_economy.pricecalc.command";

   private PriceCalcCommands() {
   }

   @SubscribeEvent
   public static void onRegisterCommands(RegisterCommandsEvent event) {
      // The price calculator lives under /coint price; COINT_UI attaches this node.
   }

   /** Node attached to the unified {@code /coint} tree. */
   public static com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> cointSubtree() {
      return subtree("price").build();
   }

   private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> subtree(String name) {
      return Commands.literal(name).requires(PriceCalcCommands::hasAccess)
         .then(Commands.literal("reload")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.RELOAD)))
         .then(Commands.literal("clear")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.CLEAR)))
         .then(Commands.literal("calc")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.CALC)))
         .then(Commands.literal("tooltip")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.TOGGLE_TOOLTIP)))
         .then(Commands.literal("blacklist")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.OPEN_BLACKLIST)))
         .then(Commands.literal("status")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.SHOW_STATUS)))
         .then(Commands.literal("system")
            .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.TOGGLE_SYSTEM))
            .then(Commands.literal("on")
               .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.ENABLE_SYSTEM)))
            .then(Commands.literal("off")
               .executes(c -> execute(c.getSource(), PriceCalcCommandPacket.Action.DISABLE_SYSTEM))))
         .then(Commands.literal("base")
            .then(Commands.literal("tag")
               .then(Commands.argument("id", ResourceLocationArgument.id())
                  .then(Commands.argument("price", DoubleArgumentType.doubleArg(0.0D))
                     .executes(c -> setBasePrice(c, "tag")))))
            .then(Commands.literal("item")
               .then(Commands.argument("id", ResourceLocationArgument.id())
                  .then(Commands.argument("price", DoubleArgumentType.doubleArg(0.0D))
                     .executes(c -> setBasePrice(c, "item")))))
            .then(Commands.literal("fluid")
               .then(Commands.argument("id", ResourceLocationArgument.id())
                  .then(Commands.argument("price", DoubleArgumentType.doubleArg(0.0D))
                     .executes(c -> setBasePrice(c, "fluid"))))));
   }

   private static boolean hasAccess(CommandSourceStack source) {
      Entity entity = source.getEntity();
      if (!(entity instanceof ServerPlayer serverplayer)) {
         return false;
      } else {
         return source.hasPermission(2) || hasAccess(serverplayer);
      }
   }

   static boolean hasAccess(ServerPlayer player) {
      return player.hasPermissions(2);
   }

   private static int execute(CommandSourceStack source, PriceCalcCommandPacket.Action action) {
      ServerPlayer serverplayer;
      try {
         serverplayer = source.getPlayerOrException();
      } catch (Exception exception) {
         return 0;
      }

      PriceCalcNetwork.sendAccess(serverplayer, true);
      PriceCalcNetwork.sendTo(serverplayer, action);
      return 1;
   }

   /** Saves a base price (tag/item/fluid) and retries the pending calculation on the client. */
   private static int setBasePrice(CommandContext<CommandSourceStack> context, String kind) {
      String id = ResourceLocationArgument.getId(context, "id").toString();
      double price = DoubleArgumentType.getDouble(context, "price");
      try {
         if ("tag".equals(kind)) {
            PriceCalcStorage.setTagUnitPrice(id, price);
         } else if ("fluid".equals(kind)) {
            PriceCalcStorage.setFluidUnitPrice(id, price);
         } else {
            PriceCalcStorage.setItemUnitPrice(id, price);
         }
      } catch (Exception exception) {
         context.getSource().sendFailure(Component.literal(
               "Не удалось сохранить базовую цену: " + exception.getMessage()));
         return 0;
      }

      PriceImporter.reload();
      PriceCalcNetwork.broadcastPublicPrices();
      ServerPlayer player = context.getSource().getPlayer();
      if (player != null) {
         PriceCalcNetwork.sendAccess(player, true);
         PriceCalcNetwork.sendTo(player, PriceCalcCommandPacket.Action.RETRY);
         EconomyNetwork.pushSnapshot(player);
      }

      String display = "tag".equals(kind) ? "#" + id : id;
      context.getSource().sendSuccess(() -> Component.literal(
               "Базовая цена " + display + " = " + price).withStyle(ChatFormatting.GOLD), true);
      return 1;
   }
}
