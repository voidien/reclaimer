package com.voidreclaimer.probe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProbeMathTest {
    private static final int ALL = 12;

    @Test
    void itStartsShortAndComesGoodWithManyCoils() {
        assertEquals(250.0, ProbeMath.range(0, 250.0, 500.0));
        assertEquals(6_250.0, ProbeMath.range(ALL, 250.0, 500.0));
        assertTrue(ProbeMath.range(3, 250.0, 500.0) < 2_000.0, "three coils reach a wreck");
    }

    @Test
    void aRangeFitsTheMenusSixteenBitSlot() {
        assertEquals(6_250, ProbeMath.slotRange(ProbeMath.range(ALL, 250.0, 500.0)));
        assertEquals(Short.MAX_VALUE, ProbeMath.slotRange(ProbeMath.range(ALL, 100_000.0, 100_000.0)), "the config's most is held at what a slot carries");
        assertEquals(0, ProbeMath.slotRange(-5.0));
    }

    @Test
    void coilsTakeItFrom30SecondsTo10() {
        assertEquals(30.0, ProbeMath.secondsPerThousand(0, ALL, 30.0, 10.0));
        assertEquals(20.0, ProbeMath.secondsPerThousand(ALL / 2, ALL, 30.0, 10.0));
        assertEquals(10.0, ProbeMath.secondsPerThousand(ALL, ALL, 30.0, 10.0));
    }

    @Test
    void aLongShotTakesLonger() {
        assertEquals(600, ProbeMath.flightTicks(1_000.0, 30.0));
        assertEquals(1, ProbeMath.flightTicks(0.0, 30.0), "never no time at all");
    }

    @Test
    void aLongShotCostsMore() {
        assertEquals(2_000, ProbeMath.shotEnergy(0.0, 2_000, 5_000));
        assertEquals(7_000, ProbeMath.shotEnergy(1_000.0, 2_000, 5_000));
    }

    @Test
    void aCrateTakesTimeToFly() {
        assertEquals(200, com.voidreclaimer.railgun.RailgunMath.flightTicks(1_000.0, 100.0));
        assertEquals(1, com.voidreclaimer.railgun.RailgunMath.flightTicks(0.0, 100.0), "never no time at all");
    }

    @Test
    void aStormKnocksByChanceAndStrength() {
        assertTrue(com.voidreclaimer.railgun.RailgunMath.knocked(0.004, 0.01, 0.5));
        assertTrue(!com.voidreclaimer.railgun.RailgunMath.knocked(0.006, 0.01, 0.5));
        assertTrue(!com.voidreclaimer.railgun.RailgunMath.knocked(0.0, 0.01, 0.0), "no storm, no knock");
    }

    @Test
    void aKnockedCrateDriftsOnItsWay() {
        var from = new net.minecraft.world.phys.Vec3(0.0, 0.0, 0.0);
        var to = new net.minecraft.world.phys.Vec3(0.0, 0.0, 100.0);
        assertEquals(50.0, com.voidreclaimer.railgun.RailgunMath.along(from, to, 0.5).z);
        assertEquals(100.0, com.voidreclaimer.railgun.RailgunMath.along(from, to, 3.0).z, "never past the end");
        var drift = com.voidreclaimer.railgun.RailgunMath.drift(from, to, 0.05, 0.02, true);
        assertEquals(0.05, drift.z, 1.0E-9);
        assertEquals(0.02, Math.abs(drift.x), 1.0E-9);
        assertEquals(-drift.x, com.voidreclaimer.railgun.RailgunMath.drift(from, to, 0.05, 0.02, false).x, 1.0E-9);
    }

    @Test
    void aMapPixelAndAPlaceAreTheSame() {
        assertEquals(100, ProbeMath.chartPixel(0.0, 500.0, 200), "the launcher is in the middle");
        assertEquals(200, ProbeMath.chartPixel(500.0, 500.0, 200));
        assertEquals(0, ProbeMath.chartPixel(-500.0, 500.0, 200));
        assertEquals(250.0, ProbeMath.chartWorld(ProbeMath.chartPixel(250.0, 500.0, 200), 500.0, 200));
    }

    @Test
    void aHeadingReadsAsACompass() {
        assertEquals(0, ProbeMath.compass(0.0, -1.0), "north");
        assertEquals(90, ProbeMath.compass(1.0, 0.0), "east");
        assertEquals(180, ProbeMath.compass(0.0, 1.0), "south");
        assertEquals(270, ProbeMath.compass(-1.0, 0.0), "west");
        assertEquals(30, ProbeMath.elevation(0.5));
    }

    @Test
    void aCapsuleOpensInStages() {
        assertEquals(0, ProbeMath.capsuleStage(60, 60, 3));
        assertEquals(1, ProbeMath.capsuleStage(40, 60, 3));
        assertEquals(3, ProbeMath.capsuleStage(1, 60, 3));
        assertEquals(3, ProbeMath.capsuleStage(0, 0, 3), "a capsule with no time to open is open");
    }

    @Test
    void theEdgeOfTheRangeIsInRange() {
        assertTrue(ProbeMath.inRange(250.0, 250.0));
        assertTrue(!ProbeMath.inRange(250.5, 250.0));
    }
}
