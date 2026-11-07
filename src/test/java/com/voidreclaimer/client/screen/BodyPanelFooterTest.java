package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.hud.HudShortFormsTest;
import org.junit.jupiter.api.Test;

/** The socket tree's footer: its page counter never runs into the summary line beside it. */
class BodyPanelFooterTest {
    @Test
    void theCounterGoesUnderASummaryTooWideToShareTheLine() {
        // The Body tab's tree, 150 wide: "All sections installed" and "1-10/16" ran together with one space between them.
        assertTrue(BodyPanel.counterBelow(HudShortFormsTest.width("All sections installed"), HudShortFormsTest.width("1-10/16"),
                BodyPanel.TREE_WIDTH));
    }

    @Test
    void aSpaceIsNotEnoughRoomBetweenThem() {
        int counter = HudShortFormsTest.width("1-10/16");
        int space = HudShortFormsTest.width(" ");
        // A summary that leaves only one space before the counter, inside the tree's 2-pixel margins, reads as one line.
        assertTrue(BodyPanel.counterBelow(BodyPanel.TREE_WIDTH - 4 - counter - space, counter, BodyPanel.TREE_WIDTH));
        assertFalse(BodyPanel.counterBelow(BodyPanel.TREE_WIDTH - 4 - counter - 3 * space, counter, BodyPanel.TREE_WIDTH));
    }

    @Test
    void aShortSummaryKeepsTheCounterBesideIt() {
        assertFalse(BodyPanel.counterBelow(HudShortFormsTest.width("2 sections missing"), HudShortFormsTest.width("1-10/16"),
                BodyPanel.TREE_WIDTH));
        assertTrue(BodyPanel.counterBelow(HudShortFormsTest.width("2 sections missing") * 14 / 10, HudShortFormsTest.width("1-10/16"),
                BodyPanel.TREE_WIDTH), "40% longer, as a translation may be, it moves under");
    }
}
