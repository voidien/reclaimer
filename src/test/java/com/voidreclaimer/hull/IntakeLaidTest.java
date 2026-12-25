package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** An Intake can lie on every face with its mouth to every side, from two models and the turns a block state file has. */
class IntakeLaidTest {
    @Test
    void everyFaceAndSideHasItsOwnModel() {
        Set<IntakeBlock.Laid> laid = new HashSet<>();
        for (Direction facing : Direction.values()) {
            for (Direction mouth : Direction.values()) {
                if (mouth.getAxis() != facing.getAxis()) {
                    laid.add(IntakeBlock.Laid.of(facing, mouth));
                }
            }
        }
        assertEquals(24, laid.size());
    }

    /** The turns are the game's own: x 90 lays a floor's model on a wall that looks north, as {@link OnFace} has it. */
    @Test
    void theTurnsAreTheOnesABlockStateMakes() {
        for (Direction local : Direction.values()) {
            assertEquals(OnFace.world(Direction.NORTH, local), IntakeBlock.Laid.turn(local, 90, 0));
            assertEquals(OnFace.world(Direction.EAST, local), IntakeBlock.Laid.turn(local, 90, 90));
            assertEquals(OnFace.world(Direction.DOWN, local), IntakeBlock.Laid.turn(local, 180, 0));
        }
        assertEquals(new IntakeBlock.Laid(false, 0, 0), IntakeBlock.Laid.of(Direction.UP, Direction.NORTH));
        assertEquals(new IntakeBlock.Laid(false, 0, 270), IntakeBlock.Laid.of(Direction.UP, Direction.WEST));
        assertEquals(new IntakeBlock.Laid(true, 90, 0), IntakeBlock.Laid.of(Direction.NORTH, Direction.WEST));
    }
}
