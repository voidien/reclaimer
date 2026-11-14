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

    @Test
    void standingOrdersAreCheckedEveryStockTicksAtEachFabricatorsOwnOffset() {
        int hits = 0;
        for (long time = 0; time < 100; time++) {
            hits += FabricatorRules.stockDue(time, 7, 20) ? 1 : 0;
        }
        assertEquals(5, hits, "once in 20 ticks");
        assertTrue(FabricatorRules.stockDue(13, 7, 20), "13 + 7 is a whole 20");
        assertFalse(FabricatorRules.stockDue(14, 7, 20));
        assertTrue(FabricatorRules.stockDue(1, -1, 20), "a negative position (a long's sign bit) still has an offset");
        assertTrue(FabricatorRules.stockDue(5, 3, 1), "every tick when set to 1");
        assertTrue(FabricatorRules.stockDue(5, 3, 0), "a bad interval is read as 1, never divides by zero");
    }

    @Test
    void eachStandingOrderCheckHasItsOwnNumberThatGoesUpByOne() {
        assertEquals(1, FabricatorRules.stockRound(13, 7, 20), "13 + 7 is 20, the first whole interval");
        long previous = FabricatorRules.stockRound(0, 7, 20);
        for (long time = 1; time < 200; time++) {
            long round = FabricatorRules.stockRound(time, 7, 20);
            assertEquals(round, previous + (FabricatorRules.stockDue(time, 7, 20) ? 1 : 0), "it changes exactly at each check, by one, at " + time);
            previous = round;
        }
        assertEquals(8, FabricatorRules.stockRound(5, 3, 0), "a bad interval is read as 1");
        assertEquals(-1, FabricatorRules.stockRound(-1, 0, 20), "before the start rounds down, never up");
    }

    @Test
    void aJobWithNoBodyCostsTheRateForEachUnitOfEnergyRoundedUp() {
        assertEquals(100, FabricatorRules.feCost(1f, 100), "a plain crafting job: one unit");
        assertEquals(800, FabricatorRules.feCost(8f, 100), "an own recipe says its units");
        assertEquals(25, FabricatorRules.feCost(0.25f, 100));
        assertEquals(1, FabricatorRules.feCost(0.001f, 100), "any energy at all costs a point at least");
        assertEquals(300, FabricatorRules.feCost(3f, 100), "a tree of three runs");
    }

    @Test
    void aJobWithNoBodyIsFreeWhenItsEnergyOrTheRateIsNothing() {
        assertEquals(0, FabricatorRules.feCost(0f, 100));
        assertEquals(0, FabricatorRules.feCost(5f, 0), "a rate of 0 turns the charge off");
        assertEquals(0, FabricatorRules.feCost(-3f, 100), "no negative cost");
        assertEquals(0, FabricatorRules.feCost(5f, -1));
        assertEquals(0, FabricatorRules.feCost(Float.NaN, 100));
    }

    @Test
    void theCostOfAHugeJobStopsAtWhatAnIntHolds() {
        assertEquals(Integer.MAX_VALUE, FabricatorRules.feCost(Float.MAX_VALUE, 1_000_000));
        assertEquals(Integer.MAX_VALUE, FabricatorRules.feCost(Float.POSITIVE_INFINITY, 100));
    }
}
