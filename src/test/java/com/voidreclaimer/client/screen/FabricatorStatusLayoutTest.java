package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.fabricator.FabricatorMenu;
import org.junit.jupiter.api.Test;

/**
 * Where the Fabricator screen's powered line ("4x faster") goes under its status text. It stood two lines below the status's top whatever the
 * status said, so "Done, but the output is full", which wraps to three lines in the queue's column, was drawn over it (the first look at that
 * state, {@code /vrphoto screen fabricator full}, 2026-11-20).
 */
class FabricatorStatusLayoutTest {
    /** The old fixed place: two lines of the status's room and a 4 px gap, below the status's top. */
    private static final int OLD_OFFSET = 22;

    /** The Output label's top, in the panel: it is drawn 10 px above the inventory's first row (as {@code FabricatorScreen.init} sets it). */
    private static final int OUTPUT_LABEL_Y = FabricatorMenu.INVENTORY_Y - 10;

    @Test
    void aStatusOfOneOrTwoLinesLeavesThePoweredLineWhereItAlwaysStood() {
        assertEquals(FabricatorScreen.STATUS_Y + OLD_OFFSET, FabricatorScreen.poweredY(0), "no status line");
        assertEquals(FabricatorScreen.STATUS_Y + OLD_OFFSET, FabricatorScreen.poweredY(1), "one line");
        assertEquals(FabricatorScreen.STATUS_Y + OLD_OFFSET, FabricatorScreen.poweredY(2), "two lines");
    }

    @Test
    void aThirdStatusLinePushesThePoweredLineUnderIt() {
        int thirdLineBottom = FabricatorScreen.STATUS_Y + 3 * FabricatorScreen.STATUS_LINE;
        assertTrue(FabricatorScreen.poweredY(3) >= thirdLineBottom, "the powered line starts at " + FabricatorScreen.poweredY(3) + ", the third status line ends at " + thirdLineBottom);
    }

    @Test
    void thePoweredLineNeverReachesTheOutputLabelWhateverTheStatusWraps() {
        for (int lines = 0; lines <= 12; lines++) {
            int bottom = FabricatorScreen.poweredY(lines) + FabricatorScreen.STATUS_LINE;
            assertTrue(bottom <= OUTPUT_LABEL_Y, lines + " status lines: the powered line ends at " + bottom + ", the Output label starts at " + OUTPUT_LABEL_Y);
        }
    }

    @Test
    void theMostStatusLinesDrawnStillLeaveThePoweredLineClearOfThem() {
        for (int lines = 1; lines <= FabricatorScreen.STATUS_MOST_LINES; lines++) {
            int statusBottom = FabricatorScreen.STATUS_Y + lines * FabricatorScreen.STATUS_LINE;
            assertTrue(FabricatorScreen.poweredY(lines) >= statusBottom, lines + " status lines end at " + statusBottom + ", the powered line starts at " + FabricatorScreen.poweredY(lines));
        }
    }

    /** Row n1126b-fabricator-pack-full-word: the status names the first finished stack the pack has no room for, and none when all fit. */
    @Test
    void theStatusNamesTheFirstOutputThePackHasNoRoomFor() {
        boolean[] holds = {false, true, true, true};
        boolean[] fits = {false, true, false, false};
        assertEquals(2, FabricatorScreen.firstKeptOut(4, slot -> holds[slot], slot -> fits[slot]), "slot 0 is empty, slot 1 fits, slot 2 is the first kept out");
        assertEquals(-1, FabricatorScreen.firstKeptOut(4, slot -> holds[slot], slot -> true), "everything fits: no word");
        assertEquals(-1, FabricatorScreen.firstKeptOut(4, slot -> false, slot -> false), "an empty output: no word, however full the pack");
        assertEquals(-1, FabricatorScreen.firstKeptOut(2, slot -> holds[slot], slot -> fits[slot]), "only the slots asked for are looked at");
    }
}
