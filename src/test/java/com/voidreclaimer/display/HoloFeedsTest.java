package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Which camera feeds a Holo Projector shows (holo-feed-own-vessel; the owner's answer to n1218d-cam-feed-projector): only a camera on the
 * projector's own vessel, every loaded copy of the id aboard; none on a projector in the plain world.
 */
class HoloFeedsTest {
    private static final UUID SHIP = new UUID(1, 1);
    private static final UUID OTHER = new UUID(2, 2);

    @Test
    void aCameraOnTheProjectorsOwnVesselIsShown() {
        assertNull(HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(SHIP))));
    }

    @Test
    void aCameraOnAnotherVesselOrOnNoneIsRefusedNotAboard() {
        assertEquals(HoloFeeds.NOT_ABOARD, HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(OTHER))));
        assertEquals(HoloFeeds.NOT_ABOARD, HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(null))));
        // No camera of the id loaded: nothing says it is aboard.
        assertEquals(HoloFeeds.NOT_ABOARD, HoloFeeds.why(SHIP, List.of()));
    }

    @Test
    void aProjectorOnNoVesselShowsNoFeedEvenOfACameraBesideIt() {
        assertEquals(HoloFeeds.NO_VESSEL, HoloFeeds.why(null, List.of(new HoloFeeds.Seen(null))));
        assertEquals(HoloFeeds.NO_VESSEL, HoloFeeds.why(null, List.of()));
        assertEquals("no_vessel", HoloFeeds.NO_VESSEL);
        assertEquals("not_aboard", HoloFeeds.NOT_ABOARD);
    }

    @Test
    void twoCamerasOfOneIdAreShownOnlyWhenEveryCopyIsAboard() {
        // A creative copy: the feed path may show either copy, by a measure of its own, so one copy elsewhere refuses, whichever comes first.
        assertEquals(HoloFeeds.NOT_ABOARD, HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(SHIP), new HoloFeeds.Seen(OTHER))));
        assertEquals(HoloFeeds.NOT_ABOARD, HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(OTHER), new HoloFeeds.Seen(SHIP))));
        assertEquals(HoloFeeds.NOT_ABOARD, HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(SHIP), new HoloFeeds.Seen(null))));
        assertNull(HoloFeeds.why(SHIP, List.of(new HoloFeeds.Seen(SHIP), new HoloFeeds.Seen(SHIP))));
    }
}
