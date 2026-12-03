package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.fabricator.FabricatorMenu;
import org.junit.jupiter.api.Test;

/**
 * The Fabricator screen on the machine standard (UI redo step 4, `ui-fabricator-strip`): the status strip under the title row says what it
 * is doing, with the front job's progress as its bar; the status lines that wrapped under the queue went into it, and the powered line
 * ("4x faster") stands where they stood.
 */
class FabricatorStatusLayoutTest {
    /** A line of text, as the font draws it. */
    private static final int LINE = 9;

    @Test
    void theStripSitsBetweenTheTitleRowAndTheListAndQueue() {
        assertTrue(FabricatorScreen.TOP_ROW_Y + FabricatorScreen.TOP_ROW_HEIGHT <= FabricatorScreen.STRIP_Y,
                "the toggle and search box run into the strip");
        assertTrue(FabricatorScreen.TITLE_Y + LINE <= FabricatorScreen.STRIP_Y + 2, "the title runs into the strip");
        int stripBottom = FabricatorScreen.STRIP_Y + StatusStrip.HEIGHT;
        assertTrue(stripBottom < FabricatorScreen.LIST_Y - 1, "the strip runs into the list's inset, which starts at " + (FabricatorScreen.LIST_Y - 1));
        assertTrue(stripBottom < FabricatorScreen.PANES_TOP, "the strip runs into the panes at " + FabricatorScreen.PANES_TOP);
    }

    /** The view's pane on the left holds the list's inset and the switches under it, and stops short of the inventory and the right column. */
    @Test
    void theViewsPaneHoldsTheListAndStopsAboveTheInventory() {
        assertTrue(FabricatorScreen.PANES_TOP < FabricatorScreen.LIST_Y - 1, "the list's inset runs into the pane's top");
        assertTrue(FabricatorScreen.VIEW_RIGHT < FabricatorScreen.RIGHT_LEFT, "the view's pane meets the queue's and the output's");
        assertTrue(FabricatorScreen.VIEW_BOTTOM < FabricatorMenu.INVENTORY_Y - 1, "the view's pane runs into the inventory");
    }

    /** The right column: the queue's pane (its header, the cells, the powered line), then OUTPUT round the nine output slots. */
    @Test
    void theQueueAndOutputPanesHoldTheirHeadersAndSlots() {
        assertTrue(FabricatorScreen.QUEUE_HEADER_Y > FabricatorScreen.PANES_TOP, "the queue's header on the pane's edge");
        assertTrue(FabricatorScreen.QUEUE_HEADER_Y + PaneHeader.HEIGHT <= FabricatorScreen.QUEUE_Y - 1, "the queue's cells run into its header");
        int queueBottom = FabricatorScreen.QUEUE_Y + 3 * FabricatorMenu.STEP;
        assertTrue(FabricatorScreen.POWERED_Y >= queueBottom, "the powered line starts at " + FabricatorScreen.POWERED_Y + ", the queue ends at " + queueBottom);
        assertTrue(FabricatorScreen.POWERED_Y + LINE < FabricatorScreen.QUEUE_BOTTOM, "the powered line leaves the queue's pane");
        assertTrue(FabricatorScreen.QUEUE_BOTTOM < FabricatorScreen.OUTPUT_TOP, "the queue's and the output's panes meet");
        assertTrue(FabricatorScreen.OUTPUT_HEADER_Y + PaneHeader.HEIGHT <= FabricatorMenu.INVENTORY_Y - 1, "the output's slots run into its header");
        assertTrue(FabricatorScreen.OUTPUT_BOTTOM >= FabricatorMenu.INVENTORY_Y + 3 * FabricatorMenu.STEP - 1, "the output's last row leaves its pane");
        assertTrue(FabricatorScreen.OUTPUT_BOTTOM < FabricatorMenu.HOTBAR_Y - 1, "the output's pane runs into the hotbar's row");
        assertTrue(FabricatorMenu.OUTPUT_X + 3 * FabricatorMenu.STEP < FabricatorScreen.RIGHT_RIGHT, "the output's slots leave the pane at its right");
    }

    @Test
    void bothHeadersHaveRoomForTheirCounts() {
        int room = FabricatorScreen.HEADER_RIGHT - FabricatorScreen.HEADER_LEFT;
        // The queue holds at most nine jobs (its config's ceiling) and the output nine slots, so "9/9" is the widest count.
        assertTrue(PaneHeader.showsCount(HudShortFormsTest.width("OUTPUT"), HudShortFormsTest.width("9/9"), room), "OUTPUT's count in " + room + " px");
        assertTrue(PaneHeader.showsCount(HudShortFormsTest.width("QUEUE"), HudShortFormsTest.width("9/9"), room), "QUEUE's count in " + room + " px");
        assertTrue(FabricatorScreen.HEADER_LEFT > FabricatorScreen.RIGHT_LEFT && FabricatorScreen.HEADER_RIGHT < FabricatorScreen.RIGHT_RIGHT,
                "the headers stay inside the pane's edges");
    }

    @Test
    void thePanelFitsA720pWindowAtGuiScale3AndHoldsTheHotbar() {
        assertTrue(FabricatorScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + FabricatorScreen.HEIGHT);
        assertTrue(FabricatorMenu.HOTBAR_Y + 17 < FabricatorScreen.HEIGHT, "the hotbar's slots leave the panel");
        assertTrue(FabricatorMenu.INVENTORY_Y + 3 * FabricatorMenu.STEP <= FabricatorMenu.HOTBAR_Y, "the inventory runs into the hotbar");
    }

    /** The strip's mark and word, in the order the old status line read them: finished work kept out first, then idle, the output full, working. */
    @Test
    void theStripSaysWhatTheFabricatorIsDoing() {
        assertEquals(StatusStrip.WARNING, FabricatorScreen.stripState(true, true, false), "the pack has no room for what it made");
        assertEquals("screen.void_reclaimer.fabricator.pack_full", FabricatorScreen.stripKey(true, true, false));
        assertEquals(StatusStrip.OFF, FabricatorScreen.stripState(false, true, false), "nothing queued: idle, nothing wrong");
        assertEquals("goggles.void_reclaimer.fabricator.idle", FabricatorScreen.stripKey(false, true, false));
        assertEquals(StatusStrip.WARNING, FabricatorScreen.stripState(false, false, true), "done, but the output is full");
        assertEquals("screen.void_reclaimer.fabricator.full", FabricatorScreen.stripKey(false, false, true));
        assertEquals(StatusStrip.RUNNING, FabricatorScreen.stripState(false, false, false), "working");
        assertEquals("screen.void_reclaimer.fabricator.strip.working", FabricatorScreen.stripKey(false, false, false));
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
