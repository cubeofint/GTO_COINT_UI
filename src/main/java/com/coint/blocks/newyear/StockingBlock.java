package com.coint.blocks.newyear;

import com.coint.blocks.base.WallPropBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** Wall-mounted knitted Christmas stocking. */
public class StockingBlock extends WallPropBlock {
    public StockingBlock(Properties properties) {
        super(properties, shapes());
    }

    private static Map<Direction, VoxelShape> shapes() {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        map.put(Direction.NORTH, Block.box(4.0D, 0.0D, 13.0D, 13.0D, 16.0D, 16.0D));
        map.put(Direction.SOUTH, Block.box(3.0D, 0.0D, 0.0D, 12.0D, 16.0D, 3.0D));
        map.put(Direction.WEST, Block.box(13.0D, 0.0D, 3.0D, 16.0D, 16.0D, 12.0D));
        map.put(Direction.EAST, Block.box(0.0D, 0.0D, 4.0D, 3.0D, 16.0D, 13.0D));
        return map;
    }
}
