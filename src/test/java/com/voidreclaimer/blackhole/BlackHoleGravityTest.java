package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.space.OrbitMath;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a black hole pulls a body by each tick (black holes Phase 2), on the starting numbers of a small one: edge 8, reach 20 edges. */
class BlackHoleGravityTest {
    private static final double EPS = 1.0E-9;
    private static final double EDGE = 8.0;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final double REACH = OrbitMath.REACH * EDGE;

    @Test
    void itIsTheOrbitPullOverOneTickInBlocksATick() {
        Vec3 at = new Vec3(40, 3, -20);
        Vec3 expected = OrbitMath.pull(Vec3.ZERO, at, GM, REACH, 1.0 / 20.0).scale(1.0 / 20.0);
        Vec3 pull = BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, at);
        assertEquals(expected.x, pull.x, EPS);
        assertEquals(expected.y, pull.y, EPS);
        assertEquals(expected.z, pull.z, EPS);
    }

    @Test
    void atThePointOfNoReturnItIsAStarterDronesThrust() {
        Vec3 pull = BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, new Vec3(OrbitMath.NO_RETURN * EDGE, 0, 0));
        assertEquals(-OrbitMath.ESCAPE_THRUST / 400.0, pull.x, EPS, "12 blocks a second squared, in blocks a tick each tick");
        assertEquals(0.0, pull.y, EPS);
        assertEquals(0.0, pull.z, EPS);
    }

    @Test
    void noneInsideTheEdgeOrBeyondTheReach() {
        assertEquals(Vec3.ZERO, BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, new Vec3(EDGE - 0.1, 0, 0)));
        assertEquals(Vec3.ZERO, BlackHoleGravity.perTick(Vec3.ZERO, EDGE, GM, REACH, new Vec3(0, 0, REACH + 0.1)));
    }
}
