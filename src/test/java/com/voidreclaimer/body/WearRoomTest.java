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

    @Test
    void aModuleHasTheShareOfItsSectionsRoomThatItsMassIsOfTheSections() {
        // The owner's answer of 2026-11-14 (row n1114b-module-room): a light module soaks less, a heavy one all a section does.
        assertEquals(0.25f, Wear.moduleWeight(0.1f, 0.4f, 0.05f), 1e-6f);
        assertEquals(1f, Wear.moduleWeight(0.4f, 0.4f, 0.05f), 1e-6f);
        assertEquals(1f, Wear.moduleWeight(3f, 0.5f, 0.05f), 1e-6f);
        // Its room is what takes it to half at the rate its weight gives: a quarter of a whole section's.
        assertEquals(0.125f, Wear.room(1f, 1f / Wear.moduleWeight(0.1f, 0.4f, 0.05f), Wear.FULL_EFFECT), 1e-6f);
    }

    @Test
    void theLightestModuleKeepsTheFloorAndASectionOfNoMassLeavesItAll() {
        assertEquals(0.05f, Wear.moduleWeight(0.001f, 2f, 0.05f), 1e-6f);
        assertEquals(0.05f, Wear.moduleWeight(0f, 2f, 0.05f), 1e-6f);
        assertEquals(0.05f, Wear.moduleWeight(Float.NaN, 2f, 0.05f), 1e-6f);
        assertEquals(1f, Wear.moduleWeight(0.1f, 0f, 0.05f), 1e-6f);
        assertEquals(1f, Wear.moduleWeight(0.1f, Float.NaN, 0.05f), 1e-6f);
        // A floor of 1 gives every module a section's room, as before the answer; a floor of nothing is never a weight of nothing.
        assertEquals(1f, Wear.moduleWeight(0.01f, 2f, 1f), 1e-6f);
        assertEquals(Float.MIN_NORMAL, Wear.moduleWeight(0f, 2f, 0f));
    }
}
