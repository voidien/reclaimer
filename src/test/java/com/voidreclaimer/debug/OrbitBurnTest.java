package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The burn's sums ({@link OrbitBurn#wanted}, {@link OrbitBurn#capped}), and a burn from rest flown step by step as the ship layer runs it. */
class OrbitBurnTest {
    /** A small black hole of mass 1: edge 8, pull 1. */
    private static final double GM = OrbitMath.strength(8);
    private static final double REACH = OrbitMath.REACH * 8;
    /** Two physics steps a tick. */
    private static final double STEP = 0.025;

    @Test
    void fromRestItWantsTheCirclesSpeedAlongTheCircle() {
        Vec3 want = OrbitBurn.wanted(Vec3.ZERO, GM, new Vec3(64, 0, 0), Vec3.ZERO);
        assertEquals(OrbitMath.circularSpeed(GM, 64), want.length(), 1e-9);
        assertEquals(0, want.x, 1e-9, "the change has no part in or out");
        assertTrue(want.z > 0, "anticlockwise seen from above, as the scenes' decks go: " + want);
    }

    @Test
    void onTheCircleItWantsNothing() {
        Vec3 at = new Vec3(0, 5, 64);
        Vec3 on = new Vec3(-OrbitMath.circularSpeed(GM, 64), 0, 0);
        assertEquals(0, OrbitBurn.wanted(new Vec3(0, 5, 0), GM, at, on).length(), 1e-9);
    }

    @Test
    void straightOverTheMiddleItWantsNothing() {
        assertEquals(Vec3.ZERO, OrbitBurn.wanted(Vec3.ZERO, GM, new Vec3(0, 64, 0), new Vec3(1, 0, 0)));
    }

    @Test
    void aStepIsCappedAndASmallChangeIsWhole() {
        Vec3 big = OrbitBurn.capped(new Vec3(30, 0, 40), 12, STEP);
        assertEquals(12 * STEP, big.length(), 1e-9);
        assertEquals(0.6, big.x / big.length(), 1e-9, "cut along its own line");
        Vec3 small = new Vec3(0.1, 0, 0);
        assertEquals(small, OrbitBurn.capped(small, 12, STEP));
    }

    /**
     * From rest 8 edges out from a small hole, the burn (after the pull, as in the ship layer) reaches its cut-off within 2 seconds,
     * never pushing past the cap, and the orbit it leaves holds its radius within 2% for three laps with no burn.
     */
    @Test
    void fromRestItBurnsIntoAnOrbitThatHolds() {
        Vec3 at = new Vec3(64, 0, 0);
        Vec3 v = Vec3.ZERO;
        double burned = 0;
        while (true) {
            v = v.add(OrbitMath.pull(Vec3.ZERO, at, GM, REACH, STEP));
            Vec3 want = OrbitBurn.wanted(Vec3.ZERO, GM, at, v);
            if (want.length() < OrbitBurn.CUT_OFF) {
                break;
            }
            Vec3 change = OrbitBurn.capped(want, OrbitBurn.CAP, STEP);
            assertTrue(change.length() <= OrbitBurn.CAP * STEP + 1e-12, "pushed past the cap: " + change.length() / STEP);
            v = v.add(change);
            at = at.add(v.scale(STEP));
            burned += STEP;
            assertTrue(burned < 2, "still burning after 2 s at " + at + " going " + v);
        }
        double radius = at.length();
        assertTrue(radius > 60 && radius < 64, "it fell too far while burning: " + radius);
        double lap = 2 * Math.PI * radius / OrbitMath.circularSpeed(GM, radius);
        double least = radius, most = radius;
        for (double t = 0; t < 3 * lap; t += STEP) {
            v = v.add(OrbitMath.pull(Vec3.ZERO, at, GM, REACH, STEP));
            at = at.add(v.scale(STEP));
            least = Math.min(least, at.length());
            most = Math.max(most, at.length());
        }
        assertTrue(least > 0.98 * radius && most < 1.02 * radius,
                "the orbit did not hold for three laps: " + least + " to " + most + " round " + radius);
    }
}
