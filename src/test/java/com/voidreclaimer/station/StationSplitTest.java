package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** When a heart is known to be on a piece a break cut off its station (t1119d-station-split-heart), as pure data. */
class StationSplitTest {
    private static final UUID HEART = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    @Test
    void aHeartOnAVesselThatIsNoStationWhoseIdAStationNamesWithNoHeartAboardIsCutOff() {
        assertTrue(StationSplit.cutOff(false, HEART, Set.of(HEART)));
        assertTrue(StationSplit.cutOff(false, HEART, Set.of(OTHER, HEART)));
    }

    @Test
    void aHeartOnAStationAlreadyOrNamedByNoStationIsNotCutOff() {
        assertFalse(StationSplit.cutOff(true, HEART, Set.of(HEART)), "its vessel is a station: nothing to mark");
        assertFalse(StationSplit.cutOff(false, HEART, Set.of(OTHER)), "no station names it: an Anchor set on a Helm's hull stays 'not its station'");
        assertFalse(StationSplit.cutOff(false, HEART, Set.of()), "no station is waiting for a heart");
    }

    private static final UUID SHIP_A = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID SHIP_B = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    @Test
    void aStationNamesAnOrphanedHeartOnlyWhenNoHeartOfThatIdIsAboardIt() {
        // A is a station of HEART, with it aboard: nobody is cut off. B is a station of OTHER, whose heart is aboard A's piece's vessel (not B).
        assertEquals(Set.of(), StationSplit.orphaned(Map.of(SHIP_A, HEART), Map.of(SHIP_A, Set.of(HEART))));
        assertEquals(Set.of(HEART), StationSplit.orphaned(Map.of(SHIP_A, HEART), Map.of(SHIP_B, Set.of(HEART))));
        assertEquals(Set.of(HEART), StationSplit.orphaned(Map.of(SHIP_A, HEART), Map.of()), "a station with no heart aboard at all is waiting for it");
        assertEquals(Set.of(OTHER), StationSplit.orphaned(Map.of(SHIP_A, HEART, SHIP_B, OTHER), Map.of(SHIP_A, Set.of(HEART), SHIP_B, Set.of())),
                "each station is judged by its own vessel");
    }
}
