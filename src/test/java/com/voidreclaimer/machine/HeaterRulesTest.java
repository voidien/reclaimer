package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import org.junit.jupiter.api.Test;

class HeaterRulesTest {
    private static final int FE = 40;
    private static final int FUEL = 1600;

    @Test
    void nothingToBurnIsCold() {
        assertEquals(new HeaterRules.Tick(0, 0, false, HeatLevel.NONE), HeaterRules.step(0, 0, false, true, FE, FUEL));
        assertEquals(new HeaterRules.Tick(0, 0, false, HeatLevel.NONE), HeaterRules.step(0, FE - 1, false, true, FE, FUEL), "not enough power for a tick");
    }

    @Test
    void fuelHeatsAndIsTakenOnlyWhenTheLastIsSpent() {
        HeaterRules.Tick first = HeaterRules.step(0, 0, true, true, FE, FUEL);
        assertTrue(first.tookFuel());
        assertEquals(HeatLevel.KINDLED, first.heat());
        assertEquals(FUEL - 1, first.fuelTicks());
        HeaterRules.Tick next = HeaterRules.step(first.fuelTicks(), 0, true, true, FE, FUEL);
        assertFalse(next.tookFuel(), "took a second piece while the first burned");
        assertEquals(FUEL - 2, next.fuelTicks());
        assertEquals(HeatLevel.KINDLED, HeaterRules.step(1, 0, false, true, FE, FUEL).heat(), "the last tick of a piece still heats");
        assertEquals(HeatLevel.NONE, HeaterRules.step(0, 0, false, true, FE, FUEL).heat());
    }

    @Test
    void powerSuperheatsAndTheFuelWaits() {
        HeaterRules.Tick tick = HeaterRules.step(300, 100, true, true, FE, FUEL);
        assertEquals(HeatLevel.SEETHING, tick.heat());
        assertEquals(60, tick.energy());
        assertEquals(300, tick.fuelTicks(), "fuel burned while power superheated");
        assertFalse(tick.tookFuel());
        assertEquals(HeatLevel.KINDLED, HeaterRules.step(300, FE - 1, true, true, FE, FUEL).heat(), "falls back to its fuel when power runs short");
    }

    /** One Solar Panel gives 10 FE a tick for 40: kept, it added up to one superheated tick in four, and the Heater flickered. */
    @Test
    void tooLittlePowerNeverSuperheatsAndIsUsedUp() {
        int energy = 0;
        for (int tick = 0; tick < 200; tick++) {
            HeaterRules.Tick step = HeaterRules.step(0, energy + 10, false, true, FE, FUEL);
            assertEquals(HeatLevel.NONE, step.heat(), "superheated on a quarter of its power, tick " + tick);
            assertEquals(0, step.energy(), "kept power it cannot use, tick " + tick);
            energy = step.energy();
        }
        assertEquals(HeatLevel.KINDLED, HeaterRules.step(300, 39, true, true, FE, FUEL).heat(), "its fuel still heats it");
        assertEquals(0, HeaterRules.step(300, 39, true, true, FE, FUEL).energy());
    }

    @Test
    void enoughPowerSuperheatsEveryTickAndTheRestIsKept() {
        int energy = 0;
        for (int tick = 0; tick < 200; tick++) {
            HeaterRules.Tick step = HeaterRules.step(0, energy + 50, false, true, FE, FUEL);
            assertEquals(HeatLevel.SEETHING, step.heat(), "tick " + tick);
            energy = step.energy();
        }
        assertEquals(200 * 10, energy, "what is over is kept for later");
        assertEquals(HeatLevel.SEETHING, HeaterRules.step(0, 8000, false, true, FE, FUEL).heat(), "a full buffer given at once superheats");
    }

    @Test
    void shortOfPowerMeansSomeAndNotEnough() {
        assertTrue(HeaterRules.shortOfPower(10, FE));
        assertTrue(HeaterRules.shortOfPower(FE - 1, FE));
        assertFalse(HeaterRules.shortOfPower(0, FE), "a Heater on fuel alone is not short of power");
        assertFalse(HeaterRules.shortOfPower(FE, FE));
    }

    @Test
    void createReadsTheseAsHeatedAndSuperheated() {
        // Create's HeatCondition: HEATED is anything but NONE and SMOULDERING, SUPERHEATED only SEETHING.
        assertTrue(HeatLevel.KINDLED != HeatLevel.NONE && HeatLevel.KINDLED != HeatLevel.SMOULDERING);
        assertTrue(HeatLevel.SEETHING.isAtLeast(HeatLevel.KINDLED));
    }

    @Test
    void aNewPieceIsTakenOnlyWhenHeatIsAskedFor() {
        HeaterRules.Tick idle = HeaterRules.step(0, 0, true, false, FE, FUEL);
        assertFalse(idle.tookFuel(), "took a piece with nothing above to heat");
        assertEquals(new HeaterRules.Tick(0, 0, false, HeatLevel.NONE), idle);
        assertTrue(HeaterRules.step(0, 0, true, true, FE, FUEL).tookFuel(), "heat is asked for: the piece is taken");
        HeaterRules.Tick burning = HeaterRules.step(300, 0, true, false, FE, FUEL);
        assertEquals(HeatLevel.KINDLED, burning.heat(), "a piece already lit burns out when the Basin is emptied");
        assertEquals(299, burning.fuelTicks());
        assertEquals(HeatLevel.SEETHING, HeaterRules.step(0, 8000, true, false, FE, FUEL).heat(), "power superheats whether or not heat is asked for");
    }

    @Test
    void aFanBlowsThroughTheHeaterOnlyWhenItFacesItTurnsAndItsCurrentReaches() {
        assertTrue(HeaterRules.fanBlowsThrough(2, true, 16f, 20f), "a turning fan facing the Heater two blocks off, with a current of 20");
        assertFalse(HeaterRules.fanBlowsThrough(2, false, 16f, 20f), "a fan facing away");
        assertFalse(HeaterRules.fanBlowsThrough(2, true, 0f, 20f), "a fan that is not turning");
        assertTrue(HeaterRules.fanBlowsThrough(2, true, -16f, 20f), "a fan turning the other way still blows");
        assertTrue(HeaterRules.fanBlowsThrough(21, true, 16f, 20f), "the block that stops the current is one past its length");
        assertFalse(HeaterRules.fanBlowsThrough(22, true, 16f, 20f), "past the current");
        assertFalse(HeaterRules.fanBlowsThrough(0, true, 16f, 20f), "a fan is not its own target");
    }

    @Test
    void anEmptyHandGivesTheWaitingFuelBackAndAnyOtherHandReads() {
        assertTrue(HeaterRules.givesFuelBack(true, 12), "an empty hand, fuel waiting");
        assertFalse(HeaterRules.givesFuelBack(true, 0), "an empty hand, nothing waiting: it reads");
        assertFalse(HeaterRules.givesFuelBack(false, 12), "a hand with something in it reads");
    }
}
