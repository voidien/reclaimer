package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.PlateShape;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The shape wheel's places: the mouse over a cell points at that cell's shape, and every shape has a cell that fits the smallest window. */
class ShapeWheelScreenTest {
    private static final List<PlateShape> ALL = PlateShape.PLATE;
    /** What every block that comes in shapes has: a plain plate, a wired one or a Cover Frame, a window, a lamp. */
    private static final List<List<PlateShape>> FAMILIES = List.of(ALL, PlateShape.CUT, PlateShape.GLAZED, PlateShape.SLOPING);

    private static int placeAt(double x, double y, List<PlateShape> shapes) {
        return ShapeWheelScreen.placeAt(x, y, ShapeWheelScreen.places(shapes), ShapeWheelScreen.inside(shapes));
    }

    private static int[] middle(int place, List<PlateShape> shapes) {
        return ShapeWheelScreen.middle(place, ShapeWheelScreen.places(shapes), ShapeWheelScreen.inside(shapes));
    }

    @Test
    void theMouseAnywhereOnACellPointsAtItsShape() {
        double half = ShapeWheelScreen.CELL / 2.0;
        for (List<PlateShape> shapes : FAMILIES) {
            for (int place = 0; place < ShapeWheelScreen.places(shapes); place++) {
                int[] at = middle(place, shapes);
                for (double x = -half; x < half; x++) {
                    for (double y = -half; y < half; y++) {
                        assertEquals(place, placeAt(at[0] + x, at[1] + y, shapes), "cell " + place + " of " + ShapeWheelScreen.places(shapes) + " at " + x + ", " + y);
                    }
                }
            }
            assertEquals(-1, placeAt(3, -4, shapes), "the middle points at none");
        }
    }

    /** Past a cell the mouse still points at it: out to the window's edge, and in toward the middle on the ring nearest it. */
    @Test
    void theWayFromTheMiddlePicksOnTheRingTheMouseIsOn() {
        int inside = ShapeWheelScreen.inside(ALL);
        assertEquals(0, placeAt(0, -40, ALL), "straight up inside the inner ring: the whole block");
        assertEquals(inside, placeAt(0, -200, ALL), "straight up past the outer ring: its first");
        assertEquals(PlateShape.SLOPE, ShapeWheelScreen.shapeAt(inside, ShapeWheelScreen.order(ALL)));
        assertEquals(0, placeAt(0, -40, PlateShape.SLOPING), "one ring: the whole block both near");
        assertEquals(0, placeAt(0, -200, PlateShape.SLOPING), "and far");
    }

    @Test
    void theWheelHoldsTheWholeBlockAndEveryShapeOnce() {
        for (List<PlateShape> shapes : FAMILIES) {
            List<PlateShape> order = ShapeWheelScreen.order(shapes);
            assertNull(ShapeWheelScreen.shapeAt(0, order), "the whole block is at the top");
            Set<PlateShape> seen = new HashSet<>();
            for (int place = 1; place < ShapeWheelScreen.places(shapes); place++) {
                assertTrue(seen.add(ShapeWheelScreen.shapeAt(place, order)), "place " + place + " has a shape twice");
            }
            assertEquals(Set.copyOf(shapes), seen);
        }
    }

    /** The flat shapes are on the inner ring and the slopes on the outer; a lamp and a window have few enough for one. */
    @Test
    void aBlockWithManyShapesHasTwoRingsAndOneWithFewHasOne() {
        for (List<PlateShape> shapes : List.of(ALL, PlateShape.CUT)) {
            int inside = ShapeWheelScreen.inside(shapes);
            List<PlateShape> order = ShapeWheelScreen.order(shapes);
            for (int place = 1; place < ShapeWheelScreen.places(shapes); place++) {
                PlateShape shape = ShapeWheelScreen.shapeAt(place, order);
                assertEquals(place < inside, ShapeWheelScreen.INSIDE.contains(shape), shape + " is on the wrong ring");
            }
            assertTrue(ShapeWheelScreen.places(shapes) - inside <= ShapeWheelScreen.ONE_RING, "the outer ring holds too many");
        }
        assertEquals(0, ShapeWheelScreen.inside(PlateShape.SLOPING));
        assertEquals(0, ShapeWheelScreen.inside(PlateShape.GLAZED));
    }

