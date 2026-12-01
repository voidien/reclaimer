package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * What a hold taken again brings in ({@link BroughtIn.Ended}; known issue L62, the owner's answers of 2026-12-01: "Keep the first hold's
 * speed within 2 seconds" and "Keep it as a velocity"): it goes on from the last hold on the same frame within two seconds of its end, and
 * brings in, as a velocity, what that one brought and what changed since; never from another frame or later.
 */
class BroughtInTest {
    private static final UUID SHIP = new UUID(1L, 1L);
    private static final UUID OTHER = new UUID(2L, 2L);
    private static final double EPS = 1e-9;

    @Test
    void theSameShipWithinTwoSecondsGoesOnFromTheLastHold() {
        BroughtIn.Ended ended = new BroughtIn.Ended(SHIP, Vec3.ZERO, Vec3.ZERO, 1_000L);
        assertTrue(ended.keeps(SHIP, 1_000L), "taken again on the tick it was let go");
        assertTrue(ended.keeps(SHIP, 1_000L + BroughtIn.KEPT_TICKS), "taken again at the two seconds");
    }

    @Test
    void anotherShipOrALaterHoldIsFresh() {
        BroughtIn.Ended ended = new BroughtIn.Ended(SHIP, Vec3.ZERO, Vec3.ZERO, 1_000L);
        assertFalse(ended.keeps(SHIP, 1_000L + BroughtIn.KEPT_TICKS + 1), "past the two seconds");
        assertFalse(ended.keeps(OTHER, 1_001L), "a jump to another ship");
        assertFalse(ended.keeps(SHIP, 999L), "a time before the end, as a level's clock that went back");
    }

    @Test
    void theSpeedTheFirstFieldGaveIsNotBroughtInAgain() {
        // Stood in the first field (brought in nothing), it fell off its edge at half a block a tick down, and the gap's drag took a little.
        Vec3 brought = new BroughtIn.Ended(SHIP, Vec3.ZERO, new Vec3(0.0, -0.5, 0.0), 1_000L).brought(new Vec3(0.0, -0.48, 0.0));
        assertEquals(0.0, brought.x, EPS);
        assertEquals(0.02, brought.y, EPS, "along the deck's down it brings in nothing");
        // Flown into the first field at 0.3 down, it fell on through the gap: it keeps the 0.3 it flew in with.
        brought = new BroughtIn.Ended(SHIP, new Vec3(0.0, -0.3, 0.0), new Vec3(0.0, -0.7, 0.0), 1_000L).brought(new Vec3(0.0, -0.7, 0.0));
        assertEquals(-0.3, brought.y, EPS);
    }

    @Test
    void aThrustAfterTheHoldEndedIsBroughtInAlongTheNewDown() {
        // Stood on the deck (brought in nothing), it walked off at 0.1 east and thrust to 0.5 east, onto a wall whose down is east: 0.4 is
        // brought in along the wall's down, all of it its own.
        Vec3 brought = new BroughtIn.Ended(SHIP, Vec3.ZERO, new Vec3(0.1, 0.0, 0.0), 1_000L).brought(new Vec3(0.5, 0.0, 0.0));
        assertEquals(0.4, brought.dot(new Vec3(1.0, 0.0, 0.0)), EPS);
        assertEquals(0.0, brought.y, EPS);
    }

    @Test
    void twoSecondsAreFortyTicks() {
        assertEquals(40L, BroughtIn.KEPT_TICKS);
    }
}
