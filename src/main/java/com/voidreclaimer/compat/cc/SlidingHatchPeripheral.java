package com.voidreclaimer.compat.cc;

import com.voidreclaimer.hull.MovingDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Lua functions of the Sliding Hatch: its whole door ({@link MovingDoorPeripheral}). Partway, the blocks its panels have cleared let
 * things through, a whole block at a time from the side away from the wall; {@code getSize()} is {@code {blocks, travel}}.
 */
public final class SlidingHatchPeripheral extends MovingDoorPeripheral {
    public SlidingHatchPeripheral(Level level, BlockPos pos) {
        super(level, pos, "sliding_hatch", MovingDoor.SLIDING);
    }
}
