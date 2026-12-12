package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LookWorldLayoutTest {
    @Test
    void eachStopStartsAGapPastTheLastOnesEnd() {
        // A stop reaching 5 west and 5 east, one only east (12 long), one only west (3 long).
        List<LookWorldLayout.Extent> extents = List.of(new LookWorldLayout.Extent(-5, 5), new LookWorldLayout.Extent(0, 11),
                new LookWorldLayout.Extent(-2, 0));
        int[] anchors = LookWorldLayout.anchors(extents, 4);
        // The first's west end at 0; the next west end at 10 + 1 + 4 = 15; that one ends at 26, so the third's west end is at 31.
        assertArrayEquals(new int[] {5, 15, 33}, anchors);
    }

    @Test
    void noTwoStopsTouchHoweverFarEachReaches() {
        List<LookWorldLayout.Extent> extents = List.of(new LookWorldLayout.Extent(-60, 70), new LookWorldLayout.Extent(-3, 2),
                new LookWorldLayout.Extent(0, 0), new LookWorldLayout.Extent(-130, 0));
        int[] anchors = LookWorldLayout.anchors(extents, LookWorldLayout.GAP);
        for (int stop = 1; stop < extents.size(); stop++) {
            int lastEast = anchors[stop - 1] + extents.get(stop - 1).max();
            int west = anchors[stop] + extents.get(stop).min();
            assertTrue(west - lastEast - 1 == LookWorldLayout.GAP, "stop " + stop + " is " + (west - lastEast - 1) + " blocks from the last");
        }
    }

    @Test
    void aStopEndingBeforeItStartsIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new LookWorldLayout.Extent(3, -3));
    }
}
