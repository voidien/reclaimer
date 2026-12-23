package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The up a held body is drawn by over an edge ({@link Holds#keepLook}, {@link Holds#beginUp}, known issue L226): the server's word of the
 * new face comes a tick or two behind a walking client, so the view must go on from the up it was drawn to, never back to the word's.
 */
class EdgeUpTest {
    private static final UUID SHIP = new UUID(1, 2);
    private static final int TICK = 100;

    /** An up leaning {@code degrees} from +Y toward +X. */
    private static Vec3 leaning(double degrees) {
        return new Vec3(Math.sin(Math.toRadians(degrees)), Math.cos(Math.toRadians(degrees)), 0);
    }

    private static Hold hold(Direction face, double exact) {
        Hold hold = new Hold(SHIP, face, 0.08, Vec3.ZERO);
        hold.exactUp = leaning(exact);
        return hold;
    }

    /** How far off +Y toward +X the body is drawn. */
    private static double drawn(Hold hold, int tick, float partial) {
        Vec3 up = Holds.drawnUp(hold, tick, partial);
        return Math.toDegrees(Math.atan2(up.x, up.y));
    }

    /** Walked to 46 degrees on the top, taken by the east face with the server's word at 39, as a client is told. */
    private static Hold overTheEdge() {
        Hold top = hold(Direction.UP, 43);
        Holds.beginUp(top, TICK);
        top.exactUp = leaning(46);
        Hold east = hold(Direction.EAST, 39);
        Holds.keepLook(top, east, TICK);
        return east;
    }

    @Test
    void theFramesOfTheTickItCrossesInGoOnToTheUpItHad() {
        Hold east = overTheEdge();
        assertEquals(43, drawn(east, TICK, 0.0f), 1.0E-4);
        assertEquals(44.5, drawn(east, TICK, 0.5f), 1.0E-4);
        assertEquals(46, drawn(east, TICK, 1.0f), 1.0E-4);
    }

    @Test
    void theNextTickStartsWhereTheLastWasDrawnTo() {
        Hold east = overTheEdge();
        Holds.beginUp(east, TICK + 1);
        east.exactUp = leaning(49);
        assertEquals(46, drawn(east, TICK + 1, 0.0f), 1.0E-4);
        assertEquals(49, drawn(east, TICK + 1, 1.0f), 1.0E-4);
        // And the tick after that is an ordinary one.
        Holds.beginUp(east, TICK + 2);
        east.exactUp = leaning(52);
        assertEquals(49, drawn(east, TICK + 2, 0.0f), 1.0E-4);
        assertEquals(52, drawn(east, TICK + 2, 1.0f), 1.0E-4);
    }

    /** Two words before its next tick (a corner of three faces): the first face's up still carries over. */
    @Test
    void twoFacesInOneTickKeepTheFirstUp() {
        Hold south = hold(Direction.SOUTH, 30);
        Holds.keepLook(overTheEdge(), south, TICK);
        assertEquals(46, drawn(south, TICK, 1.0f), 1.0E-4);
    }

    /** A body whose own tick doesn't run after the edge is drawn at its up now, not at the old face's for good. */
    @Test
    void aBodyThatDoesNotTickIsDrawnAtItsUpNow() {
        assertEquals(39, drawn(overTheEdge(), TICK + 1, 0.0f), 1.0E-4);
    }
}
