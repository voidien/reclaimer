package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a body keeps of its speed when it meets the hull of the ship it flies with ({@link ThrusterFlight#withHull}). */
class HullContactTest {
    private static final Vec3 HULL = new Vec3(0.1, 0.0, -0.4);

    @Test
    void whatTheMoveLeftOfItsSpeedFromTheHullComesOnTopOfTheHulls() {
        assertEquals(0.0, HULL.distanceTo(ThrusterFlight.withHull(HULL.add(0.0, 0.0, -0.1), Vec3.ZERO, HULL)), 1.0E-12, "the hull took all it had over it");
        Vec3 kept = ThrusterFlight.withHull(HULL.add(0.05, 0.0, -0.1), new Vec3(0.05, 0.0, 0.0), HULL);
        assertEquals(0.0, HULL.add(0.05, 0.0, 0.0).distanceTo(kept), 1.0E-12, "the way along the wall stays");
    }

    /** No sums over and back on a tick nothing was touched, or a drift would creep on rounding alone. */
    @Test
    void aMoveThatTookNothingLeavesTheSpeedToTheBit() {
        Vec3 before = new Vec3(0.1234567890123, 1.0E-9, -0.4000000001);
        assertSame(before, ThrusterFlight.withHull(before, before.subtract(HULL), HULL));
    }
}