    /** A plain plate has stairs, beside its one slab; what has no stairs block shows no cell for them. */
    @Test
    void onlyAPlainPlateHasStairsBesideItsSlab() {
        assertEquals(Set.of(PlateShape.values()), Set.copyOf(ALL), "a plain plate comes in every shape");
        assertEquals(ALL.indexOf(PlateShape.SLAB) + 1, ALL.indexOf(PlateShape.STAIRS));
        assertTrue(!PlateShape.CUT.contains(PlateShape.STAIRS) && !PlateShape.SLOPING.contains(PlateShape.STAIRS));
    }

    @Test
    void theCellsDoNotOverlapAndFitTheSmallestWindow() {
        assertTrue(2 * ShapeWheelScreen.RADIUS + ShapeWheelScreen.CELL <= 240, "the game's smallest window is 240 high");
        for (List<PlateShape> shapes : FAMILIES) {
            for (int place = 0; place < ShapeWheelScreen.places(shapes); place++) {
                int[] a = middle(place, shapes);
                for (int other = 0; other < place; other++) {
                    int[] b = middle(other, shapes);
                    assertTrue(Math.max(Math.abs(a[0] - b[0]), Math.abs(a[1] - b[1])) >= ShapeWheelScreen.CELL, "cells " + place + " and " + other + " of "
                            + ShapeWheelScreen.places(shapes) + " overlap");
                }
            }
        }
    }

    /**
     * Within the inner ring the name over the picture and the words under it are clear of every cell: the line that says what letting go does, and
     * four for a plate cut in two or refused; three for a wired plate or a frame, which is never cut in two.
     */
    @Test
    void theNameAndTheWordsFitWithinTheInnerRing() {
        int name = ShapeWheelScreen.NAME_INSIDE_TOP;
        int words = ShapeWheelScreen.WORDS_INSIDE_TOP;
        for (List<PlateShape> shapes : List.of(ALL, PlateShape.CUT)) {
            for (int place = 0; place < ShapeWheelScreen.inside(shapes); place++) {
                int[] at = middle(place, shapes);
                assertTrue(clear(at, 54, name - 2, name + 9), "cell " + place + " is under the name");
                int lines = shapes == ALL ? 5 : 4;
                assertTrue(clear(at, ShapeWheelScreen.WORDS_INSIDE / 2 + 2, words - 2, words + lines * 11 + 2), "cell " + place + " is under the words");
            }
        }
    }

    /** Whether a cell round {@code at} is off a plate this wide to each side of the middle, from {@code top} down to {@code foot}. */
    private static boolean clear(int[] at, int wide, int top, int foot) {
        int half = ShapeWheelScreen.CELL / 2;
        return Math.abs(at[0]) - half >= wide || at[1] + half <= top || at[1] - half >= foot;
    }

    /** With the plates in the other hand and the main hand empty, a tool is in use: the shared key goes on opening the Module Wheel. */
    @Test
    void aPlateInTheOtherHandLeavesTheSharedKeyToTheTools() {
        assertTrue(ShapeWheelScreen.comesFirst(false, true, true), "a plate in the main hand: no tool works");
        assertTrue(!ShapeWheelScreen.comesFirst(true, true, true), "an empty main hand works a tool");
        assertTrue(ShapeWheelScreen.comesFirst(true, false, true), "a body with no tools has no Module Wheel");
        assertTrue(ShapeWheelScreen.comesFirst(true, true, false), "on a key of its own it always opens");
    }

    /** How many lines words this long take at a width, one unit between two, as the game's font breaks a text. */
    private static int lines(int wide, int... words) {
        int lines = 1;
        int at = 0;
        for (int word : words) {
            if (at > 0 && at + 1 + word > wide) {
                lines++;
                at = 0;
            }
            at += (at > 0 ? 1 : 0) + word;
        }
        return lines;
    }

    /** "Right-click: reshape what I aim at" was drawn with a lone "at" under the rest. */
    @Test
    void noWordIsLeftAloneOnTheLastLine() {
        int[] words = {12, 7, 4, 1, 3, 2};
        assertEquals(2, lines(32, words));
        int wide = ShapeWheelScreen.evenWidth(32, at -> lines(at, words));
        assertEquals(20, wide, "\"Right-click: reshape\" over \"what I aim at\"");
        assertEquals(2, lines(wide, words), "no line more for it");
        assertEquals(1, lines(ShapeWheelScreen.evenWidth(40, at -> lines(at, words)), words), "what fits in one line stays in one");
    }
}
