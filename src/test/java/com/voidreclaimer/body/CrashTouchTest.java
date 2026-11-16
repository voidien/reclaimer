package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

class CrashTouchTest {
    private static final Vector3dc[] WORLD = CrashTouch.worldAxes();

    private static Vector3dc[] turned(Quaterniond turn) {
        return new Vector3dc[] {turn.transform(new Vector3d(1, 0, 0)), turn.transform(new Vector3d(0, 1, 0)), turn.transform(new Vector3d(0, 0, 1))};
    }

    @Test
    void blocksFaceToFaceTouchAndAGapDoesNot() {
        Vector3d hull = new Vector3d(0.5, 0.5, 0.5);
        assertTrue(CrashTouch.touches(hull, WORLD, 0.0, new Vector3d(1.5, 0.5, 0.5), WORLD), "faces that meet touch");
        assertFalse(CrashTouch.touches(hull, WORLD, 0.1, new Vector3d(1.8, 0.5, 0.5), WORLD), "braked 0.3 short of the wall: no touch");
        assertTrue(CrashTouch.touches(hull, WORLD, 0.35, new Vector3d(1.8, 0.5, 0.5), WORLD), "a tick at its speed reaches across the gap");
        assertFalse(CrashTouch.touches(hull, WORLD, 0.0, new Vector3d(1.5, 1.6, 0.5), WORLD), "beside it, a little above: no touch");
    }

    @Test
    void aTurnedHullReachesFurtherAlongItsDiagonal() {
        // Turned 45 degrees about y, a unit cube reaches 0.707 along x.
        Vector3dc[] diagonal = turned(new Quaterniond().rotateY(Math.PI / 4));
        Vector3d hull = new Vector3d(0.0, 0.0, 0.0);
        assertTrue(CrashTouch.touches(hull, diagonal, 0.0, new Vector3d(1.2, 0.0, 0.0), WORLD), "its corner reaches the wall");
        assertFalse(CrashTouch.touches(hull, diagonal, 0.0, new Vector3d(1.25, 0.0, 0.0), WORLD), "just past its corner's reach");
    }

    @Test
    void twoTurnedBlocksTouchOnlyWhenTheyReach() {
        // Both turned 45 degrees, about different axes, set apart along a diagonal.
        Vector3dc[] aboutY = turned(new Quaterniond().rotateY(Math.PI / 4));
        Vector3dc[] aboutX = turned(new Quaterniond().rotateX(Math.PI / 4));
        Vector3d hull = new Vector3d(0.0, 0.0, 0.0);
        assertFalse(CrashTouch.touches(hull, aboutY, 0.0, new Vector3d(0.0, 1.0, 1.0).normalize(1.5), aboutX), "two edges a little apart");
        assertTrue(CrashTouch.touches(hull, aboutY, 0.0, new Vector3d(0.0, 0.0, 0.0).add(0.0, 0.5, 0.5), aboutX), "deep in each other");
    }

    @Test
    void edgeToEdgeOnlyTheCrossAxesSplitThem() {
        // Turned 45 degrees about z and about y, side by side along x: no face axis splits them, z cross y does (1.5 > 0.707 + 0.707).
        Vector3dc[] aboutZ = turned(new Quaterniond().rotateZ(Math.PI / 4));
        Vector3dc[] aboutY = turned(new Quaterniond().rotateY(Math.PI / 4));
        Vector3d hull = new Vector3d(0.0, 0.0, 0.0);
        assertFalse(CrashTouch.touches(hull, aboutZ, 0.0, new Vector3d(1.5, 0.0, 0.0), aboutY), "edge to edge, a little apart");
        assertTrue(CrashTouch.touches(hull, aboutZ, 0.0, new Vector3d(1.4, 0.0, 0.0), aboutY), "edge to edge, crossing");
    }

    @Test
    void aFencesTopReachesHalfABlockPastItsCell() {
        // A hull block resting on a fence's top: its centre 1.5 above the fence cell's centre.
        Vector3d hull = new Vector3d(0.5, 2.0, 0.5);
        Vector3d fence = new Vector3d(0.5, 0.5, 0.5);
        double fenceTop = CrashTouch.overhang(0.375, 0.0, 0.375, 0.625, 1.5, 0.625);
        assertEquals(0.5, fenceTop, 1.0e-9);
        assertEquals(0.0, CrashTouch.overhang(0.0, 0.0, 0.0, 1.0, 0.5, 1.0), 1.0e-9, "a slab stays in its cell");
        assertFalse(CrashTouch.touches(hull, WORLD, CrashTouch.GROW, fence, WORLD), "as a whole cell, the fence is out of reach");
        assertTrue(CrashTouch.touches(hull, WORLD, CrashTouch.GROW, fence, WORLD, fenceTop), "its top is where the hull rests");
    }

    @Test
    void theBoxThatHoldsATurnedHull() {
        Vector3dc[] diagonal = turned(new Quaterniond().rotateY(Math.PI / 4));
        Vector3d reach = CrashTouch.reach(diagonal, 0.1, WORLD);
        assertEquals(0.6 * Math.sqrt(2.0), reach.x, 1.0e-9);
        assertEquals(0.6, reach.y, 1.0e-9);
        assertEquals(0.6 * Math.sqrt(2.0), reach.z, 1.0e-9);
        Vector3d own = CrashTouch.reach(diagonal, 0.1, diagonal);
        assertEquals(0.6, own.x, 1.0e-9, "in its own frame it is its own size");
    }

    @Test
    void aCornerFirstTouchIsFoundBesideTheBlockMet() {
        // A hull block yawed 45 degrees, its corner 0.049 into a wall that fills x = 2, at z 0.35 to 0.45: in the wall's cell z = 0. Its
        // change of speed points off along the wall, so the look along it meets the cell z = -1, which it does not touch.
        Vector3dc[] diagonal = turned(new Quaterniond().rotateY(Math.PI / 4));
        Vector3d hull = new Vector3d(1.2, 0.5, 0.4);
        CrashTouch.Cells wall = (x, y, z) -> x == 2 && y == 0 ? 0.0 : Double.NaN;
        assertFalse(CrashTouch.touches(hull, diagonal, 0.1, new Vector3d(2.5, 0.5, -0.5), WORLD), "the block met along the change of speed");
        int[] touched = CrashTouch.nearestTouched(hull, diagonal, 0.1, 0.5, wall);
        assertArrayEquals(new int[] {2, 0, 0}, touched, "the block beside it, which its corner touches");
        assertNull(CrashTouch.nearestTouched(new Vector3d(1.1, 0.5, 0.4), diagonal, 0.1, 0.5, wall), "0.05 short of the wall: none");
        CrashTouch.Cells fences = (x, y, z) -> x == 1 && y == -2 ? 0.5 : Double.NaN;
        assertArrayEquals(new int[] {1, -2, 0}, CrashTouch.nearestTouched(new Vector3d(1.5, 0.0, 0.5), WORLD, 0.1, 0.5, fences),
                "resting on a fence's top, a block above its cell");
    }
}
