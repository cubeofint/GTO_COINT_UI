package com.coint.blocks.crafting;

import com.coint.blocks.core.CointBlocksMod;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Network channel for the Workbench Pattern recipe selector.
 *
 * <p>Shift-right-clicking a Workbench Pattern asks the server for the list of loaded
 * Synthesis Horizon recipes. The client shows an icon list, and clicking a row sends
 * the selected recipe id back; the server validates it and writes it into the held
 * pattern stack.</p>
 */
public final class WorkbenchPatternNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointBlocksMod.MOD_ID, "workbench_pattern"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private WorkbenchPatternNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OpenSelectorPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenSelectorPacket::encode)
                .decoder(OpenSelectorPacket::decode)
                .consumerMainThread(OpenSelectorPacket::handle)
                .add();
        CHANNEL.messageBuilder(SelectRecipePacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SelectRecipePacket::encode)
                .decoder(SelectRecipePacket::decode)
                .consumerMainThread(SelectRecipePacket::handle)
                .add();
    }

    /* ---------------------------------------------------------------- client */

    public static void openSelectorOnServer(ServerPlayer player, Level level, ItemStack patternStack) {
        if (player == null || level == null) return;

        List<PatternOption> options = new ArrayList<>();
        for (CraftingRecipe recipe : WorkbenchRecipeUtil.all(level)) {
            int minSize = WorkbenchRecipeUtil.minSize(recipe);
            if (minSize != 9 && minSize != 11 && minSize != 13) continue;
            ItemStack result = recipe.getResultItem(RegistryAccess.EMPTY).copy();
            if (result.isEmpty()) continue;
            options.add(new PatternOption(recipe.getId().toString(), result, minSize));
        }
        options.sort(Comparator.comparingInt(PatternOption::minSize)
                .thenComparing(option -> option.result().getHoverName().getString(),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(PatternOption::recipeId));
        String current = WorkbenchPatternItem.getRecipeId(patternStack);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new OpenSelectorPacket(List.copyOf(options), current == null ? "" : current));
    }

    public static void selectRecipe(String recipeId) {
        if (recipeId == null || recipeId.isBlank()) return;
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new SelectRecipePacket(recipeId));
    }

    /* --------------------------------------------------------------- packets */

    public record PatternOption(String recipeId, ItemStack result, int minSize) {}

    public static final class OpenSelectorPacket {
        final List<PatternOption> options;
        final String currentRecipeId;

        public OpenSelectorPacket(List<PatternOption> options, String currentRecipeId) {
            this.options = options == null ? List.of() : List.copyOf(options);
            this.currentRecipeId = currentRecipeId == null ? "" : currentRecipeId;
        }

        static void encode(OpenSelectorPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.options.size());
            for (PatternOption option : packet.options) {
                buf.writeUtf(option.recipeId(), 256);
                buf.writeVarInt(option.minSize());
                buf.writeNbt(option.result().save(new CompoundTag()));
            }
            buf.writeUtf(packet.currentRecipeId, 256);
        }

        static OpenSelectorPacket decode(FriendlyByteBuf buf) {
            int count = buf.readVarInt();
            if (count < 0 || count > 512) count = 0;
            List<PatternOption> options = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                String id = buf.readUtf(256);
                int minSize = buf.readVarInt();
                CompoundTag tag = buf.readNbt();
                ItemStack stack = tag == null ? ItemStack.EMPTY : ItemStack.of(tag);
                options.add(new PatternOption(id, stack, minSize));
            }
            String current = buf.readUtf(256);
            return new OpenSelectorPacket(options, current);
        }

        static void handle(OpenSelectorPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().setPacketHandled(true);
            if (!ctx.get().getDirection().getReceptionSide().isClient()) return;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.coint.blocks.crafting.client.WorkbenchPatternSelectScreen.open(
                            packet.options, packet.currentRecipeId));
        }
    }

    public static final class SelectRecipePacket {
        final String recipeId;

        public SelectRecipePacket(String recipeId) {
            this.recipeId = recipeId == null ? "" : recipeId;
        }

        static void encode(SelectRecipePacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.recipeId, 256);
        }

        static SelectRecipePacket decode(FriendlyByteBuf buf) {
            return new SelectRecipePacket(buf.readUtf(256));
        }

        static void handle(SelectRecipePacket packet, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().setPacketHandled(true);
            ServerPlayer player = ctx.get().getSender();
            if (player == null || packet.recipeId.isBlank()) return;

            ItemStack stack = findHeldPattern(player);
            if (stack.isEmpty()) {
                player.displayClientMessage(Component.translatable(
                        "coint_blocks.workbench_pattern.hold_required"), true);
                return;
            }
            ResourceLocation id;
            try {
                id = new ResourceLocation(packet.recipeId);
            } catch (Throwable t) {
                return;
            }
            CraftingRecipe recipe = WorkbenchRecipeUtil.find(player.serverLevel(), id);
            if (recipe == null) return;
            int minSize = WorkbenchRecipeUtil.minSize(recipe);
            if (minSize != 9 && minSize != 11 && minSize != 13) return;

            if (stack.getItem() instanceof WorkbenchPatternItem patternItem) {
                patternItem.encode(stack, id);
            } else {
                return;
            }
            player.getInventory().setChanged();
            if (player.containerMenu != null) {
                player.containerMenu.broadcastChanges();
            }
            ItemStack result = recipe.getResultItem(RegistryAccess.EMPTY);
            player.displayClientMessage(Component.translatable(
                    "coint_blocks.workbench_pattern.selected", result.getHoverName()), true);
        }
    }

    private static ItemStack findHeldPattern(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof WorkbenchPatternItem) return main;
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof WorkbenchPatternItem) return off;
        return ItemStack.EMPTY;
    }
}
