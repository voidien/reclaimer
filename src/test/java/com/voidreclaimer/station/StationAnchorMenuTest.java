package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StationAnchorMenuTest {
    @Test
    void thereArePagesForEveryOpenSlotAndForWhatAClosedSlotStillHolds() {
        assertEquals(1, StationAnchorMenu.pages(3, 0));
        assertEquals(1, StationAnchorMenu.pages(27, 27));
        assertEquals(2, StationAnchorMenu.pages(28, 0));
        assertEquals(5, StationAnchorMenu.pages(128, 0));
        assertEquals(2, StationAnchorMenu.pages(3, 41), "a shrunken chest still shows what it holds");
        assertEquals(1, StationAnchorMenu.pages(0, 0), "never no page");
    }

    @Test
    void aPageShowsItsOwnSlotsOfTheChest() {
        assertEquals(0, StationAnchorMenu.chestSlot(0, 0));
        assertEquals(26, StationAnchorMenu.chestSlot(0, 26));
        assertEquals(27, StationAnchorMenu.chestSlot(1, 0));
        assertEquals(40, StationAnchorMenu.chestSlot(1, 13));
    }

    @Test
    void thePageButtonsStopAtTheEnds() {
        assertEquals(1, StationAnchorMenu.pageAfter(0, 3, StationAnchorMenu.NEXT));
        assertEquals(2, StationAnchorMenu.pageAfter(2, 3, StationAnchorMenu.NEXT));
        assertEquals(0, StationAnchorMenu.pageAfter(0, 3, StationAnchorMenu.PREVIOUS));
        assertEquals(1, StationAnchorMenu.pageAfter(2, 3, StationAnchorMenu.PREVIOUS));
        assertEquals(1, StationAnchorMenu.pageAfter(4, 2, 7), "a page past the end comes back, whatever the button");
        assertEquals(0, StationAnchorMenu.pageAfter(0, 0, StationAnchorMenu.NEXT));
    }
}
