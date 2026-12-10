package com.coint.blocks.newyear;

import com.coint.blocks.base.PropBlock;
import net.minecraft.world.level.block.Block;

/** Decorated New Year tree: one block, model is four blocks tall (cubes + alpha detail planes). */
public class ChristmasTreeBlock extends PropBlock {
    public ChristmasTreeBlock(Properties properties) {
        super(properties, Block.box(2.0D, 0.0D, 2.0D, 14.0D, 16.0D, 14.0D));
    }
}
