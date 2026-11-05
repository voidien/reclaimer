package com.voidreclaimer.compat.cc;

import com.voidreclaimer.hull.MovingDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Lua functions of the Iris Hatch: its whole iris ({@link MovingDoorPeripheral}). Partway, the segments the round opening covers let
 * things through, from the middle out; {@code getSize()} is {@code {blocks, width, height}}.
 */
public final class IrisHatchPeripheral extends MovingDoorPeripheral {
    public IrisHatchPeripheral(Level level, BlockPos pos) {
        super(level, pos, "iris_hatch", MovingDoor.IRIS);
    }
}
