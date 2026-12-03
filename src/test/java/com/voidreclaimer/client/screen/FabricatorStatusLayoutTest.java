package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.fabricator.FabricatorMenu;
import org.junit.jupiter.api.Test;

/**
 * The Fabricator screen on the machine standard (UI redo step 4, `ui-fabricator-strip`): the status strip under the title row says what it
 * is doing, with the front job's progress as its bar; the status lines that wrapped under the queue went into it, and the powered line
 * ("4x faster") stands where they stood.
 */
class FabricatorStatusLayoutTest {
    /** The Output label's top, in the panel: it is drawn 10 px above the inventory's first row (as {@code FabricatorScreen.init} sets it). */
    private static final int OUTPUT_LABEL_Y = FabricatorMenu.INVENTORY_Y - 10;
    /** A line of text, as the font draws it. */
    private static final int LINE = 9;

    @Test
    void theStripSitsBetweenTheTitleRowAndTheListAndQueue() {
        assertTrue(FabricatorScreen.TOP_ROW_Y + FabricatorScreen.TOP_ROW_HEIGHT <= FabricatorScreen.STRIP_Y,
                "the toggle and search box run into the strip");
        assertTrue(FabricatorScreen.TITLE_Y + LINE <= FabricatorScreen.STRIP_Y + 2, "the title runs into the strip");
        int stripBottom = FabricatorScreen.STRIP_Y + StatusStrip.HEIGHT;
        assertTrue(stripBottom < FabricatorScreen.LIST_Y - 1, "the strip runs into the list's inset, which starts at " + (FabricatorScreen.LIST_Y - 1));
        assertTrue(stripBottom < FabricatorScreen.QUEUE_Y - 10, "the strip runs into the Queue label at " + (FabricatorScreen.QUEUE_Y - 10));
    }

    @Test
    void thePoweredLineStandsUnderTheQueueAndAboveTheOutputLabel() {
        int queueBottom = FabricatorScreen.QUEUE_Y + 3 * FabricatorMenu.STEP;
        assertTrue(FabricatorScreen.POWERED_Y >= queueBottom, "the powered line starts at " + FabricatorScreen.POWERED_Y + ", the queue ends at " + queueBottom);
        assertTrue(FabricatorScreen.POWERED_Y + LINE <= OUTPUT_LABEL_Y, "the powered line runs into the Output label");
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
