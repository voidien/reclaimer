package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a body keeps of its speed when it meets the hull of the ship it flies with ({@link ThrusterFlight#keptByHull}). */
class HullContactTest {
    private static final Vec3 HULL = new Vec3(0.0, 0.0, -0.4);

    /** The speed kept by a body that wanted {@code wanted} and was left {@code left}. */
    private static Vec3 kept(Vec3 wanted, Vec3 left, Vec3 hull) {
        return ThrusterFlight.keptByHull(wanted, left, wanted.subtract(left), hull);
    }

    private static void same(Vec3 expected, Vec3 is, String why) {
        assertEquals(0.0, expected.distanceTo(is), 1.0E-9, why + ": " + is);
    }

    @Test
    void aWallThatFliesTheSameWayLeavesItsOwnSpeed() {
        same(HULL, kept(HULL, new Vec3(0.0, 0.0, -0.281), HULL), "at rest in the ship, a touch costs nothing");
        same(HULL, kept(new Vec3(0.0, 0.0, -0.5), Vec3.ZERO, HULL), "faster than the ship, the wall takes only what is over its speed");
        same(new Vec3(0.0, 0.0, -0.3), kept(new Vec3(0.0, 0.0, -0.3), Vec3.ZERO, HULL), "slower than the ship, a touch never speeds it up");
        same(new Vec3(0.1, 0.0, -0.4), kept(new Vec3(0.1, 0.0, -0.5), new Vec3(0.1, 0.0, 0.0), HULL), "the way along the wall is left as it was");
    }

    @Test
    void anyOtherContactIsLeftAsItWas() {
        Vec3 wanted = new Vec3(0.0, 0.0, -0.4);
        same(Vec3.ZERO, kept(wanted, Vec3.ZERO, Vec3.ZERO), "a hull that stands still stops it");
        same(Vec3.ZERO, kept(wanted, Vec3.ZERO, new Vec3(0.0, 0.0, 0.4)), "one that comes at it too");
        same(Vec3.ZERO, kept(new Vec3(0.2, 0.0, 0.0), Vec3.ZERO, HULL), "a wall beside it, flying along itself, stops the way into it");
        same(wanted, kept(wanted, wanted, HULL), "no contact, no change");
    }
}
