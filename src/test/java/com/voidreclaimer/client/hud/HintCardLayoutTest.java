package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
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
     * sat-card-fold (2026-12-20): a card is up for its seconds times the Notification Time of the time it could show, and the time it
     * waited behind the docking readout does not count. "What one satellite needs", 20 s, goes at 20 s, or 30 s after a 10 s wait.
     */
    @Test
    void aCardIsUpForItsTimeLessTheTimeItWaited() {
        assertTrue(HintCardLayout.up(19_999L, 0L, 20, 1.0));
        assertFalse(HintCardLayout.up(20_000L, 0L, 20, 1.0), "a card stood past its time");
        assertTrue(HintCardLayout.up(29_999L, 10_000L, 20, 1.0), "the time it waited counted");
        assertFalse(HintCardLayout.up(30_000L, 10_000L, 20, 1.0));
        assertTrue(HintCardLayout.up(39_999L, 0L, 20, 2.0), "the Notification Time was left out");
        assertFalse(HintCardLayout.up(10_000L, 0L, 20, 0.5));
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
        assertEquals(new HintCardLayout.Place((640 - HintCardLayout.MAX_WIDTH) / 2, HintCardLayout.MAX_WIDTH, 360 - HintCardLayout.ABOVE), place);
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

    /**
     * The case the T14 saw (2026-12-03): GUI 427 x 240, the tool hint right of the crosshair and the portal's refusal, red, wrapped onto
     * three rows between the body's cluster and the stack right of the hotbar. The card covered the right of rows 1 and 2; it now stands
     * over the line, still right of the crosshair.
     */
    @Test
    void theCardStandsOverAWrappedActionBarLine() {
        int width = 427;
        int height = 240;
        int lastY = HudSlots.actionBarCentreY(height, HudSlots.OVER_HOTBAR, HudSlots.OVER_HOTBAR) - HudSlots.ACTION_BAR_TEXT_UP;
        HintCardLayout.Line line = ActionBarClearance.rows(width / 2, lastY, 176, 170, 120);
        java.util.function.IntUnaryOperator heightFor = w -> HintCardLayout.height(1, 2);
        HintCardLayout.Place alone = HintCardLayout.place(width, height, height, heightFor);
        int cardHeight = HintCardLayout.height(1, 2);
        assertTrue(line.meets(alone.x(), alone.bottom() - cardHeight, alone.width(), alone.bottom()), "the case seen: they met " + alone + " " + line);
        HintCardLayout.Place place = HintCardLayout.place(width, height, height, line, heightFor);
        assertEquals(line.top() - HintCardLayout.LINE_GAP, place.bottom(), "a gap over the line's top row: " + place + " " + line);
        assertEquals(alone.x(), place.x(), "still right of the crosshair");
        // A line on one row in vanilla's place never reaches the card: nothing moves.
        HintCardLayout.Line one = ActionBarClearance.rows(width / 2, lastY, 400);
        assertEquals(alone, HintCardLayout.place(width, height, height, one, heightFor));
    }

    /** The line's box meets a card only where the two overlap, edges exclusive, from below, from above or across. */
    @Test
    void theLineMeetsOnlyACardItOverlaps() {
        HintCardLayout.Line line = new HintCardLayout.Line(100, 50, 200, 80);
        assertTrue(line.meets(150, 40, 100, 60), "rising into the card's bottom");
        assertTrue(line.meets(150, 70, 100, 120), "reaching down into the card's top");
        assertTrue(line.meets(120, 20, 40, 200), "a card taller than the line, across it");
        assertFalse(line.meets(150, 10, 100, 50), "a card ending at the line's top");
        assertFalse(line.meets(150, 80, 100, 120), "a card starting at the line's bottom");
        assertFalse(line.meets(200, 40, 50, 120), "a card starting at the line's right edge");
        assertFalse(line.meets(50, 40, 50, 120), "a card ending at the line's left edge");
    }

    /** The GUI sizes the layout tests cover, the T14's 427 x 240 and the largest a 1280 x 720 window gives. */
    private static final int[][] SCREENS = {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1280, 720}};

    /**
     * Seeded: an action bar line of any length, in vanilla's place over stacks of any height or over the crosshair while docking, wrapped
     * as {@link ActionBarClearance} wraps it into the room between what stands beside it, and a hint card of any length, flying or at a
     * Helm: the card never meets the line's rows, never lies across the crosshair unless it is kept between the stacks at a Helm, never runs
     * past the screen's top (it waits instead), and with no line it stands where it always did.
     */
    @Test
    void aHintCardNeverMeetsTheActionBarLine() {
        long seed = 1203L;
        Random random = new Random(seed);
        int checked = 0;
        int moved = 0;
        int waited = 0;
        for (int i = 0; i < 20_000; i++) {
            int[] screen = i < 12_000 ? SCREENS[i % SCREENS.length] : new int[] {320 + random.nextInt(1_600), 240 + random.nextInt(840)};
            int width = screen[0];
            int height = screen[1];
            int centre = width / 2;
            int stack = HudSlots.OVER_HOTBAR + 10 * random.nextInt(6);
            boolean helm = random.nextInt(4) == 0;
            boolean docking = random.nextInt(4) == 0;
            int besideTop = helm ? HudSlots.attitudeTop(height, random.nextBoolean()) : height;
            int clearLeft = random.nextBoolean() ? centre - HudSlots.HOTBAR_HALF - random.nextInt(60) : Integer.MIN_VALUE / 2;
            int clearRight = random.nextBoolean() ? HudSlots.rightOfHotbarX(width) : Integer.MAX_VALUE / 2;
            int room = ActionBarClearance.room(width, clearLeft, clearRight);
            int centreY = HudSlots.actionBarCentreY(height, stack, random.nextInt(3) == 0 ? stack + 20 : HudSlots.OVER_HOTBAR);
            boolean over = docking && ActionBarClearance.meetsDocking(centreY, height);
            int lastY = over ? ActionBarClearance.overCentreLastY(height) : centreY - HudSlots.ACTION_BAR_TEXT_UP;
            int most = over ? HudSlots.ACTION_BAR_ROWS : HudSlots.actionBarRows(centreY, docking ? DockingLayer.bottom(height) : Integer.MIN_VALUE / 2);
            int length = 6 + random.nextInt(4 * width);
            int[] rows = rows(random, length, room, most, over);
            HintCardLayout.Line line = ActionBarClearance.rows(centre, lastY, rows);
            // Up to the longest built-in hint's text, the first launch's 339 characters, at about 6 px a character.
            int chars = 10 + random.nextInt(340);
            int titleChars = chars / 5;
            java.util.function.IntUnaryOperator heightFor = w -> HintCardLayout.height(1 + titleChars * 6 / HintCardLayout.textWidth(w),
                    1 + chars * 6 / HintCardLayout.textWidth(w));
            HintCardLayout.Place place = HintCardLayout.place(width, height, besideTop, line, heightFor);
            int cardHeight = heightFor.applyAsInt(place.width());
            int top = place.bottom() - cardHeight;
            String at = " (seed " + seed + ", case " + i + ": GUI " + width + "x" + height + ", stack " + stack + (helm ? ", at a Helm" : "")
                    + (docking ? ", docking" : "") + (over ? ", over the crosshair" : "") + ", rows " + java.util.Arrays.toString(rows) + ", room "
                    + room + ", line " + line + ", card " + place + " " + cardHeight + " tall)";
            HintCardLayout.Place alone = HintCardLayout.place(width, height, besideTop, heightFor);
            assertEquals(height - HintCardLayout.ABOVE, alone.bottom(), "with no line the card keeps its place" + at);
            if (!alone.equals(place)) {
                moved++;
            }
            if (HintCardLayout.waits(height, top, docking)) {
                // The card waits behind the docking readout, as it always did, or for room over the line: nothing is drawn to meet.
                waited++;
                continue;
            }
            checked++;
            assertFalse(line.meets(place.x(), top, place.width(), place.bottom()), "the card meets the action bar line" + at);
            assertTrue(top >= 0, "the card runs off the screen's top" + at);
            boolean right = place.x() > centre;
            if (right) {
                assertTrue(place.x() >= centre + HintCardLayout.CROSSHAIR_HALF + HintCardLayout.CROSSHAIR_GAP, "right of the crosshair, clear of it" + at);
            } else if (!helm || besideTop >= height - HintCardLayout.ABOVE) {
                assertFalse(HintCardLayout.reachesCrosshair(height, top), "a centred card across the crosshair" + at);
            }
        }
        assertTrue(checked > 10_000, "most cases drawn: " + checked + ", waited " + waited);
        assertTrue(moved > 1_000, "the line moved the card in many cases, or the test checks nothing: " + moved);
    }

    /** The widths of a line {@code length} px long wrapped as {@link ActionBarClearance} wraps it: a row of vanilla's when it fits. */
    private static int[] rows(Random random, int length, int room, int most, boolean over) {
        if (room <= 0 || length <= room && !over) {
            return new int[] {length};
        }
        int count = (length + room - 1) / room;
        if (count > most) {
            return new int[] {room};
        }
        int[] rows = new int[count];
        int left = length;
        for (int r = 0; r < count; r++) {
            // Words break short of the room: a row is up to a word's width narrower.
            rows[r] = r == count - 1 ? Math.max(1, left) : Math.max(1, room - random.nextInt(Math.min(room, 40)));
            left -= rows[r];
        }
        return rows;
    }
}
