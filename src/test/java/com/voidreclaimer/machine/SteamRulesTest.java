package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SteamRulesTest {
    @Test
    void iceMeltsIntoTheTankWhileThereIsRoom() {
        SteamRules.Tick tick = SteamRules.step(0, 16_000, 0, 1_000, false, 10, 400);
        assertTrue(tick.tookIce());
        assertEquals(1_000, tick.water());
        assertFalse(tick.running(), "no fuel, no turning");
    }

    @Test
    void aFullTankLeavesTheIceInItsSlot() {
        SteamRules.Tick tick = SteamRules.step(15_500, 16_000, 0, 1_000, false, 10, 400);
        assertFalse(tick.tookIce());
        assertEquals(15_500, tick.water());
    }

    @Test
    void fuelAndWaterTurnIt() {
        SteamRules.Tick tick = SteamRules.step(1_000, 16_000, 0, 0, true, 10, 400);
        assertTrue(tick.tookFuel());
        assertTrue(tick.running());
        assertEquals(399, tick.burning());
        assertEquals(990, tick.water());
    }

    @Test
    void aDryTankKeepsItsFuel() {
        SteamRules.Tick tick = SteamRules.step(5, 16_000, 0, 0, true, 10, 400);
        assertFalse(tick.tookFuel(), "lit a piece with no water to boil");
        assertFalse(tick.running());
        SteamRules.Tick burning = SteamRules.step(0, 16_000, 120, 0, true, 10, 400);
        assertFalse(burning.running());
        assertEquals(120, burning.burning(), "a burning piece went down with nothing to boil");
    }

    @Test
    void aBurningPieceRunsOutAndTheNextIsLit() {
        SteamRules.Tick last = SteamRules.step(1_000, 16_000, 1, 0, true, 10, 400);
        assertTrue(last.running());
        assertEquals(0, last.burning());
        assertFalse(last.tookFuel(), "lit the next piece while one still burned");
        SteamRules.Tick next = SteamRules.step(last.water(), 16_000, last.burning(), 0, true, 10, 400);
        assertTrue(next.tookFuel());
        assertTrue(next.running());
    }

    @Test
    void noFuelStopsIt() {
        SteamRules.Tick tick = SteamRules.step(1_000, 16_000, 0, 0, false, 10, 400);
        assertFalse(tick.running());
        assertEquals(1_000, tick.water());
    }
}
