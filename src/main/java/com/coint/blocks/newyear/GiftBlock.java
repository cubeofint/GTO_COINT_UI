package com.coint.blocks.newyear;

import com.coint.blocks.base.PropBlock;
import net.minecraft.world.level.block.Block;

/** Wrapped gift box; {@code height} is a fraction of the block used by the collision shape. */
public class GiftBlock extends PropBlock {
    public GiftBlock(Properties properties, float height) {
        super(properties, Block.box(2.0D, 0.0D, 2.0D, 14.0D, 16.0D * height, 14.0D));
    }
}
