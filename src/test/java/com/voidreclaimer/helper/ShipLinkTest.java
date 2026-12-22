package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShipLinkTest {
    private static final double LIMIT = 4.0;

    @Test
    void aBlockInTheWorldIsAlwaysReachedAsItStands() {
        assertEquals(ShipLink.Reach.WORLD, ShipLink.reach(false, false, 0.0, LIMIT));
        assertEquals(ShipLink.Reach.WORLD, ShipLink.reach(false, true, 99.0, LIMIT), "a ship's speed does not matter to a block that is not on it");
    }

    @Test
    void aChestOnALoadedSlowShipIsFollowed() {
        assertEquals(ShipLink.Reach.FOLLOW, ShipLink.reach(true, true, 0.0, LIMIT));
        assertEquals(ShipLink.Reach.FOLLOW, ShipLink.reach(true, true, LIMIT, LIMIT), "at the limit is still slow enough");
    }

    @Test
    void aShipThatIsNotThereIsGoneWhateverItsSpeed() {
        assertEquals(ShipLink.Reach.GONE, ShipLink.reach(true, false, 0.0, LIMIT));
        assertEquals(ShipLink.Reach.GONE, ShipLink.reach(true, false, 99.0, LIMIT));
    }

    @Test
    void aNewShipGivenTheOldOnesPlotIsNotTheDronesShip() {
        java.util.UUID first = new java.util.UUID(1, 1);
        java.util.UUID second = new java.util.UUID(2, 2);
        assertTrue(ShipLink.sameShip(null, second), "a link with no ship found there yet takes the first it finds");
        assertTrue(ShipLink.sameShip(first, new java.util.UUID(1, 1)));
        assertFalse(ShipLink.sameShip(first, second));
        assertEquals(ShipLink.Reach.GONE, ShipLink.reach(true, true, false, 0.0, LIMIT), "another ship in the plot: the drone's ship has gone");
        assertEquals(ShipLink.Reach.FOLLOW, ShipLink.reach(true, true, true, 0.0, LIMIT));
        assertEquals(ShipLink.Reach.WORLD, ShipLink.reach(false, true, false, 0.0, LIMIT), "a block in the world has no ship to lose");
    }

    @Test
    void aShipFasterThanTheLimitIsWaitedFor() {
        assertEquals(ShipLink.Reach.TOO_FAST, ShipLink.reach(true, true, LIMIT + 0.01, LIMIT));
        assertEquals(ShipLink.Reach.TOO_FAST, ShipLink.reach(true, true, 0.01, 0.0), "a limit of nothing keeps drones off every moving ship");
    }

    @Test
    void aFollowingDroneGoesAsFarAsTheShipMovedItsChestOnTopOfItsOwnSpeed() {
        // Ten blocks a second is half a block a tick: a chest moved 0.4 this tick takes the drone 0.4 further than its own 0.35.
        assertEquals(0.4, ShipLink.carry(0.4, 0.5), 1.0e-9);
        assertEquals(0.0, ShipLink.carry(0.0, 0.5), 1.0e-9, "a ship standing still carries nothing");
        assertEquals(0.5, ShipLink.carry(12.0, 0.5), 1.0e-9, "a chest that jumps, a ship moved by a command, is not taken in one step");
        assertEquals(0.0, ShipLink.carry(0.4, 0.0), 1.0e-9, "a limit of nothing carries nothing, as no moving ship is followed");
        // So a drone at a quarter of its speed on a flat battery still closes on a ship faster than itself, at its own speed.
        double ownFlat = 0.35 * 0.25;
        double shipPerTick = 8.0 / 20.0;
        assertTrue(ownFlat + ShipLink.carry(shipPerTick, 0.5) > shipPerTick);
        assertEquals(ShipLink.Reach.FOLLOW, ShipLink.reach(true, true, 8.0, 10.0), "a ship faster than the drone itself is still followed under the limit");
    }

    @Test
    void onlyAWorldBlockOrAFollowedShipCanBeFlownTo() {
        assertTrue(ShipLink.Reach.WORLD.flyable());
        assertTrue(ShipLink.Reach.FOLLOW.flyable());
        assertFalse(ShipLink.Reach.GONE.flyable());
        assertFalse(ShipLink.Reach.TOO_FAST.flyable());
        assertFalse(ShipLink.Reach.ELSEWHERE.flyable());
    }

    @Test
    void aShipItCannotReachShowsInTheMarkAfterTheTripToChargeAndBeforeTheJob() {
        assertEquals(HelperStatus.SHIP_GONE, HelperStatus.of(true, false, false, false, false, false, ShipLink.Reach.GONE));
        assertEquals(HelperStatus.SHIP_FAST, HelperStatus.of(true, false, false, false, false, true, ShipLink.Reach.TOO_FAST));
        assertEquals(HelperStatus.LINKS_AWAY, HelperStatus.of(true, true, false, false, false, false, ShipLink.Reach.ELSEWHERE));
        assertEquals(HelperStatus.IDLE, HelperStatus.of(false, false, false, false, false, false, ShipLink.Reach.ELSEWHERE), "no whole job is no link to wait for");
        assertEquals(HelperStatus.BLOCKED, HelperStatus.of(true, false, true, false, false, false, ShipLink.Reach.GONE), "no way comes first");
        assertEquals(HelperStatus.GOING_HOME, HelperStatus.of(true, false, false, true, false, false, ShipLink.Reach.GONE), "a low drone still goes to charge");
        assertEquals(HelperStatus.IDLE, HelperStatus.of(false, false, false, false, false, false, ShipLink.Reach.GONE), "no job, nothing to wait for");
        assertEquals(HelperStatus.WORKING, HelperStatus.of(true, false, false, false, false, false, ShipLink.Reach.FOLLOW));
        // The synced bytes keep their meaning: the new words sit after the seven older ones.
        assertEquals(7, HelperStatus.SHIP_GONE.ordinal());
        assertEquals(8, HelperStatus.SHIP_FAST.ordinal());
        assertEquals(9, HelperStatus.LINKS_AWAY.ordinal());
        assertTrue(HelperStatus.SHIP_GONE.holdsForShip() && HelperStatus.SHIP_FAST.holdsForShip() && HelperStatus.LINKS_AWAY.holdsForShip());
        assertFalse(HelperStatus.WORKING.holdsForShip() || HelperStatus.WAITING.holdsForShip() || HelperStatus.BLOCKED.holdsForShip());
        assertFalse(HelperStatus.SHIP_GONE.onTripToCharge());
        assertFalse(HelperStatus.SHIP_FAST.onTripToCharge());
        assertFalse(HelperStatus.LINKS_AWAY.onTripToCharge());
    }
}
