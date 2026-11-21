package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    /**
     * The docking readout under the crosshair ends 62 px under the middle; on a short screen the card would cover it (the T14 saw the
     * "Helm linked" hint over it at GUI 640 x 360), so the card waits. On a tall screen they never meet and nothing changes.
     */
    @Test
    void theCardWaitsWhereItWouldCoverTheDockingReadout() {
        assertEquals(DockingLayer.top(360) + DockingLayer.ROWS * HudPiece.ROW, DockingLayer.bottom(360));
        assertTrue(HintCardLayout.reaches(360, HintCardLayout.height(1, 3), DockingLayer.bottom(360)), "the case the T14 saw, 640 x 360");
        assertTrue(HintCardLayout.reaches(240, HintCardLayout.height(1, 1), DockingLayer.bottom(240)), "the smallest GUI, a one-line hint");
        for (int lines = 1; lines <= 6; lines++) {
            int height = HintCardLayout.height(1, lines);
            assertFalse(HintCardLayout.reaches(540, height, DockingLayer.bottom(540)), lines + " lines at 540 high");
            assertFalse(HintCardLayout.reaches(480, height, DockingLayer.bottom(480)), lines + " lines at 480 high");
        }
        int height = HintCardLayout.height(1, 2);
        int edge = HintCardLayout.y(400, height);
        assertFalse(HintCardLayout.reaches(400, height, edge), "a card just touching the block's bottom edge is clear of it");
        assertTrue(HintCardLayout.reaches(400, height, edge + 1));
    }

    @Test
    void onAShortScreenTheCardGoesRightOfTheCrosshair() {
        // GUI 427 x 240: the default window, and 1280 x 720 at scale 3. A card three lines of text tall laid centred reached the crosshair.
        int tall = HintCardLayout.height(1, 3);
        assertTrue(HintCardLayout.coversCrosshair(240, tall), "the case seen: centred, it lay across the crosshair");
        HintCardLayout.Place place = HintCardLayout.place(427, 240, 240, w -> w >= 200 ? tall : HintCardLayout.height(1, 4));
        int crosshairRight = 427 / 2 + HintCardLayout.CROSSHAIR_HALF;
        assertTrue(place.x() > crosshairRight, "right of the crosshair: " + place);
        assertTrue(place.x() + place.width() <= 427 - HintCardLayout.GUTTER, "inside the gutter: " + place);
        assertTrue(HintCardLayout.textWidth(place.width()) > 150, "still room for a line of words: " + place);
        // The smallest GUI too.
        HintCardLayout.Place small = HintCardLayout.place(320, 240, 240, w -> HintCardLayout.height(1, 5));
        assertTrue(small.x() > 320 / 2 + HintCardLayout.CROSSHAIR_HALF && small.x() + small.width() <= 320 - HintCardLayout.GUTTER, "at 320: " + small);
    }

    @Test
    void whereThereIsRoomUnderTheCrosshairTheCardStaysCentred() {
        // GUI 640 x 360, 1920 x 1080 at scale 3 or 1280 x 720 at scale 2: three lines of text fit well under the crosshair.
        int tall = HintCardLayout.height(1, 3);
        assertFalse(HintCardLayout.coversCrosshair(360, tall));
        HintCardLayout.Place place = HintCardLayout.place(640, 360, 360, w -> tall);
        assertEquals(new HintCardLayout.Place((640 - HintCardLayout.MAX_WIDTH) / 2, HintCardLayout.MAX_WIDTH), place);
        // At 480 x 270 (1920 x 1080 at scale 4) the same card's top would touch the crosshair's bottom, so it moves aside there.
        assertTrue(HintCardLayout.coversCrosshair(270, tall));
    }

    @Test
    void atAHelmTheCardStaysCentredBetweenTheStacks() {
        int besideTop = 240 - HintCardLayout.ABOVE - 10;
        HintCardLayout.Place place = HintCardLayout.place(427, 240, besideTop, w -> HintCardLayout.height(1, 4));
        assertEquals(HintCardLayout.BESIDE_WIDTH, place.width());
        assertEquals((427 - HintCardLayout.BESIDE_WIDTH) / 2, place.x());
    }
}
