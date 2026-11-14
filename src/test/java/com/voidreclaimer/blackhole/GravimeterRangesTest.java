package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** How far a Gravimeter reads, and where its reading becomes a full mark. */
class GravimeterRangesTest {
    @Test
    void itReadsOutToItsRangeAndNoFurther() {
        assertTrue(Gravimeter.reads(30_000, 30_000), "at its range");
        assertTrue(Gravimeter.reads(0, 30_000));
        assertFalse(Gravimeter.reads(30_000.5, 30_000), "past its range");
        assertFalse(Gravimeter.reads(1, 0), "no range reads nothing past the body");
    }

    @Test
    void aFullMarkOnlyWithinTheMarksRange() {
        assertTrue(Gravimeter.full(5_000, 30_000, 5_000), "at the mark's range");
        assertFalse(Gravimeter.full(5_001, 30_000, 5_000), "a bearing, past the mark's range");
        assertFalse(Gravimeter.full(12_000, 10_000, 50_000), "a mark's range past the range reads as the range");
        assertTrue(Gravimeter.full(9_000, 10_000, 50_000));
    }
}
