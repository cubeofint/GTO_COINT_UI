package com.coint.ui.data;

import java.text.NumberFormat;
import java.util.Locale;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;

import com.coint.ui.forge.LegacyItems;

/**
 * One battle-pass reward: either a real item stack or a virtual amount of gluons.
 *
 * <p>
 * Gluons are not an item, so a money slot keeps the item envelope ({@code id/Count/tag}) and
 * uses the sentinel id {@link #GLUONS_ID}. That way the config file and the sync packet stay a
 * single SNBT string per slot - no format or protocol change - and an older parser simply sees
 * air in that slot.
 * </p>
 */
public final class BpReward {

    /** Sentinel registry id that marks a virtual money slot. */
    public static final String GLUONS_ID = "coint_ui:gluons";
    /** Fixed-point units per gluon; must match {@code WalletFormat}/{@code GluonMath}. */
    public static final long UNITS_PER_GLUON = 1000L;

    private static final BpReward EMPTY = new BpReward(null, 0L);
    private static final NumberFormat GROUP = NumberFormat.getIntegerInstance(Locale.ROOT);

    private final ItemStack stack;
    private final long units;

    private BpReward(ItemStack stack, long units) {
        this.stack = stack;
        this.units = units;
    }

    public static BpReward empty() {
        return EMPTY;
    }

    public static BpReward item(ItemStack stack) {
        return (LegacyItems.empty(stack)) ? EMPTY : new BpReward(stack.copy(), 0L);
    }

    /** Virtual reward paid straight into the wallet. {@code units} are milli-gluons. */
    public static BpReward gluons(long units) {
        return units <= 0L ? EMPTY : new BpReward(null, units);
    }

    public boolean isEmpty() {
        return !isGluons() && (LegacyItems.empty(stack));
    }

    public boolean isGluons() {
        return units > 0L;
    }

    /** Milli-gluons for a money slot, {@code 0} for an item slot. */
    public long units() {
        return units;
    }

    /** The item stack, or {@code null} for a money slot. */
    public ItemStack stack() {
        return stack == null ? null : stack.copy();
    }

    /** True when the same slot would hand the player the same thing (used for no-op checks). */
    public boolean sameAs(BpReward other) {
        if (other == null) return false;
        if (isGluons() || other.isGluons()) return isGluons() && other.isGluons() && units == other.units;
        return LegacyItems.empty(stack) && LegacyItems.empty(other.stack)
            || LegacyItems.matches(stack, other.stack) && stack.stackSize == other.stack.stackSize;
    }

    /** SNBT for the config file and the sync packet; {@code null} for an empty slot. */
    public String snbt() {
        if (isEmpty()) return null;
        if (isGluons()) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("id", GLUONS_ID);
            tag.setByte("Count", (byte) 1);
            NBTTagCompound inner = new NBTTagCompound();
            inner.setLong("amount", units);
            tag.setTag("tag", inner);
            return tag.toString();
        }
        return LegacyItems.write(stack)
            .toString();
    }

    public static BpReward parse(String snbt) {
        if (snbt == null || snbt.isBlank()) return EMPTY;
        try {
            NBTTagCompound tag = (NBTTagCompound) JsonToNBT.func_150315_a(snbt);
            if (GLUONS_ID.equals(tag.getString("id"))) {
                return gluons(
                    tag.getCompoundTag("tag")
                        .getLong("amount"));
            }
            return item(LegacyItems.read(tag));
        } catch (Throwable t) {
            return EMPTY;
        }
    }

    /**
     * One-line label for logs and admin output: {@code 64x Медный блок} or {@code 5 000 G}.
     * Kept server-safe: no client or rendering classes are touched here.
     */
    public String display() {
        if (isEmpty()) return "-";
        if (isGluons()) return money(units);
        return stack.stackSize + "x " + stack.getDisplayName();
    }

    /** {@code 315 000 G} - same rules as {@code WalletFormat.format}, plus the currency suffix. */
    public static String money(long units) {
        boolean negative = units < 0L;
        long abs = Math.abs(units);
        long whole = abs / UNITS_PER_GLUON;
        long frac = abs % UNITS_PER_GLUON;

        StringBuilder out = new StringBuilder();
        if (negative) out.append('-');
        out.append(
            GROUP.format(whole)
                .replace(',', ' '));
        if (frac != 0L) {
            String decimals = String.format(Locale.ROOT, "%03d", frac);
            int end = decimals.length();
            while (end > 0 && decimals.charAt(end - 1) == '0') end--;
            out.append('.')
                .append(decimals, 0, end);
        }
        return out.append(" G")
            .toString();
    }
}
