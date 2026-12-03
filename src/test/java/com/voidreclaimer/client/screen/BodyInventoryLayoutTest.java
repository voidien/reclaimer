package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyInventoryMenu;
import com.voidreclaimer.client.hud.DustMeterLayer;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The body's inventory on the machine standard (the UI redo): the PACK pane and its header, the reserves' pane, and the header's count. */
class BodyInventoryLayoutTest {
    /** The menu's slots: the 27 main ones and the hotbar. */
    private static final int SLOTS = BodyInventoryMenu.MAIN_SLOTS + BodyInventoryMenu.HOTBAR_SLOTS;
    /** Break down's top: 16 tall, 8 px over the panel's foot (BodyInventoryScreen.init). */
    private static final int BREAK_DOWN_Y = BodyInventoryScreen.HEIGHT - 8 - 16;

    @Test
    void theSlotsStandUnderThePackHeaderAndAboveBreakDown() {
        assertTrue(BodyInventoryScreen.PACK_HEADER_Y > BodyInventoryScreen.CONTENT_TOP, "the header on the pane's edge");
        assertTrue(BodyInventoryScreen.PACK_HEADER_Y + PaneHeader.HEIGHT <= BodyInventoryMenu.GRID_Y - 1,
                "the slots' frames run into the PACK header: header ends at " + (BodyInventoryScreen.PACK_HEADER_Y + PaneHeader.HEIGHT)
                        + ", the first frame starts at " + (BodyInventoryMenu.GRID_Y - 1));
        int hotbarBottom = BodyInventoryMenu.GRID_Y + 3 * 18 + BodyInventoryMenu.HOTBAR_GAP + 18;
        assertTrue(hotbarBottom < BREAK_DOWN_Y, "the hotbar runs into Break down");
        assertTrue(BodyInventoryMenu.GRID_X - 1 > BodyInventoryScreen.PACK_LEFT, "the first column's frames leave the pane at its left");
        assertTrue(BodyInventoryMenu.GRID_X + 9 * 18 - 1 < BodyInventoryScreen.PACK_RIGHT, "the last column's frames leave the pane at its right");
    }

    @Test
    void thePackHeaderHasRoomForTheWholeCount() {
        // The widest count: every slot open and full, two digits each side.
        int room = BodyInventoryScreen.PACK_RIGHT - 3 - (BodyInventoryScreen.PACK_LEFT + 3);
        assertTrue(PaneHeader.showsCount(HudShortFormsTest.width("PACK"), HudShortFormsTest.width(SLOTS + "/" + SLOTS), room),
                "PACK's count in " + room + " px");
    }

    @Test
    void theReservesRowsStandUnderTheirHeaderInsideTheirPane() {
        assertTrue(BodyInventoryScreen.RESERVES_TOP > BodyInventoryScreen.PREVIEW_BOTTOM, "the reserves' pane runs into the body's");
        assertTrue(BodyInventoryScreen.RESERVES_HEADER_Y > BodyInventoryScreen.RESERVES_TOP, "the header on the pane's edge");
        assertTrue(BodyInventoryScreen.RESERVES_HEADER_Y + PaneHeader.HEIGHT <= BodyInventoryScreen.RESERVES_ROWS_Y - 1,
                "the first row runs into the DUST RESERVES header");
        // Five kinds of dust: the four built in and one a datapack adds.
        int foot = BodyInventoryScreen.HEIGHT - 6;
        assertTrue(BodyInventoryScreen.RESERVES_ROWS_Y + 5 * DustMeterLayer.ROW <= foot,
                "five rows end at " + (BodyInventoryScreen.RESERVES_ROWS_Y + 5 * DustMeterLayer.ROW) + ", the pane at " + foot);
        assertTrue(PaneHeader.showsCount(HudShortFormsTest.width("DUST RESERVES"), 0,
                BodyInventoryScreen.SIDE_RIGHT - 3 - (BodyInventoryScreen.SIDE_LEFT + 3)), "the header's name fits its pane");
    }

    @Test
    void thePackCountsOpenSlotsAndTheOnesThatHoldSomething() {
        assertArrayEquals(new int[] {0, SLOTS}, BodyInventoryScreen.pack(SLOTS, slot -> false, slot -> false), "an empty open pack");
        assertArrayEquals(new int[] {3, SLOTS}, BodyInventoryScreen.pack(SLOTS, slot -> false, Set.of(0, 9, 35)::contains));
        // A small body: the last two rows of the main grid locked, one of them still holding items (give-only).
        Set<Integer> locked = Set.of(18, 19, 20, 21, 22, 23, 24, 25, 26);
        assertArrayEquals(new int[] {1, SLOTS - 9}, BodyInventoryScreen.pack(SLOTS, locked::contains, Set.of(4, 20)::contains),
                "a locked slot's items are not room in the pack, and a locked slot is not an open one");
    }

    @Test
    void anEmptyLockedSlotHasNoWellAndAGiveOnlyOneKeepsIt() {
        // Open slots always show their well; a locked one only while it still holds something (give-only), so an empty locked slot
        // reads as bare panel, not as room, under kit 3's dark rimless well.
        assertTrue(BodyInventoryScreen.wellShown(false, false));
        assertTrue(BodyInventoryScreen.wellShown(false, true));
        assertFalse(BodyInventoryScreen.wellShown(true, false));
        assertTrue(BodyInventoryScreen.wellShown(true, true));
    }
}
