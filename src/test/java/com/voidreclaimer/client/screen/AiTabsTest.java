package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AiTabsTest {
    /** Both AI screens are 320 wide, with 6 px inside the frame on each side. */
    private static final int PANEL = 320;

    @Test
    void theBarFitsBesideTheLowPowerWarning() {
        // The warning ("PAUSED: low power", about 90 px) sits right of the bar in the same row.
        assertTrue(AiTabs.end() + 4 + 90 <= PANEL - 8, "bar ends at " + AiTabs.end());
    }

    @Test
    void theTabsSitInOrderWithoutTouching() {
        for (int i = 1; i < AiTabs.WIDTHS.length; i++) {
            assertEquals(AiTabs.x(i - 1) + AiTabs.WIDTHS[i - 1] + AiTabs.GAP, AiTabs.x(i));
        }
        assertEquals(6, AiTabs.x(AiTabs.INVENTORY), "the bar starts where the panel's content does");
    }

    @Test
    void chipsShareTheRowWhenADatapackAddsMany() {
        int room = PANEL - 12;
        assertEquals(AiTabs.CHIP_MOST, AiTabs.chipWidth(5, room), "the five built-in categories at their widest");
        for (int count = 1; count <= 20; count++) {
            int width = AiTabs.chipWidth(count, room);
            assertTrue(count * width + (count - 1) * AiTabs.GAP <= room, count + " chips of " + width + " overflow");
        }
    }
}
