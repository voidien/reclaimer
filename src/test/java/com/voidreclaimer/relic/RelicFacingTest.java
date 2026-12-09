package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

/** A watching wreck's turns point its north end the nearest way toward its target (relic-stories-minds). */
class RelicFacingTest {
    @Test
    void northEastSouthWestTakeTheirQuarterTurns() {
        assertEquals(0, RelicFacing.turnsToward(0, -100), "a target due north");
        assertEquals(1, RelicFacing.turnsToward(100, 0), "a target due east");
        assertEquals(2, RelicFacing.turnsToward(0, 100), "a target due south");
        assertEquals(3, RelicFacing.turnsToward(-100, 0), "a target due west");
    }

    @Test
    void theLongerOffsetWins() {
        assertEquals(0, RelicFacing.turnsToward(30, -100), "mostly north");
        assertEquals(1, RelicFacing.turnsToward(100, 99), "mostly east");
        assertEquals(2, RelicFacing.turnsToward(-60, 61), "mostly south");
        assertEquals(3, RelicFacing.turnsToward(-100, -40), "mostly west");
    }

    /** The turns, taken as the game's own rotations, really carry the template's north end (a cell 5 north) toward the target. */
    @Test
    void theTurnedNorthEndPointsAtTheTarget() {
        double[][] targets = {{0, -100}, {100, 10}, {-20, 100}, {-100, 0}, {70, -71}, {-90, 89}};
        for (double[] target : targets) {
            BlockPos front = new BlockPos(0, 0, -5).rotate(Rotation.values()[RelicFacing.turnsToward(target[0], target[1])]);
            double towards = front.getX() * target[0] + front.getZ() * target[1];
            double best = 5 * Math.max(Math.abs(target[0]), Math.abs(target[1]));
            assertEquals(best, towards, 1e-9, "the north end turned for " + target[0] + ", " + target[1] + " lies at " + front);
        }
    }
}
