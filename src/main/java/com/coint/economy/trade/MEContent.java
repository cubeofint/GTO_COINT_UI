package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** One ME item plus its real amount and base gluon price, used by the "sell" picker. */
public record MEContent(ItemStack item, long amount, long basePrice) {

    public void write(FriendlyByteBuf buf) {
        buf.writeItem(item == null ? ItemStack.EMPTY : item.copyWithCount(1));
        buf.writeVarLong(Math.max(0L, amount));
        buf.writeVarLong(Math.max(0L, basePrice));
    }

    public static MEContent read(FriendlyByteBuf buf) {
        return new MEContent(buf.readItem(), buf.readVarLong(), buf.readVarLong());
    }
}
