package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationCoreMenu;
import org.junit.jupiter.api.Test;

/**
 * The Station Core on the machine standard (the UI redo, {@code ui-station-core}): the chest's pane under the title row round the
 * menu's rows, the body's inventory under it, all inside a panel a 720p window holds at GUI scale 3.
 */
class StationCoreLayoutTest {
    @Test
    void theChestsPaneSitsUnderTheTitleRoundTheMenusRows() {
        assertTrue(StationCoreScreen.TITLE_Y + 9 < StationCoreScreen.CHEST_TOP, "the title runs into the chest's pane");
        assertEquals(StationCoreScreen.CHEST_TOP + ChestPane.FIRST_ROW, StationCoreMenu.CHEST_Y, "the menu's first row is the pane's");
        int lastRowBottom = StationCoreMenu.CHEST_Y + (PagedChestMenu.ROWS - 1) * PagedChestMenu.STEP + 17;
        assertTrue(lastRowBottom <= StationCoreScreen.CHEST_BOTTOM - 2, "the last row's outline leaves the pane");
        int lastColumnRight = PagedChestMenu.SLOT_X + (PagedChestMenu.COLUMNS - 1) * PagedChestMenu.STEP + 17;
        assertTrue(PagedChestMenu.SLOT_X - 1 > StationCoreScreen.PANE_LEFT && lastColumnRight < StationCoreScreen.PANE_RIGHT, "a column leaves the pane");
    }

    @Test
    void theInventoryKeepsUnderThePaneAndInsideThePanel() {
        assertTrue(StationCoreScreen.CHEST_BOTTOM < StationCoreMenu.INVENTORY_Y - 1, "the chest's pane runs into the inventory");
        assertEquals(StationCoreMenu.INVENTORY_Y + 2 * PagedChestMenu.STEP + 22, StationCoreMenu.HOTBAR_Y, "the hotbar 4 px under the inventory's last row");
        assertTrue(StationCoreMenu.HOTBAR_Y + 18 <= StationCoreScreen.HEIGHT, "the hotbar leaves the panel");
        assertTrue(StationCoreScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + StationCoreScreen.HEIGHT);
    }

    @Test
    void theNameHasTheWholeTitleRow() {
        assertEquals(StationCoreScreen.TEXT_RIGHT, StationCoreScreen.TEXT_X + StationCoreScreen.nameRoom(), "the page buttons left the title row for the chest's header");
        assertTrue(ChestPane.buttonY(StationCoreScreen.CHEST_TOP) > StationCoreScreen.TITLE_Y + 9, "the page buttons stand in the title row");
    }
}
