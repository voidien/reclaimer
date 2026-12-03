package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.monolith.MonolithMenu;
import org.junit.jupiter.api.Test;

/**
 * The Data Monolith's screen on the machine standard: the strip under the title, the village's lines, the archive's shard slot and the
 * Shield's row in the middle pane, the tributes in OUTPUT under their header, the inventory under it all, in a 720p window at GUI scale 3.
 * A slot is drawn from one pixel above and left of its place, 18 px square.
 */
class MonolithLayoutTest {
    @Test
    void eachPartStandsInItsPane() {
        assertTrue(MonolithScreen.STRIP_Y + StatusStrip.HEIGHT <= MonolithScreen.PANES_TOP, "the strip runs into the panes");
        assertTrue(MonolithScreen.FIRST_LINE_Y >= MonolithScreen.PANES_TOP + 2, "the first line leaves the middle pane");
        assertTrue(MonolithMenu.ARCHIVE_Y - 1 >= MonolithScreen.PANES_TOP + 2, "the shard slot leaves the middle pane at the top");
        assertTrue(MonolithMenu.ARCHIVE_X + 17 <= MonolithScreen.PANE_RIGHT - 1, "the shard slot leaves the middle pane at the right");
        assertTrue(MonolithScreen.ARCHIVE_Y + 9 <= MonolithMenu.SHIELD_ROW_Y && MonolithMenu.ARCHIVE_Y + 17 + 2 <= MonolithMenu.SHIELD_ROW_Y,
                "the Shield's row runs into the archive line or its slot");
        assertTrue(MonolithMenu.SHIELD_ROW_Y + 16 <= MonolithScreen.PROCESS_BOTTOM - 2, "the Shield's button leaves the middle pane");
        assertTrue(MonolithScreen.PROCESS_BOTTOM < MonolithScreen.OUTPUT_TOP, "the two panes overlap");
        assertTrue(MonolithScreen.OUTPUT_HEADER_Y + PaneHeader.HEIGHT <= MonolithMenu.TRIBUTES_Y - 1, "the tributes run into their header");
        assertTrue(MonolithMenu.TRIBUTES_Y + 17 <= MonolithScreen.OUTPUT_BOTTOM - 1, "the tributes leave OUTPUT");
        assertTrue(MonolithMenu.SLOT_X + 9 * 18 - 1 <= MonolithScreen.PANE_RIGHT - 1, "the ninth tribute leaves OUTPUT at the right");
        assertTrue(MonolithScreen.OUTPUT_BOTTOM < MonolithMenu.INVENTORY_Y - 1, "OUTPUT runs into the inventory");
        assertTrue(MonolithMenu.HOTBAR_Y + 18 <= MonolithScreen.HEIGHT, "the hotbar leaves the panel");
        assertTrue(MonolithScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + MonolithScreen.HEIGHT);
    }
}
