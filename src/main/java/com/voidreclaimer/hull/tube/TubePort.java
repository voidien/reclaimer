package com.voidreclaimer.hull.tube;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * An open end of a part of a tube, seen from inside it: the way through goes on into {@code cell}, one block along {@code way}. On a slanting
 * tube, whose way through climbs like stairs, the block after that is along {@code step}; a straight end has none.
 */
public record TubePort(Vec3i cell, Direction way, @Nullable Direction step) {
    /** The same end seen from the part that joins it there. */
    public TubePort mate() {
        return new TubePort(cell.relative(way, -1), way.getOpposite(), step == null ? null : step.getOpposite());
    }

    TubePort turned(TubeTurn turn, Vec3i from) {
        return new TubePort(turn.turn(cell).offset(from), turn.turn(way), step == null ? null : turn.turn(step));
    }

    public BlockPos pos() {
        return new BlockPos(cell);
    }
}
