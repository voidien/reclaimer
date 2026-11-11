package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The held down mark: which way the arrow points for a camera looking along, at and away from the floor, rolled or not, and where it sits. */
class HeldDownMarkTest {
    private static final double EPS = 1.0E-9;
    private static final Vector3d DOWN = new Vector3d(0, -1, 0);

    /** A camera with no roll looking at {@code pitch} degrees below the level (vanilla's), facing +Z. */
    private static HeldDownMark.Mark at(double pitch, double roll) {
        double p = Math.toRadians(pitch);
        Vector3d forward = new Vector3d(0, -Math.sin(p), Math.cos(p));
        Vector3d up = new Vector3d(0, Math.cos(p), Math.sin(p));
        Vector3d left = new Vector3d(1, 0, 0);
        // Rolled to the right by roll degrees: up and left turn about the look.
        double r = Math.toRadians(roll);
        Vector3d rolledUp = new Vector3d(up).mul(Math.cos(r)).add(new Vector3d(left).mul(Math.sin(r)));
        Vector3d rolledLeft = new Vector3d(left).mul(Math.cos(r)).sub(new Vector3d(up).mul(Math.sin(r)));
        return HeldDownMark.of(DOWN, forward, rolledUp, rolledLeft);
    }

    @Test
    void lookingLevelTheArrowPointsDownTheScreenAtFullLength() {
        HeldDownMark.Mark mark = at(0, 0);
        assertEquals(HeldDownMark.Kind.ARROW, mark.kind());
        assertEquals(0.0, mark.x(), EPS, "not sideways");
        assertEquals(1.0, mark.y(), EPS, "down the screen");
        assertEquals(1.0, mark.across(), EPS, "all of down lies across the screen");
        assertEquals(HeldDownLayer.LONGEST, HeldDownMark.length(mark.across(), HeldDownLayer.LONGEST));
    }

    @Test
    void lookingPartlyDownTheArrowShortens() {
        HeldDownMark.Mark mark = at(60, 0);
        assertEquals(HeldDownMark.Kind.ARROW, mark.kind());
        assertEquals(1.0, mark.y(), EPS, "still down the screen");
        assertEquals(0.5, mark.across(), 1.0E-6, "half of down across the screen at 60 degrees");
        assertTrue(HeldDownMark.length(mark.across(), HeldDownLayer.LONGEST) < HeldDownLayer.LONGEST, "shorter than the longest");
        assertEquals(4, HeldDownMark.length(0.0, HeldDownLayer.LONGEST), "never under 4 px");
    }

    @Test
    void lookingAtTheFloorDownIsAheadAndAwayFromItBehind() {
        assertEquals(HeldDownMark.Kind.AHEAD, at(89, 0).kind(), "the floor straight ahead");
        assertEquals(HeldDownMark.Kind.BEHIND, at(-89, 0).kind(), "the floor straight behind");
        assertEquals(HeldDownMark.Kind.ARROW, at(70, 0).kind(), "a third of down across the screen is still an arrow");
    }

    @Test
    void aRolledCameraTurnsTheArrowTheOtherWay() {
        // The view rolled right by 90 degrees: the floor is to the left of the screen.
        HeldDownMark.Mark right = at(0, 90);
        assertEquals(HeldDownMark.Kind.ARROW, right.kind());
        assertEquals(-1.0, right.x(), EPS, "to the left of the screen");
        assertEquals(0.0, right.y(), EPS);
        HeldDownMark.Mark left = at(0, -90);
        assertEquals(1.0, left.x(), EPS, "rolled left, to the right");
        HeldDownMark.Mark upsideDown = at(0, 180);
        assertEquals(-1.0, upsideDown.y(), EPS, "upside down, up the screen");
    }

    /** The box, its arrow's floor line and the label stay inside the attitude box's place, which the chat already rises over. */
    @Test
    void theMarkStaysInTheAttitudeBoxsPlace() {
        for (int[] screen : new int[][] {{320, 240}, {480, 270}, {960, 540}}) {
            int ax = HudSlots.attitudeX(screen[0]);
            int ay = HudSlots.attitudeY(screen[1]);
            int half = HudSlots.ATTITUDE_HALF;
            int left = ax - half - 1, right = ax + half + 1, top = ay - half - 1, bottom = ay + half + 1;
            int cx = HeldDownLayer.centreX(screen[0]);
            int cy = HeldDownLayer.centreY(screen[1]);
            String at = " at " + screen[0] + "x" + screen[1];
            assertTrue(cx - HeldDownLayer.HALF - 1 >= left && cx + HeldDownLayer.HALF + 1 <= right, "the box across" + at);
            assertTrue(cy - HeldDownLayer.HALF - 1 >= top && cy + HeldDownLayer.HALF + 1 <= bottom, "the box down" + at);
            assertTrue(HeldDownLayer.LONGEST + 2 <= HeldDownLayer.HALF, "the floor line inside the box");
            assertTrue(HeldDownLayer.labelTop(screen[1]) >= top, "the label" + at);
            assertTrue(HeldDownLayer.labelTop(screen[1]) + HudPiece.ROW <= cy - HeldDownLayer.HALF - 1, "the label over the box" + at);
            assertEquals(right - left, HeldDownLayer.labelRoom(), "the label no wider than the place");
        }
    }

    @Test
    void theAheadMarkIsSquareCentredAndUnlikeBehind() {
        assertEquals(ProgradeLayer.SIZE, HeldDownLayer.AHEAD.size());
        for (String row : HeldDownLayer.AHEAD) {
            assertEquals(ProgradeLayer.SIZE, row.length());
            assertEquals(new StringBuilder(row).reverse().toString(), row, "mirrored: " + row);
        }
        assertEquals('#', HeldDownLayer.AHEAD.get(ProgradeLayer.HALF).charAt(ProgradeLayer.HALF), "a dot on the point");
        assertTrue(!HeldDownLayer.AHEAD.equals(ProgradeLayer.RETROGRADE));
    }

    @org.junit.jupiter.api.Test
    void theLabelNamesTheBootsWhileTheyHold() {
        org.junit.jupiter.api.Assertions.assertEquals("hud.void_reclaimer.held_boots", HeldDownMark.label(true).key());
        org.junit.jupiter.api.Assertions.assertEquals(com.voidreclaimer.client.screen.Kit.ACCENT, HeldDownMark.label(true).colour(), "bright, so it reads as a state");
        org.junit.jupiter.api.Assertions.assertEquals("hud.void_reclaimer.held_down", HeldDownMark.label(false).key());
        org.junit.jupiter.api.Assertions.assertEquals(com.voidreclaimer.client.screen.Kit.DIM, HeldDownMark.label(false).colour());
    }
}
