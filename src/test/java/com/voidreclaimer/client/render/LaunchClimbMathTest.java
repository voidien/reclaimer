package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The climb's path: from the muzzle, along the way to the sun, speeding up, fading in and out, and gone after its trail. */
class LaunchClimbMathTest {
    @Test
    void startsAtTheMuzzleAndEndsTheWholeClimbAway() {
        assertEquals(0f, LaunchClimbMath.distance(0f), 1.0E-6f);
        assertEquals(LaunchClimbMath.CLIMB_BLOCKS, LaunchClimbMath.distance(LaunchClimbMath.CLIMB_TICKS), 1.0E-3f);
        assertEquals(LaunchClimbMath.CLIMB_BLOCKS, LaunchClimbMath.distance(LaunchClimbMath.CLIMB_TICKS * 3f), 1.0E-3f);
        assertEquals(0f, LaunchClimbMath.distance(-5f), 1.0E-6f);
    }

    @Test
    void leavesMovingAndSpeedsUp() {
        float first = LaunchClimbMath.distance(1f);
        assertTrue(first > 0.1f, "a Mass Driver fires it: it moves on the first tick, " + first);
        float previousStep = first;
        for (int tick = 2; tick <= LaunchClimbMath.CLIMB_TICKS; tick++) {
            float step = LaunchClimbMath.distance(tick) - LaunchClimbMath.distance(tick - 1);
            assertTrue(step > previousStep, "faster at tick " + tick);
            previousStep = step;
        }
    }

    @Test
    void climbsAlongTheWayToTheSun() {
        double[] at = new double[3];
        double[] dir = {0.2, 0.9, -0.1};
        double length = Math.sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]);
        float age = 40f;
        LaunchClimbMath.position(10.5, 64.5, -3.5, dir[0] / length, dir[1] / length, dir[2] / length, age, at);
        double dx = at[0] - 10.5, dy = at[1] - 64.5, dz = at[2] + 3.5;
        assertEquals(LaunchClimbMath.distance(age), Math.sqrt(dx * dx + dy * dy + dz * dz), 1.0E-3);
        assertEquals(dir[1] / length, dy / LaunchClimbMath.distance(age), 1.0E-4, "along the direction given");
        assertTrue(dy > 0);
    }

    @Test
    void fadesInAtTheMuzzleAndOutAtTheEnd() {
        assertEquals(0f, LaunchClimbMath.alpha(-1f));
        assertEquals(0f, LaunchClimbMath.alpha(0f), 1.0E-6f);
        assertEquals(1f, LaunchClimbMath.alpha(LaunchClimbMath.CLIMB_TICKS * 0.4f), 1.0E-6f);
        float late = LaunchClimbMath.alpha(LaunchClimbMath.CLIMB_TICKS * 0.8f);
        assertTrue(late > 0f && late < 1f, "fading near the end, " + late);
        assertEquals(0f, LaunchClimbMath.alpha(LaunchClimbMath.CLIMB_TICKS), 1.0E-6f);
        assertEquals(0f, LaunchClimbMath.alpha(LaunchClimbMath.CLIMB_TICKS + 1f));
    }

    @Test
    void growsAsItClimbsAndATrussIsBigger() {
        assertTrue(LaunchClimbMath.size(false, 60f) > LaunchClimbMath.size(false, 10f));
        assertTrue(LaunchClimbMath.size(true, 10f) > LaunchClimbMath.size(false, 10f));
    }

    @Test
    void goneOnceItsTrailHasPassed() {
        assertTrue(LaunchClimbMath.alive(0f));
        assertTrue(LaunchClimbMath.alive(LaunchClimbMath.CLIMB_TICKS + 1f));
        assertFalse(LaunchClimbMath.alive(LaunchClimbMath.CLIMB_TICKS + LaunchClimbMath.TRAIL * LaunchClimbMath.TRAIL_GAP + 0.5f));
    }
}
