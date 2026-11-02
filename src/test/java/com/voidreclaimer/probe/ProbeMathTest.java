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
    void theEdgeOfTheRangeIsInRange() {
        assertTrue(ProbeMath.inRange(250.0, 250.0));
        assertTrue(!ProbeMath.inRange(250.5, 250.0));
    }
}
