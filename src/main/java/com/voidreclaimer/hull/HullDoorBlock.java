package com.voidreclaimer.hull;

import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;

/** A Hull Door: a steel door two blocks tall that opens by hand and by redstone ({@link HullDoors}). */
public class HullDoorBlock extends DoorBlock {
    public HullDoorBlock(BlockSetType type, Properties properties) {
        super(type, properties);
    }
}
