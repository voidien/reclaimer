package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a body keeps of its speed when it meets the hull of the ship it flies with ({@link ThrusterFlight#keptByHull}). */
class HullContactTest {
    private static final Vec3 AHEAD = new Vec3(0.0, 0.0, -1.0);

    /** What Sable leaves of {@code speed} at a wall square to {@code way}: nothing into it. */
    private static Vec3 stopped(Vec3 speed, Vec3 way) {
        return speed.subtract(way.scale(speed.dot(way)));
    }

    private static void same(Vec3 expected, Vec3 is, String why) {
        assertEquals(0.0, expected.distanceTo(is), 1.0E-9, why + ": " + is);
    }

    @Test
    void aWallThatFliesTheSameWayLeavesItsOwnSpeed() {
        Vec3 ship = AHEAD.scale(0.4);
        same(ship, ThrusterFlight.keptByHull(ship, AHEAD.scale(0.281), AHEAD, 0.4), "at rest in the ship, a touch costs nothing");
        same(ship, ThrusterFlight.keptByHull(AHEAD.scale(0.5), Vec3.ZERO, AHEAD, 0.4), "faster than the ship, the wall takes only what is over its speed");
        same(AHEAD.scale(0.3), ThrusterFlight.keptByHull(AHEAD.scale(0.3), Vec3.ZERO, AHEAD, 0.4), "slower than the ship, a touch never speeds it up");
        Vec3 along = new Vec3(0.1, 0.0, -0.5);
        same(new Vec3(0.1, 0.0, -0.4), ThrusterFlight.keptByHull(along, stopped(along, AHEAD), AHEAD, 0.4), "the way along the wall is left as it was");
    }

    /** A wall leaning 30 degrees, in a ship flying level: at rest in the ship, the touch leaves the ship's speed whole, not only its level part. */
    @Test
    void aLeaningWallLeavesTheShipsSpeedToo() {
        Vec3 way = new Vec3(0.0, 0.5, -Math.sqrt(0.75));
        Vec3 ship = AHEAD.scale(0.4);
        same(ship, ThrusterFlight.keptByHull(ship, stopped(ship, way), way, ship.dot(way)), "the ship's speed");
    }

    @Test
    void aWallThatStandsOrComesAtItStopsIt() {
        Vec3 speed = AHEAD.scale(0.4);
        same(Vec3.ZERO, ThrusterFlight.keptByHull(speed, Vec3.ZERO, AHEAD, 0.0), "it stands still");
        same(Vec3.ZERO, ThrusterFlight.keptByHull(speed, Vec3.ZERO, AHEAD, -0.4), "it comes at the body");
    }
}
