package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.Config;
import org.junit.jupiter.api.Test;

/**
 * A Charging Pad's buffer at the defaults holds enough to charge one drone from where it goes home to where it goes back to work (the T14's measure of
 * 2026-11-12, i012): a pad that is not fed, on a base the sun can't reach, used to give up partway. The Forge Energy a drone's whole trip costs is the
 * charge it needs, over what the pad gives it each tick, times what the pad pays each tick.
 */
class ChargingPadDefaultsTest {
    /** Forge Energy one drone's trip from {@code homeBelow} to {@code homeFull} of its battery costs a pad, at the given values. */
    static double tripCost(double below, double full, double battery, double padCharge, double fePerTick) {
        return (full - below) * battery / padCharge * fePerTick;
    }

    @Test
    void theTripIsWorkedOutFromTheDrainsAndTheRates() {
        // 70% of 2,400 is 1,680 charge, at 3 a tick is 560 ticks, at 10 Forge Energy a tick is 5,600.
        assertEquals(5_600.0, tripCost(0.2, 0.9, 2_400, 3, 10), 1.0E-9);
        assertEquals(1_000.0, tripCost(0.0, 1.0, 1_000, 10, 10), 1.0E-9);
    }

    @Test
    void aFullPadChargesOneDroneAtTheDefaults() {
        double trip = tripCost(Config.HELPER_HOME_BELOW.getDefault(), Config.HELPER_HOME_FULL.getDefault(), Config.HELPER_BATTERY_CAPACITY.getDefault(),
                Config.HELPER_PAD_CHARGE.getDefault(), Config.HELPER_PAD_FE_PER_TICK.getDefault());
        assertEquals(5_600.0, trip, 1.0E-6, "the defaults this test is worked out from changed: check what a pad should hold now");
        assertTrue(Config.HELPER_PAD_FE_BUFFER.getDefault() >= trip, "a full pad holds " + Config.HELPER_PAD_FE_BUFFER.getDefault() + " Forge Energy, and a drone's trip costs " + trip);
    }
}
