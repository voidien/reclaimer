package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RiderTicksTest {
    @Test
    void aVehicleThatDidNotTickWasSkipped() {
        assertTrue(RiderTicks.skipped(7, 100, 7, 100));
    }

    @Test
    void aVehicleThatTickedWasNot() {
        assertFalse(RiderTicks.skipped(7, 101, 7, 100));
    }

    @Test
    void aNewVehicleHasNothingToCompareWith() {
        assertFalse(RiderTicks.skipped(8, 100, 7, 100));
    }

    /** i066: every vehicle on a ship is watched at once, each against its own count from the tick before. */
    @Test
    void eachVehicleIsComparedWithItsOwnLastCount() {
        RiderTicks.Seen seen = new RiderTicks.Seen();
        seen.saw(7, 100);
        seen.saw(9, 40);
        seen.next();
        assertTrue(seen.skipped(7, 100), "the seat that stood still was skipped");
        assertFalse(seen.skipped(9, 41), "the one that ticked was not");
        assertFalse(seen.skipped(8, 100), "a vehicle first seen now has nothing to compare with");
    }

    /** Its count is kept after this tick's own tick of it, so a vehicle skipped tick after tick is caught every time, not every other. */
    @Test
    void aVehicleSkippedAgainAfterBeingTickedHereIsCaughtAgain() {
        RiderTicks.Seen seen = new RiderTicks.Seen();
        seen.saw(7, 100);
        seen.next();
        assertTrue(seen.skipped(7, 100));
        seen.saw(7, 101); // ticked here, so its count moved on
        seen.next();
        assertTrue(seen.skipped(7, 101), "the world skipped it again");
    }

    /** A vehicle gone from a tick (left the ship, or the client lost it) is forgotten, and one back later starts afresh. */
    @Test
    void aVehicleNotSeenForATickIsForgotten() {
        RiderTicks.Seen seen = new RiderTicks.Seen();
        seen.saw(7, 100);
        seen.next();
        seen.next();
        assertEquals(0, seen.remembered());
        assertFalse(seen.skipped(7, 100));
    }
}
