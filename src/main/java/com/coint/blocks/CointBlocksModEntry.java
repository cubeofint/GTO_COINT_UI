package com.coint.blocks;

import net.minecraftforge.fml.common.Mod;

/**
 * Logical mod entry for the {@code coint_blocks} namespace.
 *
 * <p>The COINT jar ships several namespaces ({@code coint_ui}, {@code coint_blocks},
 * {@code coint_cosmetics}, {@code coint_economy}); registering each as its own mod entry makes
 * Jade/EMI/tooltips show a readable name instead of the raw namespace.</p>
 */
@Mod("coint_blocks")
public final class CointBlocksModEntry {
    public CointBlocksModEntry() {
        // No setup here: blocks are registered by CointBlocksMod from the coint_ui entry.
    }
}
