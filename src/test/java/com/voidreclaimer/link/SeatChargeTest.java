package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.energy.EnergyData;
import org.junit.jupiter.api.Test;

class SeatChargeTest {
    private static final EnergyData LOW = new EnergyData(10f, 100f, false);

    @Test
    void aSecondGivesTheRate() {
        assertEquals(10.5f, SeatCharge.after(LOW, 20L, 0.5).energy(), 0.001f);
    }

    @Test
    void itStopsAtTheCapacity() {
        assertEquals(100f, SeatCharge.after(LOW, 1_000_000L, 0.5).energy(), 0.001f);
    }

    @Test
    void aFullBodyStaysAsItIs() {
        EnergyData over = new EnergyData(120f, 100f, false);
        assertEquals(over, SeatCharge.after(over, 20L, 0.5));
    }

    @Test
    void aClockThatWentBackGivesNothing() {
        assertEquals(LOW, SeatCharge.after(LOW, -5L, 0.5));
    }

    @Test
    void aStandingSeatChargesUntilNow() {
        assertEquals(400L, SeatCharge.ticks(100L, 0L, 500L));
    }

    @Test
    void aSeatThatWasLostChargesOnlyUntilItWent() {
        assertEquals(200L, SeatCharge.ticks(100L, 300L, 500L));
        assertEquals(15f, SeatCharge.after(LOW, SeatCharge.ticks(100L, 300L, 500L), 0.5).energy(), 0.001f);
        assertEquals(20f, SeatCharge.after(LOW, SeatCharge.ticks(100L, 0L, 500L), 0.5).energy(), 0.001f, "a standing seat goes on");
    }

    @Test
    void aLossStillToComeCountsAsStanding() {
        assertEquals(400L, SeatCharge.ticks(100L, 600L, 500L));
    }

    @Test
    void aSeatLostBeforeTheLinkBeganChargesNothing() {
        assertEquals(LOW, SeatCharge.after(LOW, SeatCharge.ticks(100L, 50L, 500L), 0.5));
    }

    @Test
    void aLossIsNeverNotedAsZeroBecauseZeroMeansTheSeatStands() {
        assertEquals(1L, SeatCharge.lostAt(0L));
        assertEquals(1L, SeatCharge.lostAt(1L));
        assertEquals(12_345L, SeatCharge.lostAt(12_345L));
    }

    @Test
    void lowPowerIsTheTickersToLift() {
        assertEquals(true, SeatCharge.after(new EnergyData(0f, 100f, true), 20L, 0.5).lowPower());
    }

    @Test
    void aStandingSeatIsNeverToldLost() {
        assertFalse(SeatCharge.toldLost(0L, 10_000L));
    }

    @Test
    void aLossYoungerThanTwoChecksMayBeAMoveAndIsNotTold() {
        assertFalse(SeatCharge.toldLost(1_000L, 1_000L));
        assertFalse(SeatCharge.toldLost(1_000L, 1_000L + SeatCharge.MAY_BE_MOVED_TICKS - 1));
        assertTrue(SeatCharge.toldLost(1_000L, 1_000L + SeatCharge.MAY_BE_MOVED_TICKS));
        assertEquals(2L * SeatCharge.CHECK_TICKS, SeatCharge.MAY_BE_MOVED_TICKS);
    }

    @Test
    void aClockThatWentBackTellsNothing() {
        assertFalse(SeatCharge.toldLost(5_000L, 1_000L));
    }
}
