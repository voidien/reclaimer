package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.blackhole.MatterExtractorMenu;
import org.junit.jupiter.api.Test;

/** The Matter Extractor's screen's layout, read from its numbers so it needs no game: its rows of text, its grid and the inventory fit in order. */
class MatterExtractorScreenTest {
    @Test
    void theRowsOfTextEndAboveTheGridAndThePanelFitsAWindowAtGuiScaleThree() {
        assertTrue(MatterExtractorScreen.ROWS >= 5, "room for power, a two-row status and two dusts: " + MatterExtractorScreen.ROWS + " rows");
        assertTrue(MatterExtractorScreen.TEXT_Y + MatterExtractorScreen.ROWS * MatterExtractorScreen.LINE <= MatterExtractorMenu.GRID_Y - 1,
                "the last row of text runs into the grid's top slot outline");
        assertTrue(MatterExtractorMenu.GRID_Y + 3 * 18 <= MatterExtractorMenu.INVENTORY_Y - 1, "the grid runs into the inventory");
        assertTrue(MatterExtractorMenu.INVENTORY_Y + 3 * 18 <= MatterExtractorMenu.HOTBAR_Y - 1, "the inventory runs into the hotbar");
        assertTrue(MatterExtractorMenu.HOTBAR_Y + 18 <= MatterExtractorScreen.HEIGHT, "the hotbar runs off the panel");
        // A 720p window at GUI scale 3 is 240 tall (Kit.margin).
        assertTrue(MatterExtractorScreen.HEIGHT <= 240, "the panel is taller than a 720p window at GUI scale 3");
    }

    @Test
    void theBoxBehindTheTextHoldsTheTitleAndEveryRowAndEndsAboveTheGrid() {
        // The title is drawn at (TEXT_X, 6) and a row of text at TEXT_Y + row * LINE, each 9 tall and at most ROOM wide.
        int font = 9;
        assertTrue(MatterExtractorScreen.BOX_LEFT < MatterExtractorScreen.TEXT_X, "the box's left edge cuts into the text");
        assertTrue(MatterExtractorScreen.BOX_RIGHT > MatterExtractorScreen.TEXT_X + MatterExtractorScreen.ROOM, "the box's right edge cuts into the text");
        assertTrue(MatterExtractorScreen.BOX_TOP < 6, "the box's top edge cuts into the title");
        assertTrue(MatterExtractorScreen.BOX_BOTTOM >= MatterExtractorScreen.TEXT_Y + (MatterExtractorScreen.ROWS - 1) * MatterExtractorScreen.LINE + font,
                "the last row of text hangs below the box");
        assertTrue(MatterExtractorScreen.BOX_BOTTOM < MatterExtractorMenu.GRID_Y - 1, "the box runs into the grid's top slot outline");
    }
}
