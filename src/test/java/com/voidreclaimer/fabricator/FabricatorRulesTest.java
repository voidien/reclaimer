package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.fabricator.FabricatorRules.Result;
import org.junit.jupiter.api.Test;

class FabricatorRulesTest {
    @Test
    void aJobQueuesWithARecipeRoomAndEnergy() {
        assertEquals(Result.QUEUED, FabricatorRules.check(true, true, 0, 8, false, false, 10f, 1f));
        assertEquals(Result.QUEUED, FabricatorRules.check(true, true, 7, 8, false, false, 1f, 1f), "the last place in the queue, and exactly the energy");
    }

    @Test
    void thePlayerHearsTheFirstThingThatStopsIt() {
        assertEquals(Result.NOT_A_RECIPE, FabricatorRules.check(false, false, 8, 8, false, true, 0f, 1f));
        assertEquals(Result.LOCKED, FabricatorRules.check(true, false, 8, 8, false, true, 0f, 1f));
        assertEquals(Result.QUEUE_FULL, FabricatorRules.check(true, true, 8, 8, false, true, 0f, 1f));
        assertEquals(Result.LOW_POWER, FabricatorRules.check(true, true, 0, 8, false, false, 0.5f, 1f));
    }

    @Test
    void lowPowerStopsItEvenWithEnergyLeft() {
        assertEquals(Result.LOW_POWER, FabricatorRules.check(true, true, 0, 8, false, true, 5f, 1f), "low power mode lasts until the body recharges");
    }

    @Test
    void creativeNeedsNoEnergy() {
        assertEquals(Result.QUEUED, FabricatorRules.check(true, true, 0, 8, true, true, 0f, 1f));
        assertEquals(Result.QUEUE_FULL, FabricatorRules.check(true, true, 8, 8, true, true, 0f, 1f), "but still a queue");
    }

    @Test
    void workMovesOneTickAtATimeAndStopsAtItsTotal() {
        assertEquals(1, FabricatorRules.advance(0, 40));
        assertEquals(40, FabricatorRules.advance(39, 40));
        assertEquals(40, FabricatorRules.advance(40, 40));
        assertEquals(1, FabricatorRules.advance(-5, 40), "a bad saved progress starts again from nothing");
        assertEquals(1, FabricatorRules.advance(0, 0), "a job always needs a tick");
        assertFalse(FabricatorRules.done(39, 40));
        assertTrue(FabricatorRules.done(40, 40));
    }

    @Test
    void powerMakesWorkFasterAndNeedsATicksWorth() {
        assertEquals(4, FabricatorRules.advance(0, 40, 4));
        assertEquals(40, FabricatorRules.advance(38, 40, 4), "never past the total");
        assertEquals(1, FabricatorRules.advance(0, 40, 0), "a speed of nothing still works a tick");
        assertTrue(FabricatorRules.powered(50, 50));
        assertFalse(FabricatorRules.powered(49, 50), "a part of a tick's worth is no power");
        assertFalse(FabricatorRules.powered(1000, 0), "set to use none, it never runs on power");
    }

    @Test
    void theShareStaysBetweenNothingAndAll() {
        assertEquals(0f, FabricatorRules.share(0, 40));
        assertEquals(0.5f, FabricatorRules.share(20, 40));
        assertEquals(1f, FabricatorRules.share(80, 40));
        assertEquals(1f, FabricatorRules.share(0, 0));
    }
}
