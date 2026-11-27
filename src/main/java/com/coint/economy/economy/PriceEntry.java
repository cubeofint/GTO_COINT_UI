package com.coint.economy.economy;

/**
 * Virtual price of one registered item, in gluons.
 *
 * <p>Prices are "virtual": they do not live on the item stack. They power the exchange
 * window (COINT_UI), the calculator and the admin dashboard rankings.</p>
 */
public final class PriceEntry {
    private final String itemId;   // registry path, e.g. "minecraft:diamond"
    private final long price;      // gluons per one item
    private final String source;   // MAN / FLAT / CMP / DEMO
    private final String recipe;   // recipe id from the calculator, or "flat"

    public PriceEntry(String itemId, long price, String source) {
        this(itemId, price, source, "");
    }

    public PriceEntry(String itemId, long price, String source, String recipe) {
        this.itemId = itemId;
        this.price = price;
        this.source = source;
        this.recipe = recipe == null ? "" : recipe;
    }

    public String itemId() { return itemId; }
    public long price() { return price; }
    public String source() { return source; }
    public String recipe() { return recipe; }
}
