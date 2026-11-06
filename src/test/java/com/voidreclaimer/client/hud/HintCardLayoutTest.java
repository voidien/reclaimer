package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Where the hint card goes and how long it stays (docs/design/ui.md, "Hints"). */
class HintCardLayoutTest {
    /** The action bar's text starts 72 up from the bottom; the falling warning 62; the held item's name 59. */
    private static final int ACTION_BAR_TOP = 72;

    @Test
    void theCardStaysClearOfTheActionBarHowEverTallItGrows() {
        for (int guiHeight : new int[] {240, 270, 360, 540}) {
            for (int lines = 1; lines <= 6; lines++) {
                int height = HintCardLayout.height(1, lines);
                int bottom = HintCardLayout.y(guiHeight, height) + height;
                assertTrue(bottom <= guiHeight - ACTION_BAR_TOP, "at " + guiHeight + " high, " + lines + " lines reach " + bottom);
            }
        }
    }

    @Test
    void theCardFitsTheNarrowestScreenWithAGutter() {
        assertEquals(HintCardLayout.MAX_WIDTH, HintCardLayout.width(960));
        assertTrue(HintCardLayout.width(320) + 2 * HintCardLayout.GUTTER <= 320, "a gutter each side at the smallest GUI, 320 wide");
        assertEquals(200 - 2 * HintCardLayout.GUTTER, HintCardLayout.width(200), "narrower than the widest card, it keeps its gutter");
        assertTrue(HintCardLayout.textWidth(HintCardLayout.width(320)) > 200, "room for the flight hint in four lines");
    }

    @Test
    void aLongerNotificationTimeKeepsTheCardLonger() {
        assertEquals(20_000L, HintCardLayout.lastsMs(20, 1.0));
        assertEquals(50_000L, HintCardLayout.lastsMs(20, 2.5));
        assertEquals(15_000L, HintCardLayout.lastsMs(30, 0.5));
    }
}
