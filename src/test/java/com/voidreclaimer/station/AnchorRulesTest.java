package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class AnchorRulesTest {
    @Test
    void theUpkeepIsTheBaseUpToTheLimitAndMoreByTheShareOver() {
        assertEquals(10, AnchorRules.upkeep(10, 0, 2_000, 4.0));
        assertEquals(10, AnchorRules.upkeep(10, 2_000, 2_000, 4.0));
        assertEquals(30, AnchorRules.upkeep(10, 3_000, 2_000, 4.0));
        assertEquals(50, AnchorRules.upkeep(10, 4_000, 2_000, 4.0));
        assertEquals(10, AnchorRules.upkeep(10, 4_000, 2_000, 0.0));
        assertEquals(0, AnchorRules.upkeep(0, 4_000, 2_000, 4.0));
        assertEquals(11, AnchorRules.upkeep(10, 2_001, 2_000, 4.0), "a share of a unit rounds up");
    }

    @Test
    void anchorsHoldingOneStationShareItsUpkeepToTheUnit() {
        assertEquals(10, AnchorRules.share(10, 1, 0, 7L), "one Anchor pays it all");
        assertEquals(5, AnchorRules.share(10, 2, 0, 7L));
        assertEquals(5, AnchorRules.share(10, 2, 1, 7L));
        assertEquals(0, AnchorRules.share(0, 3, 1, 7L));
        for (int upkeep : new int[] {1, 10, 11, 50}) {
            for (int holders = 1; holders <= 7; holders++) {
                int[] paid = new int[holders];
                for (long tick = -3; tick < -3 + holders; tick++) {
                    int sum = 0;
                    for (int index = 0; index < holders; index++) {
                        int part = AnchorRules.share(upkeep, holders, index, tick);
                        paid[index] += part;
                        sum += part;
                    }
                    assertEquals(upkeep, sum, upkeep + " FE over " + holders + " Anchors at tick " + tick);
                }
                for (int index = 0; index < holders; index++) {
                    assertEquals(upkeep, paid[index], "over as many ticks as Anchors, each has paid one upkeep: " + upkeep + " over " + holders);
                }
            }
        }
        assertEquals(4, AnchorRules.shareShown(10, 3), "shown rounded up");
        assertEquals(10, AnchorRules.shareShown(10, 0));
        assertEquals(0, AnchorRules.shareShown(0, 3));
    }

    @Test
    void aHitCostsByItsEnergySoTwiceAsFastCostsFourTimes() {
        Matrix3d inertia = new Matrix3d().scaling(3.0, 5.0, 7.0);
        double slow = AnchorRules.energy(100.0, new Vector3d(2, 0, 0), new Vector3d(), inertia);
        double fast = AnchorRules.energy(100.0, new Vector3d(4, 0, 0), new Vector3d(), inertia);
        assertEquals(200.0, slow, 1e-9);
        assertEquals(800.0, fast, 1e-9);
        assertEquals(2_000, AnchorRules.cost(slow, 10.0));
        assertEquals(8_000, AnchorRules.cost(fast, 10.0));
        // Turning about its own y: half of 5 times 2 squared.
        assertEquals(10.0, AnchorRules.energy(100.0, new Vector3d(), new Vector3d(0, 2, 0), inertia), 1e-9);
        assertEquals(0, AnchorRules.cost(0.09, 10.0), "under one unit rounds down");
        assertEquals(0.9, AnchorRules.exactCost(0.09, 10.0), 1e-9, "and the part is kept for the next stop");
        assertEquals(2, AnchorRules.whole(0.9 + 0.9 + 0.9));
        assertEquals(0.0, AnchorRules.exactCost(Double.NaN, 10.0), "no number costs nothing");
        assertEquals(Long.MAX_VALUE, AnchorRules.whole(AnchorRules.exactCost(Double.POSITIVE_INFINITY, 10.0)), "energy without end is never free");
        assertEquals(0, AnchorRules.whole(-3.0));
        assertEquals(0, AnchorRules.cost(5.0, 0.0));
    }

    @Test
    void theChestGrowsWithTheStationUpToItsLimit() {
        assertEquals(3, AnchorRules.chestSlots(0, 3, 128, 16), "a station not yet built");
        assertEquals(3, AnchorRules.chestSlots(15, 3, 128, 16));
        assertEquals(4, AnchorRules.chestSlots(16, 3, 128, 16));
        assertEquals(128, AnchorRules.chestSlots(2_000, 3, 128, 16), "full at the block limit");
        assertEquals(128, AnchorRules.chestSlots(Integer.MAX_VALUE, 128, 128, 1), "never over the limit");
        assertEquals(2, AnchorRules.chestSlots(500, 5, 2, 16), "a limit under the start wins");
        assertEquals(1, AnchorRules.chestSlots(-5, 0, 0, 0), "never none");
    }

    @Test
    void whatTheReserveCannotPayIsLeftAsSpeed() {
        assertEquals(0.0, AnchorRules.left(1_000, 1_000));
        assertEquals(0.0, AnchorRules.left(1_000, 5_000));
        assertEquals(0.0, AnchorRules.left(0, 0), "a free stop is a whole stop");
        assertEquals(1.0, AnchorRules.left(1_000, 0));
        assertEquals(Math.sqrt(0.5), AnchorRules.left(1_000, 500), 1e-12);
        // A quarter of the energy left is half the speed.
        assertEquals(0.5, AnchorRules.left(1_000, 750), 1e-12);
    }

    @Test
    void aTimeLeftIsSaidInSecondsThenMinutesThenHours() {
        assertEquals("seconds", AnchorRules.timeUnit(119));
        assertEquals(119, AnchorRules.inUnit(119));
        assertEquals("minutes", AnchorRules.timeUnit(120), "two minutes are said as minutes, as the warning at a quarter of the default reserve is");
        assertEquals(2, AnchorRules.inUnit(120));
        assertEquals(119, AnchorRules.inUnit(7_199), "rounded down: never more time than there is");
        assertEquals("hours", AnchorRules.timeUnit(7_200));
        assertEquals(2, AnchorRules.inUnit(7_200));
        assertEquals(0, AnchorRules.inUnit(0));
    }

    @Test
    void debugAnchorsBlackHoleLineSaysThePullTheBandAndBothTimes() {
        String line = AnchorRules.pullWords("void_reclaimer:medium", 3.256, 120.04, 24.0, "working", 12.71, 10, 52, 120);
        assertEquals("Black hole void_reclaimer:medium pulls the station 3.26 b/s\u00b2, 120.0 blocks out (5.00 r, working band); holding costs 12.7 FE/t"
                + " beyond the upkeep, against this Anchor's share of 10 FE/t; the reserve lasts 52 s with that, 120 s on the upkeep alone", line);
        assertEquals(true, AnchorRules.pullWords("k", 1, 30, 10, "inner", 0, 0, -1, -1).endsWith("the reserve lasts for ever with that, for ever on the upkeep alone"),
                "a reserve nothing drains lasts for ever");
    }

    @Test
    void debugAnchorsShortFallLineSaysTheFallWhatTheCapLeftAndThePlace() {
        assertEquals("Short fall cut 12 ticks ago: falling in at 1.840 b/s toward black hole void_reclaimer:small at 4000 80 -1201, 40.5 blocks out, cut to"
                + " 1.000 b/s (station.anchorShortFallSpeed 1.000); its kept place 0.312 blocks off then, taken where it was",
                AnchorRules.shortFallWords(12, 1.84, 1.0, 1.0, "void_reclaimer:small", 4000.2, 80, -1200.7, 40.49, 0.3124));
        assertEquals("Short fall cut 0 ticks ago: falling in at 2.000 b/s toward black hole k at 0 0 0, 30.0 blocks out, cut to 0.500 b/s"
                + " (station.anchorShortFallSpeed 0.500); no kept place then, one taken where it was",
                AnchorRules.shortFallWords(0, 2, 0.5, 0.5, "k", 0, 0, 0, 30, Double.NaN));
        assertEquals("Short fall: none cut since the level loaded (a stop paid in part lets a station fall toward a black hole at most 0.500 b/s,"
                + " station.anchorShortFallSpeed)", AnchorRules.noShortFallWords(0.5));
    }

    @Test
    void aShortStopsFallTowardABlackHoleIsCappedAndTheRestKept() {
        Vector3d toward = new Vector3d(-1, 0, 0);
        // Falling in at 4 b/s and sliding sideways at 2: the fall is cut to the cap, the slide kept.
        Vector3d capped = AnchorRules.capFall(new Vector3d(-4, 0, 2), toward, 1.0);
        assertEquals(-1.0, capped.x, 1e-12, "the fall toward the black hole is not cut to the cap");
        assertEquals(2.0, capped.z, 1e-12, "the slide across was changed");
        // Slower than the cap, or moving away: as it was.
        assertEquals(new Vector3d(-0.5, 0, 2), AnchorRules.capFall(new Vector3d(-0.5, 0, 2), toward, 1.0));
        assertEquals(new Vector3d(3, 1, 0), AnchorRules.capFall(new Vector3d(3, 1, 0), toward, 1.0));
        // A cap of 0 stops the fall and nothing else; the speed handed in is not changed.
        Vector3d kept = new Vector3d(-2, 0, -2);
        Vector3d stopped = AnchorRules.capFall(kept, new Vector3d(-1, 0, -1).normalize(), 0.0);
        assertEquals(0.0, stopped.length(), 1e-12, "a cap of 0 left a fall");
        assertEquals(new Vector3d(-2, 0, -2), kept, "the speed handed in was changed");
    }
}