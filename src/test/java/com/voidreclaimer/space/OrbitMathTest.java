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
}
