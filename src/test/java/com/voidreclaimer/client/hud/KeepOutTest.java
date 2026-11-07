package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class KeepOutTest {
    /** The dust meter at the top left: 0 to 90 across, 0 to 44 down. */
    private static final int[] METER = {0, 0, 90, 44};
    /** The pinned objective under it. */
    private static final int[] OBJECTIVE = {0, 46, 104, 74};

    @Test
    void aMarkOnTheMeterMovesUnderIt() {
        assertEquals(45, KeepOut.below(2, 10, 9, 9, List.of(METER), 1));
    }

    @Test
    void aMarkClearOfEveryPieceStays() {
        assertEquals(10, KeepOut.below(200, 10, 9, 9, List.of(METER, OBJECTIVE), 1), "right of the meter");
        assertEquals(44, KeepOut.below(2, 44, 9, 9, List.of(METER), 1), "just under it: the far edge is outside");
        assertEquals(10, KeepOut.below(90, 10, 9, 9, List.of(METER), 1), "just right of it");
    }

    @Test
    void movingPastOnePieceCanLandOnTheNextAndMovesOnAgain() {
        assertEquals(75, KeepOut.below(2, 10, 9, 9, List.of(METER, OBJECTIVE), 1));
        assertEquals(75, KeepOut.below(2, 10, 9, 9, List.of(OBJECTIVE, METER), 1), "in either order");
    }

    @Test
    void aWideLabelBesideTheMeterStillMovesUnderIt() {
        // A label centred on a mark just right of the meter reaches back over the meter's amounts.
        assertEquals(45, KeepOut.below(60, 20, 70, 9, List.of(METER), 1));
    }
}
