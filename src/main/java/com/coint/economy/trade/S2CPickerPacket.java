package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** One page of the terminal picker, already filtered and sorted on the server. */
public record S2CPickerPacket(net.minecraft.core.BlockPos consolePos, int source, int page,
                              int pages, int total, java.util.List<MEContent> rows) {

    public S2CPickerPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), readRows(buf));
    }

    private static java.util.List<MEContent> readRows(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(buf.readVarInt(), TerminalPickPacket.PAGE_SIZE));
        java.util.List<MEContent> rows = new java.util.ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(MEContent.read(buf));
        }
        return rows;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(consolePos);
        buf.writeVarInt(source);
        buf.writeVarInt(page);
        buf.writeVarInt(pages);
        buf.writeVarInt(total);
        java.util.List<MEContent> safe = rows == null ? java.util.List.of() : rows;
        buf.writeVarInt(Math.min(safe.size(), TerminalPickPacket.PAGE_SIZE));
        for (int i = 0; i < safe.size() && i < TerminalPickPacket.PAGE_SIZE; i++) {
            safe.get(i).write(buf);
        }
    }

    public static void handle(S2CPickerPacket packet, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
        net.minecraftforge.network.NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (net.minecraftforge.fml.loading.FMLEnvironment.dist
                    == net.minecraftforge.api.distmarker.Dist.CLIENT) {
                com.coint.economy.client.mui.ClientPickerData.set(packet);
            }
        });
        context.setPacketHandled(true);
    }
}
