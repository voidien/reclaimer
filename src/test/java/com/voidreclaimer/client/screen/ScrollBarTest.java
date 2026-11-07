package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScrollBarTest {
    /** The Replicator's design list: 5 rows of 22 px. */
    private static final int TOP = 38;
    private static final int HEIGHT = 110;

    @Test
    void aListThatFitsHasNoBar() {
        assertFalse(new ScrollBar(TOP, HEIGHT, 5, 5).needed());
        assertFalse(new ScrollBar(TOP, HEIGHT, 5, 0).needed());
        assertTrue(new ScrollBar(TOP, HEIGHT, 5, 6).needed());
    }

    @Test
    void theThumbShowsHowMuchIsInView() {
        assertEquals(55, new ScrollBar(TOP, HEIGHT, 5, 10).thumbHeight());
        // A long list's thumb stays big enough to grab.
        assertEquals(ScrollBar.MIN_THUMB, new ScrollBar(TOP, HEIGHT, 5, 500).thumbHeight());
    }

    @Test
    void theThumbRunsTheWholeTrack() {
        ScrollBar bar = new ScrollBar(TOP, HEIGHT, 5, 12);
        assertEquals(TOP, bar.thumbTop(0));
        assertEquals(TOP + HEIGHT - bar.thumbHeight(), bar.thumbTop(bar.furthest()));
        // An offset out of range (the list got shorter) still draws inside the track.
        assertEquals(TOP + HEIGHT - bar.thumbHeight(), bar.thumbTop(99));
        assertEquals(TOP, bar.thumbTop(-3));
    }

    @Test
    void draggingTheThumbGivesBackItsOffset() {
        for (int total : new int[] {6, 12, 37, 500}) {
            ScrollBar bar = new ScrollBar(TOP, HEIGHT, 5, total);
            int travel = HEIGHT - bar.thumbHeight();
            // A list with more offsets than the thumb has pixels to travel can only come back to within one pixel's worth of rows.
            int slack = bar.furthest() <= travel ? 0 : (int) Math.ceil((double) bar.furthest() / travel);
            for (int offset = 0; offset <= bar.furthest(); offset++) {
                // Grabbed 3 px into the thumb and held still: the list stays where it is.
                int back = bar.offsetAt(bar.thumbTop(offset) + 3, 3);
                assertEquals(offset, back, slack, "total " + total + ", offset " + offset);
            }
        }
    }

    @Test
    void draggingPastTheEndsStopsThere() {
        ScrollBar bar = new ScrollBar(TOP, HEIGHT, 5, 12);
        assertEquals(0, bar.offsetAt(TOP - 50, 0));
        assertEquals(bar.furthest(), bar.offsetAt(TOP + HEIGHT + 50, 0));
    }

    @Test
    void aClickOnTheTrackCentresTheThumbThere() {
        ScrollBar bar = new ScrollBar(TOP, HEIGHT, 5, 12);
        assertEquals(bar.furthest(), bar.offsetAt(TOP + HEIGHT - 1, bar.thumbHeight() / 2.0));
        assertEquals(0, bar.offsetAt(TOP + 1, bar.thumbHeight() / 2.0));
        assertTrue(bar.onThumb(TOP, 0));
        assertFalse(bar.onThumb(TOP + HEIGHT - 1, 0));
    }
}
