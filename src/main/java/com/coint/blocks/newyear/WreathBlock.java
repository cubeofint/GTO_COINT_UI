package com.coint.blocks.newyear;

import com.coint.blocks.base.WallPropBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

import java.util.EnumMap;
import java.util.Map;

/** Wall-mounted New Year wreath. */
public class WreathBlock extends WallPropBlock {
    public WreathBlock(Properties properties) {
        super(properties, shapes());
    }

    private static Map<Direction, net.minecraft.world.phys.shapes.VoxelShape> shapes() {
        Map<Direction, net.minecraft.world.phys.shapes.VoxelShape> map = new EnumMap<>(Direction.class);
        map.put(Direction.NORTH, Block.box(1.0D, 1.0D, 14.5D, 15.0D, 15.0D, 16.0D));
        map.put(Direction.SOUTH, Block.box(1.0D, 1.0D, 0.0D, 15.0D, 15.0D, 1.5D));
        map.put(Direction.WEST, Block.box(14.5D, 1.0D, 1.0D, 16.0D, 15.0D, 15.0D));
        map.put(Direction.EAST, Block.box(0.0D, 1.0D, 1.0D, 1.5D, 15.0D, 15.0D));
        return map;
    }
}
