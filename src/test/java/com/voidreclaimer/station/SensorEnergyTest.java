package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The Vessel Sensor's energy sums (the owner's answer of 2026-11-14, "the Vessel Sensor needs power"). */
class SensorEnergyTest {
    @Test
    void aBufferTakesWhatFitsAndNoMore() {
        assertEquals(500, SensorEnergy.accepted(0, 4000, 500), "an empty buffer takes all of a small offer");
        assertEquals(100, SensorEnergy.accepted(3900, 4000, 500), "a nearly full buffer takes what fits");
        assertEquals(0, SensorEnergy.accepted(4000, 4000, 500), "a full buffer takes nothing");
        assertEquals(0, SensorEnergy.accepted(5000, 4000, 500), "a buffer over a lowered capacity takes nothing, and gives nothing back");
        assertEquals(0, SensorEnergy.accepted(0, 4000, -5), "a negative offer takes nothing");
    }

    @Test
    void aUseIsAllOrNothing() {
        assertEquals(800, SensorEnergy.afterUse(1000, 200), "a use takes its cost");
        assertEquals(0, SensorEnergy.afterUse(200, 200), "the last of the buffer pays for one use");
        assertEquals(-1, SensorEnergy.afterUse(199, 200), "too little pays for none, and nothing is taken");
        assertEquals(50, SensorEnergy.afterUse(50, 0), "a free use takes nothing");
        assertEquals(50, SensorEnergy.afterUse(50, -10), "a negative cost is free");
    }
}
