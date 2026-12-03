package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationAnchorMenu;
import org.junit.jupiter.api.Test;

/**
 * The Station Anchor on the machine standard (the UI redo, {@code ui-station-anchor}): the strip under the title, the reserve's pane,
 * then the chest's pane round the menu's rows, the body's inventory under it, all inside a panel a 720p window holds at GUI scale 3.
 */
class StationAnchorLayoutTest {
    @Test
    void thePanesStackUnderTheStripWithoutMeeting() {
        assertTrue(StationAnchorScreen.STRIP_Y + StatusStrip.HEIGHT <= StationAnchorScreen.PANES_TOP, "the strip runs into the first pane");
        assertTrue(StationAnchorScreen.UPKEEP_Y + 9 <= StationAnchorScreen.INFO_BOTTOM, "the upkeep line leaves its pane");
        assertTrue(StationAnchorScreen.INFO_BOTTOM < StationAnchorScreen.CHEST_TOP, "the two panes meet");
        assertTrue(StationAnchorScreen.CHEST_BOTTOM < StationAnchorMenu.INVENTORY_Y - 1, "the chest's pane runs into the inventory");
        assertTrue(StationAnchorMenu.HOTBAR_Y + 18 <= StationAnchorScreen.HEIGHT, "the hotbar leaves the panel");
        assertTrue(StationAnchorScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + StationAnchorScreen.HEIGHT);
    }

    @Test
    void theChestsRowsSitUnderItsHeaderInsideItsPane() {
        assertEquals(StationAnchorScreen.CHEST_TOP + ChestPane.FIRST_ROW, StationAnchorMenu.CHEST_Y, "the menu's first row is the pane's");
        int lastRowBottom = StationAnchorMenu.CHEST_Y + (PagedChestMenu.ROWS - 1) * PagedChestMenu.STEP + 17;
        assertTrue(lastRowBottom <= StationAnchorScreen.CHEST_BOTTOM - 2, "the last row's outline leaves the pane");
        assertTrue(StationAnchorScreen.CHEST_TOP + ChestPane.HEADER_Y + PaneHeader.HEIGHT < StationAnchorMenu.CHEST_Y - 1, "the header's bar runs into the first row");
        int lastColumnRight = PagedChestMenu.SLOT_X + (PagedChestMenu.COLUMNS - 1) * PagedChestMenu.STEP + 17;
        assertTrue(PagedChestMenu.SLOT_X - 1 > StationAnchorScreen.PANE_LEFT && lastColumnRight < StationAnchorScreen.PANE_RIGHT, "a column leaves the pane");
    }

    @Test
    void thePageButtonsStandRightOfTheHeaderLevelWithIt() {
        int x1 = StationAnchorScreen.TEXT_RIGHT;
        assertEquals(x1, ChestPane.nextX(x1) + ChestPane.BUTTON, "the next button ends where the text does");
        assertTrue(ChestPane.previousX(x1) + ChestPane.BUTTON < ChestPane.nextX(x1), "the two buttons meet");
        assertTrue(ChestPane.headerRight(x1, true) < ChestPane.previousX(x1), "the header runs under the buttons");
        assertEquals(x1, ChestPane.headerRight(x1, false), "with one page there are no buttons: the header takes the row");
        int top = ChestPane.buttonY(StationAnchorScreen.CHEST_TOP);
        int headerY = StationAnchorScreen.CHEST_TOP + ChestPane.HEADER_Y;
        assertTrue(top > StationAnchorScreen.CHEST_TOP && top + ChestPane.BUTTON <= headerY + PaneHeader.HEIGHT, "the buttons leave the header's row");
        // "CHEST, PAGE 19/19" and a full page's count fit beside each other left of the buttons.
        int name = HudShortFormsTest.width("CHEST, PAGE 19/19");
        int count = HudShortFormsTest.width("27/27");
        assertTrue(PaneHeader.showsCount(name, count, ChestPane.headerRight(x1, true) - StationAnchorScreen.TEXT_X),
                "the header's name and count share the row up to 19 pages: " + (name + PaneHeader.GAP + count));
    }

    @Test
    void theNameKeepsLeftOfTheHoldSwitch() {
        assertTrue(StationAnchorScreen.TEXT_X + StationAnchorScreen.nameRoom() < StationAnchorScreen.SWITCH_X, "the name runs under the switch");
        assertEquals(StationAnchorScreen.WIDTH - 6, StationAnchorScreen.SWITCH_X + StationAnchorScreen.SWITCH_WIDTH, "the switch ends where the strip does");
    }

    @Test
    void theUpkeepLineFitsBesideItsLabelAtTheDefaultUpkeepAndAlonePastIt() {
        int room = StationAnchorScreen.TEXT_RIGHT - StationAnchorScreen.TEXT_X;
        int label = HudShortFormsTest.width("Upkeep");
        // The config's upkeep is 10 FE/t, up to four times that past its size: "40 FE/t, 119 min left".
        assertTrue(PaneHeader.showsCount(label, HudShortFormsTest.width("40 FE/t, 119 min left"), room), "the label and the default upkeep's line share the row");
        assertTrue(PaneHeader.showsCount(label, HudShortFormsTest.width("40 FE/t when holding"), room), "the label and what holding would cost share the row");
        // Holding hard against a pull, the label gives way; the line alone still fits.
        int pulled = HudShortFormsTest.width("1234+5678 FE/t, 119 min left");
        assertTrue(!PaneHeader.showsCount(label, pulled, room) && pulled <= room, "a long use line drops the label and fits alone: " + pulled + " of " + room);
    }
}
