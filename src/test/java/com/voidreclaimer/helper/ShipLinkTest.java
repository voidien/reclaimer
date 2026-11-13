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
    void aShipFasterThanTheLimitIsWaitedFor() {
        assertEquals(ShipLink.Reach.TOO_FAST, ShipLink.reach(true, true, LIMIT + 0.01, LIMIT));
        assertEquals(ShipLink.Reach.TOO_FAST, ShipLink.reach(true, true, 0.01, 0.0), "a limit of nothing keeps drones off every moving ship");
    }

    @Test
    void onlyAWorldBlockOrAFollowedShipCanBeFlownTo() {
        assertTrue(ShipLink.Reach.WORLD.flyable());
        assertTrue(ShipLink.Reach.FOLLOW.flyable());
        assertFalse(ShipLink.Reach.GONE.flyable());
        assertFalse(ShipLink.Reach.TOO_FAST.flyable());
    }

    @Test
    void aShipItCannotReachShowsInTheMarkAfterTheTripToChargeAndBeforeTheJob() {
        assertEquals(HelperStatus.SHIP_GONE, HelperStatus.of(true, false, false, false, false, false, ShipLink.Reach.GONE));
        assertEquals(HelperStatus.SHIP_FAST, HelperStatus.of(true, false, false, false, false, true, ShipLink.Reach.TOO_FAST));
        assertEquals(HelperStatus.BLOCKED, HelperStatus.of(true, false, true, false, false, false, ShipLink.Reach.GONE), "no way comes first");
        assertEquals(HelperStatus.GOING_HOME, HelperStatus.of(true, false, false, true, false, false, ShipLink.Reach.GONE), "a low drone still goes to charge");
        assertEquals(HelperStatus.IDLE, HelperStatus.of(false, false, false, false, false, false, ShipLink.Reach.GONE), "no job, nothing to wait for");
        assertEquals(HelperStatus.WORKING, HelperStatus.of(true, false, false, false, false, false, ShipLink.Reach.FOLLOW));
        // The synced bytes keep their meaning: the new words sit after the seven older ones.
        assertEquals(7, HelperStatus.SHIP_GONE.ordinal());
        assertEquals(8, HelperStatus.SHIP_FAST.ordinal());
        assertFalse(HelperStatus.SHIP_GONE.onTripToCharge());
        assertFalse(HelperStatus.SHIP_FAST.onTripToCharge());
    }
}
