package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RiderTicksTest {
    @Test
    void aVehicleThatDidNotTickWasSkipped() {
        assertTrue(RiderTicks.skipped(7, 100, 7, 100));
    }

    @Test
    void aVehicleThatTickedWasNot() {
        assertFalse(RiderTicks.skipped(7, 101, 7, 100));
    }

    @Test
    void aNewVehicleHasNothingToCompareWith() {
        assertFalse(RiderTicks.skipped(8, 100, 7, 100));
    }
}
