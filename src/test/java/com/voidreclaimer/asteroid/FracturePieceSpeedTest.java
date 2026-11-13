package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** A piece's push goes along its own way out, turned with the piece: a piece of a turned piece leaves through its pit ({@link Fracture#push}). */
class FracturePieceSpeedTest {
    private static void near(Vector3d want, Vector3d got) {
        assertTrue(want.distance(got) < 1e-9, "wanted " + want + ", got " + got);
    }

    @Test
    void aPieceOfARockInTheWorldGoesItsWayOut() {
        near(new Vector3d(0, 2, 0), Fracture.push(new Quaterniond(), Direction.UP, 2.0));
        near(new Vector3d(-3, 0, 0), Fracture.push(new Quaterniond(), Direction.WEST, 3.0));
    }

    @Test
    void thePushTurnsWithThePiece() {
        // A quarter turn about east carries the piece's up to the world's south (+Z).
        near(new Vector3d(0, 0, 2), Fracture.push(new Quaterniond().rotateX(Math.PI / 2), Direction.UP, 2.0));
        // A half turn about up sends its north (-Z) to the world's south.
        near(new Vector3d(0, 0, 1.5), Fracture.push(new Quaterniond().rotateY(Math.PI), Direction.NORTH, 1.5));
    }
}
