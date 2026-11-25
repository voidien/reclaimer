package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class EchoRockTest {
    private static final double RANGE = 2048.0;

    /** A strength's farthest is the edge of its band: a cloud there or nearer answers with it, one a hair farther with the next weaker. */
    @Test
    void aStrengthsFarthestIsTheEdgeOfItsBand() {
        for (SensorPulse.Strength strength : new SensorPulse.Strength[] {SensorPulse.Strength.STRONG, SensorPulse.Strength.MODERATE}) {
            double edge = strength.farthest(RANGE);
            assertEquals(strength, SensorPulse.Strength.forDistance(edge - 0.01, RANGE), strength + " just inside its edge");
            assertTrue(SensorPulse.Strength.forDistance(edge + 0.01, RANGE).ordinal() < strength.ordinal(), strength + " just outside is weaker");
        }
        assertEquals(RANGE, SensorPulse.Strength.FAINT.farthest(RANGE), 1e-9);
        assertEquals(0.0, SensorPulse.Strength.NONE.farthest(RANGE), 1e-9);
        for (double d = 1; d < RANGE; d += 37.3) {
            assertTrue(SensorPulse.Strength.forDistance(d, RANGE).farthest(RANGE) >= d, "a cloud " + d + " away is within its strength's farthest");
        }
    }

    /** A rock counts as between only when it is nearer than the farthest the strength allows, and never with no rock or no echo. */
    @Test
    void aRockIsBetweenOnlyWhenNearerThanTheCloudCanBe() {
        assertTrue(EchoRock.between(OptionalDouble.of(100), SensorPulse.Strength.STRONG, RANGE));
        assertFalse(EchoRock.between(OptionalDouble.of(600), SensorPulse.Strength.STRONG, RANGE), "past a strong echo's 512");
        assertTrue(EchoRock.between(OptionalDouble.of(600), SensorPulse.Strength.MODERATE, RANGE));
        assertTrue(EchoRock.between(OptionalDouble.of(2000), SensorPulse.Strength.FAINT, RANGE));
        assertFalse(EchoRock.between(OptionalDouble.of(2100), SensorPulse.Strength.FAINT, RANGE));
        assertFalse(EchoRock.between(OptionalDouble.empty(), SensorPulse.Strength.FAINT, RANGE), "no rock");
        assertFalse(EchoRock.between(OptionalDouble.of(1), SensorPulse.Strength.NONE, RANGE), "an echo of nothing has no mark to dim");
    }

    /** A rock dims the mark but never hides it: the brightness is under full and over nothing. */
    @Test
    void aRockDimsTheMarkButDoesNotHideIt() {
        assertEquals(1f, EchoRock.brightness(false));
        assertTrue(EchoRock.brightness(true) < 1f && EchoRock.brightness(true) > 0.2f);
    }
}
