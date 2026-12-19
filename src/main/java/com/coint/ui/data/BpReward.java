package com.coint.ui.data;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * One battle-pass reward: either a real item stack or a virtual amount of gluons.
 *
 * <p>Gluons are not an item, so a money slot keeps the item envelope ({@code id/Count/tag}) and
 * uses the sentinel id {@link #GLUONS_ID}. That way the config file and the sync packet stay a
 * single SNBT string per slot - no format or protocol change - and an older parser simply sees
 * air in that slot.</p>
 */
public final class BpReward {
    /** Sentinel registry id that marks a virtual money slot. */
    public static final String GLUONS_ID = "coint_ui:gluons";
    /** Sentinel registry id that marks a virtual case slot (id + count live in the tag). */
    public static final String CASE_ID = "coint_ui:case";
    /** Fixed-point units per gluon; must match {@code WalletFormat}/{@code GluonMath}. */
    public static final long UNITS_PER_GLUON = 1000L;

    private static final BpReward EMPTY = new BpReward(ItemStack.EMPTY, 0L);
    private static final NumberFormat GROUP = NumberFormat.getIntegerInstance(Locale.ROOT);

    private final ItemStack stack;
    private final long units;
    private final String caseId;
    private final int caseCount;

    private BpReward(ItemStack stack, long units) {
        this(stack, units, "", 0);
    }

    private BpReward(ItemStack stack, long units, String caseId, int caseCount) {
        this.stack = stack;
        this.units = units;
        this.caseId = caseId == null ? "" : caseId;
        this.caseCount = Math.max(0, caseCount);
    }

    public static BpReward empty() {
        return EMPTY;
    }

    public static BpReward item(ItemStack stack) {
        return (stack == null || stack.isEmpty()) ? EMPTY : new BpReward(stack.copy(), 0L);
    }

    /** Virtual reward paid straight into the wallet. {@code units} are milli-gluons. */
    public static BpReward gluons(long units) {
        return units <= 0L ? EMPTY : new BpReward(ItemStack.EMPTY, units);
    }

    /** Virtual case reward; {@code count} cases of {@code id} (scrap/industrial/...). */
    public static BpReward caseReward(String id, int count) {
        return (id == null || id.isBlank() || count <= 0)
                ? EMPTY : new BpReward(ItemStack.EMPTY, 0L, id, count);
    }

    public boolean isEmpty() {
        return !isGluons() && !isCase() && (stack == null || stack.isEmpty());
    }

    public boolean isCase() {
        return !caseId.isEmpty() && caseCount > 0;
    }

    public String caseId() {
        return caseId;
    }

    public int caseCount() {
        return caseCount;
    }

    public boolean isGluons() {
        return units > 0L;
    }

    /** Milli-gluons for a money slot, {@code 0} for an item slot. */
    public long units() {
        return units;
    }

    /**
     * A copy of the item stack, or {@link ItemStack#EMPTY} for a money slot.
     *
     * <p>The copy is mandatory: the same {@code BpReward} instance lives in the shared reward pool
     * for every player, and {@code Inventory.add} consumes/shrinks the stack it is given. Handing
     * out the internal stack emptied the reward for everyone else after the first claim until the
     * next server restart.</p>
     */
    public ItemStack stack() {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    /** True when the same slot would hand the player the same thing (used for no-op checks). */
    public boolean sameAs(BpReward other) {
        if (other == null) return false;
        if (isGluons() || other.isGluons()) return isGluons() && other.isGluons() && units == other.units;
        if (isCase() || other.isCase()) {
            return isCase() && other.isCase() && caseId.equals(other.caseId)
                    && caseCount == other.caseCount;
        }
        return ItemStack.isSameItemSameTags(stack, other.stack);
    }

    /** SNBT for the config file and the sync packet; {@code null} for an empty slot. */
    public String snbt() {
        if (isEmpty()) return null;
        if (isGluons()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", GLUONS_ID);
            tag.putByte("Count", (byte) 1);
            CompoundTag inner = new CompoundTag();
            inner.putLong("amount", units);
            tag.put("tag", inner);
            return tag.toString();
        }
        if (isCase()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", CASE_ID);
            tag.putByte("Count", (byte) 1);
            CompoundTag inner = new CompoundTag();
            inner.putString("case", caseId);
            inner.putInt("count", caseCount);
            tag.put("tag", inner);
            return tag.toString();
        }
        return stack.serializeNBT().toString();
    }

    public static BpReward parse(String snbt) {
        if (snbt == null || snbt.isBlank()) return EMPTY;
        try {
            CompoundTag tag = TagParser.parseTag(snbt);
            if (GLUONS_ID.equals(tag.getString("id"))) {
                return gluons(tag.getCompound("tag").getLong("amount"));
            }
            if (CASE_ID.equals(tag.getString("id"))) {
                CompoundTag inner = tag.getCompound("tag");
                int count = inner.contains("count") ? inner.getInt("count") : 1;
                return caseReward(inner.getString("case"), count);
            }
            return item(ItemStack.of(tag));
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
        if (isCase()) {
            CaseDefinition def = CaseCatalog.find(caseId);
            String name = def == null ? caseId : def.name;
            return caseCount + "x Кейс: " + name;
        }
        return stack.getCount() + "x " + stack.getHoverName().getString();
    }

    /** {@code 315 000 G} - same rules as {@code WalletFormat.format}, plus the currency suffix. */
    public static String money(long units) {
        boolean negative = units < 0L;
        long abs = Math.abs(units);
        long whole = abs / UNITS_PER_GLUON;
        long frac = abs % UNITS_PER_GLUON;

        StringBuilder out = new StringBuilder();
        if (negative) out.append('-');
        out.append(GROUP.format(whole).replace(',', ' '));
        if (frac != 0L) {
            String decimals = String.format(Locale.ROOT, "%03d", frac);
            int end = decimals.length();
            while (end > 0 && decimals.charAt(end - 1) == '0') end--;
            out.append('.').append(decimals, 0, end);
        }
        return out.append(" G").toString();
    }
}
