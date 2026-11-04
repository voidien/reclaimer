package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import org.junit.jupiter.api.Test;

class HeaterRulesTest {
    private static final int FE = 40;
    private static final int FUEL = 800;

    @Test
    void nothingToBurnIsCold() {
        assertEquals(new HeaterRules.Tick(0, 0, false, HeatLevel.NONE), HeaterRules.step(0, 0, false, FE, FUEL));
        assertEquals(HeatLevel.NONE, HeaterRules.step(0, FE - 1, false, FE, FUEL).heat(), "not enough power for a tick");
    }

    @Test
    void fuelHeatsAndIsTakenOnlyWhenTheLastIsSpent() {
        HeaterRules.Tick first = HeaterRules.step(0, 0, true, FE, FUEL);
        assertTrue(first.tookFuel());
        assertEquals(HeatLevel.KINDLED, first.heat());
        assertEquals(FUEL - 1, first.fuelTicks());
        HeaterRules.Tick next = HeaterRules.step(first.fuelTicks(), 0, true, FE, FUEL);
        assertFalse(next.tookFuel(), "took a second piece while the first burned");
        assertEquals(FUEL - 2, next.fuelTicks());
        assertEquals(HeatLevel.KINDLED, HeaterRules.step(1, 0, false, FE, FUEL).heat(), "the last tick of a piece still heats");
        assertEquals(HeatLevel.NONE, HeaterRules.step(0, 0, false, FE, FUEL).heat());
    }

    @Test
    void powerSuperheatsAndTheFuelWaits() {
        HeaterRules.Tick tick = HeaterRules.step(300, 100, true, FE, FUEL);
        assertEquals(HeatLevel.SEETHING, tick.heat());
        assertEquals(60, tick.energy());
        assertEquals(300, tick.fuelTicks(), "fuel burned while power superheated");
        assertFalse(tick.tookFuel());
        assertEquals(HeatLevel.KINDLED, HeaterRules.step(300, FE - 1, true, FE, FUEL).heat(), "falls back to its fuel when power runs short");
    }

    @Test
    void createReadsTheseAsHeatedAndSuperheated() {
        // Create's HeatCondition: HEATED is anything but NONE and SMOULDERING, SUPERHEATED only SEETHING.
        assertTrue(HeatLevel.KINDLED != HeatLevel.NONE && HeatLevel.KINDLED != HeatLevel.SMOULDERING);
        assertTrue(HeatLevel.SEETHING.isAtLeast(HeatLevel.KINDLED));
    }
}
