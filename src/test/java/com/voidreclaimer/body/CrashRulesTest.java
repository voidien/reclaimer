package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrashRulesTest {
    private static final double SAFE = 5.0;

    @Test
    void underTheSafeSpeedNothingHappens() {
        assertEquals(0.0, CrashRules.healthShare(5.0, 30.0, SAFE, 1.0));
        assertEquals(-1.0, CrashRules.hardness(5.0, 40.0, SAFE));
        assertEquals(0, CrashRules.blocks(5.0, 40.0, SAFE, 32));
    }

    @Test
    void speedForIsTheSpeedWhoseHitIsThatHard() {
        for (double mass : new double[] {10.0, 40.0, 900.0}) {
            for (double hardness : new double[] {0.3, 1.0, 1.75, 5.0}) {
                assertEquals(hardness, CrashRules.hardness(CrashRules.speedFor(hardness, mass, SAFE), mass, SAFE), 1e-9, mass + " " + hardness);
            }
        }
        assertEquals(SAFE, CrashRules.speedFor(0.0, 40.0, SAFE), 1e-9);
    }

    @Test
    void aHeadOnHitAtTopSpeedCanDestroyABody() {
        assertEquals(1.0, CrashRules.healthShare(30.0, 30.0, SAFE, 1.0), 1e-9, "a big body");
        assertEquals(1.0, CrashRules.healthShare(10.0, 10.0, SAFE, 1.0), 1e-9, "a Drone");
        assertEquals(0.5, CrashRules.healthShare(10.0, 10.0, SAFE, 0.5), 1e-9, "the config can soften it");
    }

    @Test
    void itGrowsWithTheSquareOfTheSpeedOverTheSafeOne() {
        assertEquals(0.25, CrashRules.healthShare(17.5, 30.0, SAFE, 1.0), 1e-9);
        assertTrue(CrashRules.healthShare(40.0, 30.0, SAFE, 1.0) > 1.0, "past top speed");
    }

    @Test
    void aBodyWithNoSpeedToSpeakOfIsNotMadeOfGlass() {
        assertEquals(0.04, CrashRules.healthShare(6.0, 0.0, SAFE, 1.0), 1e-9);
        assertEquals(0.04, CrashRules.healthShare(6.0, 6.0, SAFE, 1.0), 1e-9);
    }

    @Test
    void weakBlocksGoFirstAndAnythingGoesAtHighEnoughSpeed() {
        assertTrue(CrashRules.hardness(10.0, 15.0, SAFE) < 0.5, "a slow body breaks glass at most");
        assertTrue(CrashRules.hardness(30.0, 15.0, SAFE) > 5.0, "a body at top speed breaks an iron block");
        assertTrue(CrashRules.hardness(30.0, 15.0, SAFE) < 50.0, "and not obsidian");
        assertTrue(CrashRules.hardness(100.0, 40.0, SAFE) > 50.0, "anything goes in the end");
    }

    @Test
    void weightCounts() {
        assertTrue(CrashRules.hardness(20.0, 40.0, SAFE) > CrashRules.hardness(20.0, 10.0, SAFE));
        assertTrue(CrashRules.blocks(20.0, 40.0, SAFE, 100) > CrashRules.blocks(20.0, 10.0, SAFE, 100));
    }

    @Test
    void onlySpeedLostAlongTheWayCounts() {
        assertEquals(18.0, CrashRules.speedLost(0, 0, -18, 0, 0, 0), 1e-9, "stopped dead");
        assertEquals(24.0, CrashRules.speedLost(0, 0, -18, 0, 0, 6), 1e-9, "bounced");
        assertEquals(0.0, CrashRules.speedLost(0, 0, -18, 0, 0, -30), 1e-9, "sped up");
        assertEquals(18.0, CrashRules.speedLost(0, 0, -18, 18, 0, 0), 1e-9, "turned square");
        assertEquals(0.0, CrashRules.speedLost(0, 0, 0, 5, 5, 5), 1e-9, "from rest");
    }

    @Test
    void aHitNeverBreaksMoreThanTheLimit() {
        assertEquals(32, CrashRules.blocks(500.0, 40.0, SAFE, 32));
    }

    @Test
    void aShipHitPast150BreaksMoreInStepWithItsSpeed() {
        assertEquals(32, CrashRules.mostForShip(100.0, 32, 150.0), "up to 150, as before");
        assertEquals(32, CrashRules.mostForShip(150.0, 32, 150.0));
        assertEquals(42, CrashRules.mostForShip(200.0, 32, 150.0), "200 breaks a third more");
        assertEquals(85, CrashRules.mostForShip(400.0, 32, 150.0), "a head-on hit closing at 400");
    }
    @Test
    void aShipThatStopsOrBouncesOffABlockHitIt() {
        assertEquals(12.0, CrashRules.stopSpeed(12.0, 0.0), 1e-9, "a dead stop");
        assertEquals(200.0, CrashRules.stopSpeed(200.0, -200.0), 1e-9, "a full bounce counts as the dead stop");
        assertEquals(17.0, CrashRules.stopSpeed(20.0, 3.0), 1e-9, "about zero is a stop");
    }

    @Test
    void aShipThatGoesOnTowardABlockOrNeverClosedHitNothing() {
        assertEquals(0.0, CrashRules.stopSpeed(0.0, -30.0), "thrust away from a pad beside it");
        assertEquals(0.0, CrashRules.stopSpeed(11.0, 5.5), "braking short of a wall");
        assertEquals(0.0, CrashRules.stopSpeed(130.0, 124.8), "dust drag at 4% a tick");
        assertEquals(0.0, CrashRules.stopSpeed(10.0, 14.0), "speeding up toward it");
        assertEquals(0.0, CrashRules.stopSpeed(-10.0, -12.0), "going away all along");
        assertEquals(0.0, CrashRules.stopSpeed(Double.NaN, 0.0), "no speed on record");
        assertEquals(0.0, CrashRules.stopSpeed(10.0, Double.NaN), "no speed now");
    }

    /** The {@code crashed} hint condition: a crash that cost the body something counts for ten seconds, and a body no crash hurt never. */
    @Test
    void aCrashThatHurtCountsForTenSeconds() {
        assertTrue(!CrashRules.hurtRecently(CrashRules.NEVER_HURT, 0L), "a body never hurt, at the very start");
        assertTrue(!CrashRules.hurtRecently(CrashRules.NEVER_HURT, 1_000L), "a body never hurt");
        assertTrue(CrashRules.hurtRecently(1_000L, 1_000L), "the tick of the hit");
        assertTrue(CrashRules.hurtRecently(1_000L, 1_000L + CrashRules.HURT_HINT_TICKS), "the last tick of the window");
        assertTrue(!CrashRules.hurtRecently(1_000L, 1_001L + CrashRules.HURT_HINT_TICKS), "one tick past it");
        assertTrue(!CrashRules.hurtRecently(1_000L, 999L), "a stamp from after now is not recent");
        assertTrue(CrashRules.hurtRecently(0L, 5L), "a hit at tick 0 is a hit");
        assertEquals(200, CrashRules.HURT_HINT_TICKS, "ten seconds");
    }

    @Test
    void aCrashHarmsFromTheSpeedWhoseSpikeIsTheInstantLimit() {
        assertEquals(2.4, CrashRules.hurtsFrom(30.0, 5.0), 1e-9, "30 g is a hit at 2.4 blocks a second");
        assertEquals(4.8, CrashRules.hurtsFrom(60.0, 5.0), 1e-9, "twice the limit, twice the speed");
        assertEquals(5.0, CrashRules.hurtsFrom(0.0, 5.0), 1e-9, "a limit of 0 turns the instant rule off: the safe speed");
        assertEquals(5.0, CrashRules.hurtsFrom(-1.0, 5.0), 1e-9, "below 0 as well");
        assertEquals(0.0, CrashRules.healthShare(2.4, 20.0, CrashRules.hurtsFrom(30.0, 5.0), 1.0), 1e-12, "nothing at the speed itself");
        assertEquals(1.0, CrashRules.healthShare(20.0, 20.0, CrashRules.hurtsFrom(30.0, 5.0), 1.0), 1e-12, "all at top speed");
    }
}
