package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.BayCopies;
import org.junit.jupiter.api.Test;

class BayDiffReadoutTest {
    @Test
    void aDamagedVesselSaysWhatAHoldWouldMarkWhatIsOwedAndWhatIsUnreached() {
        // 100 copied: 75 held, 2 ghosts, 12 empty (10 reached), 3 not loaded, 2 not its own, 1 unreadable, 5 moving; room for 4 more ghosts.
        var diff = new BayCopies.Diff(100, 75, 2, 12, 3, 2, 1, 5, 10, 4, false, false);
        assertEquals(4, diff.marked());
        assertEquals(6, diff.overRoom());
        assertEquals(2, diff.unreached());
        var lines = BayDiffReadout.lines("vessel", diff);
        assertTrue(lines.get(0).contains("100 blocks; now 75 held, 2 ghosts already, 12 empty, 3 not loaded, 2 no longer its own, 1 of a mod that is gone, 5 on a moving"), lines.get(0));
        assertEquals("  A hold would leave 4 ghosts; 6 over the room (4 left, blockWear.mostGhosts), owed to the next hold; 2 unreached (no block of the vessel near), never marked.",
                lines.get(1));
    }

    @Test
    void aSplitPieceMarksNothing() {
        var diff = new BayCopies.Diff(100, 10, 0, 90, 0, 0, 0, 0, 90, 64, true, false);
        assertEquals(0, diff.marked());
        assertEquals(0, diff.unreached());
        assertTrue(BayDiffReadout.lines("piece", diff).get(1).contains("may be a piece that kept the id in a split"));
    }

    @Test
    void aWholeVesselMarksNothing() {
        var diff = new BayCopies.Diff(50, 50, 0, 0, 0, 0, 0, 0, 0, 64, false, false);
        assertTrue(BayDiffReadout.lines("whole", diff).get(1).contains("no copied place is empty"));
    }
}
