package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The held down mark: which way down points on the screen for a camera looking along, at and away from the floor, rolled or not, and the held row's word. */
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
    void lookingLevelDownPointsDownTheScreenWhollyAcross() {
        HeldDownMark.Mark mark = at(0, 0);
        assertEquals(HeldDownMark.Kind.ARROW, mark.kind());
        assertEquals(0.0, mark.x(), EPS, "not sideways");
        assertEquals(1.0, mark.y(), EPS, "down the screen");
        assertEquals(1.0, mark.across(), EPS, "all of down lies across the screen");
    }

    @Test
    void lookingPartlyDownLessOfDownLiesAcross() {
        HeldDownMark.Mark mark = at(60, 0);
        assertEquals(HeldDownMark.Kind.ARROW, mark.kind());
        assertEquals(1.0, mark.y(), EPS, "still down the screen");
        assertEquals(0.5, mark.across(), 1.0E-6, "half of down across the screen at 60 degrees");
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

    @org.junit.jupiter.api.Test
    void theLabelNamesTheBootsWhileTheyHold() {
        org.junit.jupiter.api.Assertions.assertEquals("hud.void_reclaimer.held_boots", HeldDownMark.label(true).key());
        org.junit.jupiter.api.Assertions.assertEquals(com.voidreclaimer.client.screen.Kit.ACCENT, HeldDownMark.label(true).colour(), "bright, so it reads as a state");
        org.junit.jupiter.api.Assertions.assertEquals("hud.void_reclaimer.held_down", HeldDownMark.label(false).key());
        org.junit.jupiter.api.Assertions.assertEquals(com.voidreclaimer.client.screen.Kit.DIM, HeldDownMark.label(false).colour());
    }
}
