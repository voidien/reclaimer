package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DustMeasureTest {
    @Test
    void aBucketIsTenDust() {
        assertEquals(1000, DustMeasure.millibuckets(10f));
        assertEquals(10f, DustMeasure.dust(1000));
    }

    @Test
    void partOfAMillibucketIsDroppedAndAFloatOneShortIsNot() {
        assertEquals(12, DustMeasure.millibuckets(0.1234f));
        assertEquals(30, DustMeasure.millibuckets(0.1f + 0.2f));
    }

    @Test
    void noneOrABadNumberIsNoMillibuckets() {
        assertEquals(0, DustMeasure.millibuckets(0f));
        assertEquals(0, DustMeasure.millibuckets(-1f));
        assertEquals(0, DustMeasure.millibuckets(Float.NaN));
        assertEquals(0, DustMeasure.millibuckets(Float.POSITIVE_INFINITY));
    }
}
