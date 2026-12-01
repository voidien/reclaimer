package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ModuleStandInTest {
    @Test
    void onlyAModuleWithNoModelGetsTheStandIn() {
        assertTrue(ModuleStandIn.wanted("module", false), "a fitted module with no model shows as a box");
        assertFalse(ModuleStandIn.wanted("module", true), "a module with a model draws its model");
        assertFalse(ModuleStandIn.wanted("section", false), "a section with no model still draws nothing");
        assertFalse(ModuleStandIn.wanted("section", true));
    }

    @Test
    void theTintIsTheAverageOfTheIconsPixels() {
        // ABGR, as NativeImage gives them: pure red and pure blue average to purple.
        int red = 0xFF0000FF;
        int blue = 0xFFFF0000;
        assertEquals(0xFF800080, ModuleStandIn.averageColour(new int[] {red, blue}));
        // Green and its channel order: ABGR green is ARGB green.
        assertEquals(0xFF00FF00, ModuleStandIn.averageColour(new int[] {0xFF00FF00, 0xFF00FF00}));
        // An icon of one colour keeps that colour, its channels swapped into ARGB.
        assertEquals(0xFF332211, ModuleStandIn.averageColour(new int[] {0xFF112233, 0xFF112233, 0xFF112233}));
    }

    @Test
    void seeThroughPixelsDoNotDarkenTheTint() {
        int white = 0xFFFFFFFF;
        assertEquals(0xFFFFFFFF, ModuleStandIn.averageColour(new int[] {white, 0x00000000, 0x00000000, 0x00000000}),
                "the transparent background of an icon adds nothing");
        // A half see-through black pixel counts half as much as an opaque white one.
        assertEquals(0xFFAAAAAA, ModuleStandIn.averageColour(new int[] {white, 0x80000000}));
    }

    @Test
    void anIconWithNothingToShowFallsBackToGrey() {
        assertEquals(ModuleStandIn.FALLBACK, ModuleStandIn.averageColour(new int[0]));
        assertEquals(ModuleStandIn.FALLBACK, ModuleStandIn.averageColour(new int[] {0x00FFFFFF, 0x00123456}));
    }

    @Test
    void coloursMultiplyChannelByChannel() {
        assertEquals(0xFF336699, ModuleStandIn.multiply(0xFF336699, 0xFFFFFFFF));
        assertEquals(0x80000000, ModuleStandIn.multiply(0xFF336699, 0x80000000));
        assertEquals(0x40404040, ModuleStandIn.multiply(0x80808080, 0x80808080));
    }
}
