package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/**
 * One wire-ready row of the global buy-order board (скупка).
 *
 * <p>No coordinates travel: {@code buyId} is an opaque per-session id resolved on the server.
 * {@code fits} means the buyer's ME can accept the item right now, {@code funded} means the buyer
 * can pay for the <b>whole</b> remaining amount (a smaller sale may still pass).</p>
 */
public record BuyOrderEntry(long buyId, String buyer, boolean own, boolean offline, boolean fits,
                            boolean funded, ItemStack item, long price, String tier,
                            int remaining) {

    public void write(FriendlyByteBuf buf) {
        buf.writeVarLong(buyId);
        buf.writeUtf(buyer == null ? "" : buyer, 32);
        buf.writeBoolean(own);
        buf.writeBoolean(offline);
        buf.writeBoolean(fits);
        buf.writeBoolean(funded);
        buf.writeItem(item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1));
        buf.writeVarLong(Math.max(0L, price));
        buf.writeUtf(tier == null ? "" : tier, 32);
        buf.writeVarInt(Math.max(0, remaining));
    }

    public static BuyOrderEntry read(FriendlyByteBuf buf) {
        return new BuyOrderEntry(buf.readVarLong(), buf.readUtf(32), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readItem(),
                buf.readVarLong(), buf.readUtf(32), buf.readVarInt());
    }

    /** Client-side status: what the row can do right now. */
    public String status() {
        if (own) return "МОЯ ЗАЯВКА";
        if (offline) return "ОФЛАЙН";
        if (remaining <= 0) return "ЗАКРЫТА";
        if (!fits) return "МЭ СКУПЩИКА ЗАБИТА";
        if (!funded) return "НЕТ ДЕНЕГ";
        return "ЖДЁТ ТОВАР";
    }
}
