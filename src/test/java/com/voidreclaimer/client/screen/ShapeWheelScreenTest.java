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

    private static double[] middle(int place, int places) {
        double a = -Math.PI / 2 + place * Math.PI * 2 / places;
        return new double[] {Math.cos(a) * ShapeWheelScreen.RADIUS, Math.sin(a) * ShapeWheelScreen.RADIUS};
    }

    @Test
    void theMouseOnACellPointsAtItsShape() {
        for (int places : new int[] {ShapeWheelScreen.places(ALL), ShapeWheelScreen.places(PlateShape.SLOPING)}) {
            for (int place = 0; place < places; place++) {
                double[] at = middle(place, places);
                assertEquals(place, ShapeWheelScreen.placeAt(at[0], at[1], places), "the middle of cell " + place);
                // Halfway in, and just short of the line to the next cell on both sides.
                assertEquals(place, ShapeWheelScreen.placeAt(at[0] / 2, at[1] / 2, places), "halfway to cell " + place);
                double edge = Math.PI / places * 0.98;
                for (double turn : new double[] {edge, -edge}) {
                    assertEquals(place, ShapeWheelScreen.placeAt(at[0] * Math.cos(turn) - at[1] * Math.sin(turn), at[0] * Math.sin(turn) + at[1] * Math.cos(turn), places),
                            "cell " + place + ", turned by " + turn);
                }
            }
            assertEquals(-1, ShapeWheelScreen.placeAt(3, -4, places), "the middle points at none");
        }
    }

    @Test
    void theWheelHoldsTheWholeBlockAndEveryShapeOnce() {
        for (List<PlateShape> shapes : List.of(ALL, PlateShape.SLOPING)) {
            assertNull(ShapeWheelScreen.shapeAt(0, shapes), "the whole block is at the top");
            Set<PlateShape> seen = new HashSet<>();
            for (int place = 1; place < ShapeWheelScreen.places(shapes); place++) {
                assertTrue(seen.add(ShapeWheelScreen.shapeAt(place, shapes)), "place " + place + " has a shape twice");
            }
            assertEquals(Set.copyOf(shapes), seen);
        }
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
        int places = ShapeWheelScreen.places(ALL);
        for (int place = 0; place < places; place++) {
            double[] a = middle(place, places);
            double[] b = middle((place + 1) % places, places);
            // In whole pixels, as the cells are drawn.
            assertTrue(Math.max(Math.abs(Math.round(a[0]) - Math.round(b[0])), Math.abs(Math.round(a[1]) - Math.round(b[1]))) >= ShapeWheelScreen.CELL, "cells " + place + " and the next overlap");
        }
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
