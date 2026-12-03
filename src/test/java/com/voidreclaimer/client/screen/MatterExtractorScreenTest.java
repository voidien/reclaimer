package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.blackhole.MatterExtractorMenu;
import org.junit.jupiter.api.Test;

/** The Matter Extractor's screen on the UI redo's machine standard: status on top, PROCESS left, OUTPUT right, the inventory below. */
class MatterExtractorScreenTest {
    @Test
    void theStripThePanesAndTheInventoryStackInOrderAndFitAWindowAtGuiScaleThree() {
        assertTrue(MatterExtractorScreen.TITLE_Y + 9 <= MatterExtractorScreen.STRIP_Y, "the title runs into the status strip");
        assertTrue(MatterExtractorScreen.STRIP_Y + StatusStrip.HEIGHT <= MatterExtractorScreen.PANES_TOP, "the strip runs into the panes");
        assertTrue(MatterExtractorScreen.PANES_BOTTOM < MatterExtractorMenu.INVENTORY_Y - 1, "the panes run into the inventory");
        assertTrue(MatterExtractorMenu.INVENTORY_Y + 3 * 18 <= MatterExtractorMenu.HOTBAR_Y - 1, "the inventory runs into the hotbar");
        assertTrue(MatterExtractorMenu.HOTBAR_Y + 18 <= MatterExtractorScreen.HEIGHT, "the hotbar runs off the panel");
        assertTrue(MatterExtractorScreen.HEIGHT <= 240, "the panel is taller than a 720p window at GUI scale 3");
    }

    @Test
    void processIsLeftOfOutputAndTheGridSitsInsideOutputUnderItsHeader() {
        assertTrue(MatterExtractorScreen.PROCESS_RIGHT < MatterExtractorScreen.OUTPUT_LEFT, "PROCESS and OUTPUT overlap");
        assertTrue(MatterExtractorScreen.OUTPUT_LEFT < MatterExtractorMenu.GRID_X - 1, "the grid's slots stick out of OUTPUT on the left");
        assertTrue(MatterExtractorMenu.GRID_X + 3 * 18 - 1 <= MatterExtractorScreen.OUTPUT_RIGHT, "the grid's slots stick out of OUTPUT on the right");
        assertTrue(MatterExtractorScreen.PANES_TOP + 3 + PaneHeader.HEIGHT <= MatterExtractorMenu.GRID_Y - 1, "the grid runs into OUTPUT's header");
        assertTrue(MatterExtractorMenu.GRID_Y + 3 * 18 <= MatterExtractorScreen.PANES_BOTTOM, "the grid runs out of OUTPUT's bottom");
        // OUTPUT is just wide enough for its grid, at the panel's right edge: PROCESS keeps the rest for its text.
        assertTrue(MatterExtractorScreen.OUTPUT_RIGHT - (MatterExtractorMenu.GRID_X + 3 * 18) <= 4, "OUTPUT is wider than its grid on the right");
        assertTrue(MatterExtractorMenu.GRID_X - MatterExtractorScreen.OUTPUT_LEFT <= 4, "OUTPUT is wider than its grid on the left");
    }

    @Test
    void theRowsOfTextFitInsideProcess() {
        assertTrue(MatterExtractorScreen.ROWS >= 5, "room for power, a two-row status and two dusts: " + MatterExtractorScreen.ROWS + " rows");
        assertTrue(MatterExtractorScreen.TEXT_Y + MatterExtractorScreen.ROWS * MatterExtractorScreen.LINE <= MatterExtractorScreen.PANES_BOTTOM,
                "the rows run out of PROCESS");
        assertTrue(MatterExtractorScreen.TEXT_X + MatterExtractorScreen.ROOM <= MatterExtractorScreen.PROCESS_RIGHT, "the text runs out of PROCESS");
    }

    @Test
    void theStripSaysStoppedRunningOrOutputFull() {
        assertEquals(StatusStrip.STOPPED, MatterExtractorScreen.state(false, true, 0), "not formed is stopped");
        assertEquals(StatusStrip.STOPPED, MatterExtractorScreen.state(true, false, 3), "not working is stopped, waiting or not");
        assertEquals(StatusStrip.WARNING, MatterExtractorScreen.state(true, true, 2), "working with stacks waiting for room: output full");
        assertEquals(StatusStrip.RUNNING, MatterExtractorScreen.state(true, true, 0));
    }

    @Test
    void thePowerBarFillsByShareAndWarnsUnderAFifth() {
        assertEquals(0.5, StatusStrip.powerShare(500, 1000));
        assertEquals(1.0, StatusStrip.powerShare(1500, 1000), "past full stays full");
        assertEquals(0.0, StatusStrip.powerShare(10, 0), "a machine that holds no power shows none");
        assertEquals(Kit.CAUTION, StatusStrip.powerColour(0.1));
        assertEquals(Kit.CYAN, StatusStrip.powerColour(0.5));
        assertTrue(!StatusStrip.RUNNING.mark().equals(StatusStrip.WARNING.mark()) && !StatusStrip.WARNING.mark().equals(StatusStrip.STOPPED.mark()),
                "each state has a shape of its own, not only a colour");
    }
}
