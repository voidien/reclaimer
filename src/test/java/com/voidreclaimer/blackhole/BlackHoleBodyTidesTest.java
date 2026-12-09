package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BlackHoleBodyTidesTest {
    @Test
    void theFullAmountAtTheEdge() {
        assertEquals(0.05f, BlackHoleBodyTides.amount(0.05, 1.0, 1.0), 1e-6f);
    }

    @Test
    void lessTheShallowerTheBodyLies() {
        assertEquals(0.0125f, BlackHoleBodyTides.amount(0.05, 0.25, 1.0), 1e-6f);
    }

    @Test
    void scaledByTheTimeItWasThere() {
        assertEquals(0.025f, BlackHoleBodyTides.amount(0.05, 1.0, 0.5), 1e-6f);
    }

    @Test
    void noneAtTheBandsOuterSideOrBeyond() {
        assertEquals(0f, BlackHoleBodyTides.amount(0.05, 0.0, 1.0));
        assertEquals(0f, BlackHoleBodyTides.amount(0.05, -0.5, 1.0));
    }

    @Test
    void noneWhenSwitchedOff() {
        assertEquals(0f, BlackHoleBodyTides.amount(0.0, 1.0, 1.0));
        assertEquals(0f, BlackHoleBodyTides.amount(Double.NaN, 1.0, 1.0));
    }

    @Test
    void aBodysClientIsToldTheBandOnlyWhereItWears() {
        assertEquals(48.0, BlackHoleBodyTides.band(48.0, 0.05));
        assertEquals(0.0, BlackHoleBodyTides.band(48.0, 0.0), "switched off: no row says parts wear");
        assertEquals(0.0, BlackHoleBodyTides.band(48.0, Double.NaN));
    }

    @Test
    void neverMoreThanTheEdgesDepth() {
        assertEquals(0.05f, BlackHoleBodyTides.amount(0.05, 3.0, 1.0), 1e-6f);
    }

    @Test
    void theBandLineSaysTheDepthAndWearAtTheEdge() {
        String line = BlackHoleBodyTides.bandLine(24.0, 24.0, 48.0, 0.05, null);
        assertEquals("Inner band: out to 48.0 blocks from the centre (24.0 past the edge); you are 24.0 blocks out, 1.00 deep in it: wear 0.0500 a second; not spared", line);
    }

    @Test
    void theBandLineHalfwayInAndSpared() {
        assertEquals("Inner band: out to 48.0 blocks from the centre (24.0 past the edge); you are 36.0 blocks out, 0.50 deep in it: wear 0.0250 a second; spared: creative",
                BlackHoleBodyTides.bandLine(36.0, 24.0, 48.0, 0.05, "creative"));
    }

    @Test
    void theBandLineOutsideOrSwitchedOff() {
        assertEquals("Inner band: out to 48.0 blocks from the centre (24.0 past the edge); you are 60.0 blocks out, outside it: no wear; not spared",
                BlackHoleBodyTides.bandLine(60.0, 24.0, 48.0, 0.05, null));
        assertEquals("Inner band: out to 48.0 blocks from the centre (24.0 past the edge); wears no body (blackHoles.bodyWearPerSecond is 0)",
                BlackHoleBodyTides.bandLine(30.0, 24.0, 48.0, 0.0, null));
    }

    @Test
    void sparedAsTheEdgeSparesThem() {
        org.junit.jupiter.api.Assertions.assertNull(BlackHoleBodyTides.sparedBy(false, false, false, false));
        assertEquals("creative", BlackHoleBodyTides.sparedBy(true, false, false, false));
        assertEquals("spectating", BlackHoleBodyTides.sparedBy(false, true, false, false));
        assertEquals("dying", BlackHoleBodyTides.sparedBy(false, false, true, false));
        assertEquals("carried", BlackHoleBodyTides.sparedBy(false, false, false, true));
    }
}
