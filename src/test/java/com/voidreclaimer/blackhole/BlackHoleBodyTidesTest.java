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
}
