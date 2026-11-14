package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class OrbitMathTest {
    @Test
    void aDroneJustEscapesAtThreeEdgeRadii() {
        double gm = OrbitMath.strength(8);
        assertEquals(6912, gm, 1e-9);
        assertEquals(OrbitMath.ESCAPE_THRUST, gm / (24.0 * 24.0), 1e-9, "the pull at 3 r is not a Drone's thrust");
    }

    @Test
    void aBodyWithTwiceADronesThrustCanGoInToAboutTwoAndATenthEdgeRadii() {
        double gm = OrbitMath.strength(8);
        assertEquals(24, OrbitMath.noReturn(gm, OrbitMath.ESCAPE_THRUST), 1e-9, "a starter Drone's point of no return is 3 r");
        assertEquals(2.121, OrbitMath.noReturn(gm, 2 * OrbitMath.ESCAPE_THRUST) / 8, 1e-3);
        double point = OrbitMath.noReturn(gm, 30);
        assertEquals(30, gm / (point * point), 1e-9, "at the point the pull is as strong as the thrust");
        assertEquals(Double.POSITIVE_INFINITY, OrbitMath.noReturn(gm, 0), "a body with no thrust gets away from nowhere");
    }

    @Test
    void theInnerBandDeepensEvenlyFromItsOuterSideToTheEdge() {
        assertEquals(0.0, OrbitMath.depth(48, 24, 48), 1e-9, "the band's outer side is not in it");
        assertEquals(0.0, OrbitMath.depth(100, 24, 48), 1e-9, "beyond the band is not in it");
        assertEquals(0.5, OrbitMath.depth(36, 24, 48), 1e-9, "halfway in is half as deep");
        assertEquals(0.25, OrbitMath.depth(42, 24, 48), 1e-9);
        assertEquals(1.0, OrbitMath.depth(24, 24, 48), 1e-9, "the edge is as deep as it gets");
        assertEquals(1.0, OrbitMath.depth(3, 24, 48), 1e-9, "inside the edge is as deep as the edge");
        assertEquals(1.0, OrbitMath.depth(20, 24, 24), 1e-9, "a band no wider than the edge is all edge");
        assertEquals(0.0, OrbitMath.depth(30, 24, 24), 1e-9, "and nothing beyond it");
    }

    @Test
    void theCircularSpeedBalancesThePull() {
        double gm = OrbitMath.strength(8);
        double v = OrbitMath.circularSpeed(gm, 60);
        assertEquals(10.733, v, 1e-3);
        assertEquals(v * v / 60, gm / 3600, 1e-9);
    }

    @Test
    void thePullPointsInAndFallsWithTheSquare() {
        Vec3 near = OrbitMath.pull(Vec3.ZERO, new Vec3(10, 0, 0), 1000, 100, 1);
        Vec3 far = OrbitMath.pull(Vec3.ZERO, new Vec3(20, 0, 0), 1000, 100, 1);
        assertEquals(-10, near.x, 1e-9);
        assertEquals(near.x / 4, far.x, 1e-9);
        assertEquals(0, near.y, 1e-12);
    }

    @Test
    void nothingPullsBeyondTheReachOrAtTheCentre() {
        assertEquals(Vec3.ZERO, OrbitMath.pull(Vec3.ZERO, new Vec3(101, 0, 0), 1000, 100, 1));
        assertEquals(Vec3.ZERO, OrbitMath.pull(Vec3.ZERO, Vec3.ZERO, 1000, 100, 1));
    }

    @Test
    void aCircleIsItsOwnSemiMajorAxisAndTakesThirtyFiveSecondsSixtyOut() {
        double gm = OrbitMath.strength(8);
        double a = OrbitMath.semiMajorAxis(gm, 60, OrbitMath.circularSpeed(gm, 60));
        assertEquals(60, a, 1e-9);
        assertEquals(2 * Math.PI * 60 / OrbitMath.circularSpeed(gm, 60), OrbitMath.lapSeconds(gm, a), 1e-9);
        assertEquals(35.12, OrbitMath.lapSeconds(gm, a), 0.01);
    }

    @Test
    void anEllipsesAxisIsHalfItsClosestAndFarthestPasses() {
        double gm = OrbitMath.strength(8);
        double speed = Math.sqrt(gm * (2 / 30.0 - 1 / 45.0));
        assertEquals(45, OrbitMath.semiMajorAxis(gm, 30, speed), 1e-9);
    }

    @Test
    void escapeSpeedOrMoreIsNotBound() {
        double gm = OrbitMath.strength(8);
        double escape = Math.sqrt(2 * gm / 60);
        assertEquals(Double.POSITIVE_INFINITY, OrbitMath.semiMajorAxis(gm, 60, escape));
        assertEquals(Double.POSITIVE_INFINITY, OrbitMath.lapSeconds(gm, OrbitMath.semiMajorAxis(gm, 60, escape * 1.1)));
    }
}
