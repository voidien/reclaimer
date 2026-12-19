package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrashReportTest {
    @Test
    void aCrashIsToldASecondAfterItsFirstBlock() {
        assertFalse(CrashReport.due(100, 119));
        assertTrue(CrashReport.due(100, 120));
        assertTrue(CrashReport.due(100, 500));
    }

    @Test
    void aBreakCountsAsBrokenAndCostsNoMendDust() {
        CrashReport.Tally tally = new CrashReport.Tally(0, 0, 0).add(true, 5).add(false, 2).add(false, 1.5f);
        assertEquals(1, tally.broken());
        assertEquals(2, tally.cracked());
        assertEquals(3.5f, tally.dust(), 1e-6);
    }

    @Test
    void eachStageWornIsOneMendAndAHitWearsAtLeastOne() {
        assertEquals(1.5f, CrashReport.mendDust(1.5f, 0), 1e-6);
        assertEquals(1.5f, CrashReport.mendDust(1.5f, 1), 1e-6);
        assertEquals(4.5f, CrashReport.mendDust(1.5f, 3), 1e-6);
    }

    @Test
    void theDustToldIsRoundedUpSoItNeverSaysLessThanTheMendCosts() {
        assertEquals(4, new CrashReport.Tally(0, 2, 3.2f).dustTold());
        assertEquals(3, new CrashReport.Tally(0, 2, 3.0f).dustTold());
        assertEquals(0, new CrashReport.Tally(3, 0, 0).dustTold());
    }
}
