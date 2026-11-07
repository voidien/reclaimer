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
        assertEquals(HintCardLayout.MAX_WIDTH, HintCardLayout.width(960, 540, 540));
        assertTrue(HintCardLayout.width(320, 240, 240) + 2 * HintCardLayout.GUTTER <= 320, "a gutter each side at the smallest GUI, 320 wide");
        assertEquals(200 - 2 * HintCardLayout.GUTTER, HintCardLayout.width(200, 240, 240), "narrower than the widest card, it keeps its gutter");
        assertTrue(HintCardLayout.textWidth(HintCardLayout.width(320, 240, 240)) > 200, "room for the flight hint in four lines");
    }

    /** At a Helm the stack right of the hotbar and the attitude rows left of it rise past the card's bottom: it keeps between them. */
    @Test
    void theCardKeepsBetweenTheStacksBesideTheHotbar() {
        for (int guiWidth = 320; guiWidth <= 960; guiWidth++) {
            int guiHeight = 240;
            int besideTop = HudSlots.attitudeTop(guiHeight, true);
            int width = HintCardLayout.width(guiWidth, guiHeight, besideTop);
            int left = (guiWidth - width) / 2;
            assertTrue(left + width < HudSlots.rightOfHotbarX(guiWidth), "into the stack right of the hotbar at " + guiWidth + " wide");
            assertTrue(left > HudSlots.attitudeX(guiWidth) + HudSlots.ATTITUDE_HALF + 1, "into the attitude rows at " + guiWidth + " wide");
        }
        assertTrue(HudSlots.attitudeTop(240, true) < 240 - HintCardLayout.ABOVE, "the attitude rows don't reach the card: the loop tests nothing");
        assertEquals(HintCardLayout.MAX_WIDTH, HintCardLayout.width(960, 540, 540 - HintCardLayout.ABOVE), "a stack up to the card's bottom leaves it wide");
    }

    @Test
    void aLongerNotificationTimeKeepsTheCardLonger() {
        assertEquals(20_000L, HintCardLayout.lastsMs(20, 1.0));
        assertEquals(50_000L, HintCardLayout.lastsMs(20, 2.5));
        assertEquals(15_000L, HintCardLayout.lastsMs(30, 0.5));
    }
}
