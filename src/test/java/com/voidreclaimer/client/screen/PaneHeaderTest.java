package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.hud.HudShortFormsTest;

import org.junit.jupiter.api.Test;

/** A pane's header (the UI redo's shared widgets): how full it is, as a count and a bar that warns near full and when full. */
class PaneHeaderTest {
    @Test
    void theBarIsCyanThenAmberFromFourFifthsThenRedWhenFull() {
        assertEquals(Kit.CYAN, PaneHeader.colour(0, 5));
        assertEquals(Kit.CYAN, PaneHeader.colour(3, 5));
        assertEquals(Kit.CAUTION, PaneHeader.colour(4, 5), "four of five is near full");
        assertEquals(Kit.CYAN, PaneHeader.colour(7, 10));
        assertEquals(Kit.CAUTION, PaneHeader.colour(8, 10));
        assertEquals(Kit.CRITICAL, PaneHeader.colour(5, 5), "full");
        assertEquals(Kit.CRITICAL, PaneHeader.colour(12, 10), "past full: an output that overflowed its slots");
        assertEquals(Kit.CRITICAL, PaneHeader.colour(0, 0), "a pane that holds nothing is full");
    }

    @Test
    void theBarFillsByShareAndNeverPastItsWidth() {
        assertEquals(0, PaneHeader.filled(0, 5, 100));
        assertEquals(60, PaneHeader.filled(3, 5, 100));
        assertEquals(100, PaneHeader.filled(5, 5, 100));
        assertEquals(100, PaneHeader.filled(12, 10, 100), "past full stays at the bar's width");
        assertEquals(0, PaneHeader.filled(-2, 5, 100));
        assertEquals(100, PaneHeader.filled(0, 0, 100));
    }

    @Test
    void aPaneTooNarrowForItsNameAndCountShowsTheNameAndTheBarAlone() {
        // The Matter Extractor's OUTPUT is its grid's width: "OUTPUT" (36 px) and "3/9" (17 px) in 54 px would touch.
        assertEquals(false, PaneHeader.showsCount(36, 17, 54));
        assertEquals(true, PaneHeader.showsCount(36, 17, 57), "with the gap, both fit");
        assertEquals(true, PaneHeader.showsCount(30, 17, 102), "the Replicator's QUEUE has room for its count");
    }

    @Test
    void theHeaderLeavesRoomForItsNameItsBarAndAGap() {
        assertEquals(12, PaneHeader.HEIGHT, "9 px of name, a 1 px gap, a 2 px bar");
    }

    @Test
    void theQueuesLowPowerNameFitsItsHeaderInBothLayoutsAndALongerOneIsCut() {
        String paused = "PAUSED: LOW POWER";
        for (ProductionLayout layout : new ProductionLayout[] {ProductionLayout.twoColumns(), ProductionLayout.threeZones()}) {
            int width = layout.rightWidth() - 8;
            assertEquals(paused, PaneHeader.name(HudShortFormsTest::width, paused, width), "whole in a header " + width + " wide");
        }
        String longer = "PPAUSSEED: LOOW POWWER";
        String cut = PaneHeader.name(HudShortFormsTest::width, longer, 102);
        assertTrue(cut.endsWith("...") && HudShortFormsTest.width(cut) <= 102, cut);
    }
}
