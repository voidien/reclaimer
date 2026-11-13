package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** What a section can spare the body of G-force harm (G-force, step 3a): its wear down to half its condition, scaled by how much it takes. */
class WearRoomTest {
    @Test
    void aWholeSectionCanSpareHalfItsConditionAtAFullRate() {
        assertEquals(0.5f, Wear.room(1f, 1f, Wear.FULL_EFFECT), 1e-6f);
        assertEquals(0.3f, Wear.room(0.8f, 1f, Wear.FULL_EFFECT), 1e-6f);
    }

    @Test
    void aSectionThatTakesLessOfEachAmountSparesMore() {
        // Half its wear resisted: twice the amount to take it to the floor.
        assertEquals(1.0f, Wear.room(1f, 0.5f, Wear.FULL_EFFECT), 1e-6f);
    }

    @Test
    void atOrBelowTheFloorItSparesNothing() {
        assertEquals(0f, Wear.room(Wear.FULL_EFFECT, 1f, Wear.FULL_EFFECT));
        assertEquals(0f, Wear.room(0.3f, 1f, Wear.FULL_EFFECT));
    }

    @Test
    void aSectionThatNeverWearsSparesNothing() {
        // Or a body could never be harmed.
        assertEquals(0f, Wear.room(1f, 0f, Wear.FULL_EFFECT));
        assertEquals(0f, Wear.room(1f, -1f, Wear.FULL_EFFECT));
        assertEquals(0f, Wear.room(1f, Float.NaN, Wear.FULL_EFFECT));
    }

    @Test
    void aTinyRateIsNeverPastEveryFloat() {
        assertEquals(Float.MAX_VALUE, Wear.room(1f, Float.MIN_VALUE, Wear.FULL_EFFECT));
    }
}
