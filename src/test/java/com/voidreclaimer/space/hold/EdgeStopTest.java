package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** A sneaking player walked tick by tick, as {@code Holds.walkPlayer} walks one, over floors of the other frame that lean. */
class EdgeStopTest {
    private static final double WIDTH = 0.6;
    private static final double SNEAK = 0.98 * 0.3;
    private static final int LONG = 600;

    /** Five blocks square, its top through the origin, turned by {@code turn}. */
    private static List<BodyBoxes.Box> floor(Quaterniond turn) {
        List<BodyBoxes.Box> floor = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                floor.add(new BodyBoxes.Box("", turn.transform(new Vector3d(x, -0.5, z)), new Vector3d(0.5, 0.5, 0.5), turn));
            }
        }
        return floor;
    }

    private static Quaterniond lean(double degrees) {
        return new Quaterniond().rotateZ(Math.toRadians(degrees));
    }

    private static final class Walker {
        final List<AABB> parts;
        final List<BodyBoxes.Box> more;
        Vec3 feet = new Vec3(0.0, 0.5, 0.0);
        Vec3 speed = Vec3.ZERO;
        Vec3 ground;

        Walker(List<AABB> parts, List<BodyBoxes.Box> more) {
            this.parts = parts;
            this.more = more;
            walk(20, null, 0.0, true);
        }

        /** {@code ticks} ticks with the key held along {@code way}, null for no key. */
        Walker walk(int ticks, Vec3 way, double key, boolean sneaking) {
            Vec3 axis = HoldRule.axis(Direction.UP);
            for (int tick = 0; tick < ticks; tick++) {
                Vec3 stood = ground;
                Vec3 up = stood != null ? stood : axis;
                speed = HeldWalk.step(speed, HeldWalk.wish(way, up, key, 0.0), up, stood != null, 0.6, 0.1, 0.02, 0.08, velocity -> {
                    TurnedSweep.Swept swept = sneaking ? EdgeStop.sweep(Direction.UP, feet, WIDTH, 1.8, parts, more, velocity, 0.6, stood)
                            : TurnedSweep.sweep(axis, feet, WIDTH, 1.8, parts, more, velocity, 0.6, stood, false);
                    feet = feet.add(swept.move());
                    ground = swept.ground();
                    return swept.speed();
                });
            }
            return this;
        }
    }

    private static Vec3 way(double degrees) {
        return new Vec3(Math.cos(Math.toRadians(degrees)), 0.0, Math.sin(Math.toRadians(degrees)));
    }

    @Test
    void aSneakingBodyStopsAtTheUphillAndTheDownhillEdgeOfALeaningFloor() {
        for (double degrees : new double[] {0, 1, 2, 5, 10, 20, 35}) {
            for (int uphill : new int[] {1, -1}) {
                String where = degrees + " degrees, " + (uphill > 0 ? "uphill" : "downhill");
                Walker walker = new Walker(List.of(), floor(lean(degrees)));
                walker.walk(LONG, way(uphill > 0 ? 0 : 180), SNEAK, true);
                assertTrue(walker.ground != null, where + ": it stands, at " + walker.feet);
                // The top's own edge there; its box reaches back over it, within a sneaking step.
                double edge = 2.5 * Math.cos(Math.toRadians(degrees));
                double back = walker.feet.x * uphill - WIDTH / 2.0;
                assertTrue(back < edge && back > edge - 0.1, where + ": it stopped at the edge " + edge + ", its back at " + back);
                Vec3 stopped = walker.feet;
                walker.walk(100, null, 0.0, true);
                assertTrue(walker.feet.distanceTo(stopped) < 0.1, where + ": it stays there with no key, " + walker.feet + " from " + stopped);
                walker.walk(80, way(uphill > 0 ? 0 : 180), 0.98, false);
                assertTrue(walker.feet.y < -3.0, where + ": it walks off once it stops sneaking, at " + walker.feet);
            }
        }
    }

    @Test
    void aSneakingBodyNeverLeavesALeaningFloorWhicheverWayItWalks() {
        // Over 40 degrees a floor's own end faces near the steepest a body stands on, and it can slip off them (known issue ship-meets-walker).
        for (double degrees : new double[] {3, 15, 30, 40}) {
            for (int about = 0; about < 90; about += 30) {
                List<BodyBoxes.Box> floor = floor(lean(degrees).rotateY(Math.toRadians(about)));
                for (int way = 0; way < 360; way += 30) {
                    Walker walker = new Walker(List.of(), floor).walk(LONG, way(way), SNEAK, true);
                    assertTrue(walker.ground != null && walker.feet.length() < 5.0,
                            degrees + " degrees, turned " + about + ", walking " + way + ": at " + walker.feet);
                }
            }
        }
    }

    @Test
    void aSneakingBodyAtAnEdgeStillWalksAlongItAndBack() {
        for (double degrees : new double[] {5, 20, 40}) {
            for (int uphill : new int[] {0, 180}) {
                String where = degrees + " degrees, way " + uphill;
                Walker walker = new Walker(List.of(), floor(lean(degrees))).walk(200, way(uphill), SNEAK, true);
                Vec3 at = walker.feet;
                walker.walk(20, way(uphill == 0 ? 45 : 135), SNEAK, true);
                assertTrue(walker.feet.z - at.z > 0.4, where + ": along the edge it went " + walker.feet.subtract(at));
                at = walker.feet;
                walker.walk(20, way(uphill + 180), SNEAK, true);
                assertTrue(Math.abs(walker.feet.x) < Math.abs(at.x) - 0.4, where + ": back from it it went " + walker.feet.subtract(at));
            }
        }
    }

    @Test
    void aFaceTooSteepToStandOnIsNoFloorPastTheEdge() {
        List<AABB> deck = List.of(new AABB(-2.5, -1.0, -2.5, 2.5, 0.0, 2.5));
        for (double degrees : new double[] {55, 65, 75}) {
            // A rock's face falling away from just past the edge, 0.1 below it.
            Quaterniond turn = lean(-degrees);
            Vector3d middle = turn.transform(new Vector3d(2.0, -0.5, 0.0)).add(2.55, -0.1, 0.0);
            Walker walker = new Walker(deck, List.of(new BodyBoxes.Box("", middle, new Vector3d(2.0, 0.5, 2.0), turn)));
            walker.walk(LONG, way(0), SNEAK, true);
            // On the deck, or with its back on the rock's top corner.
            assertTrue(walker.feet.x > 2.7 && walker.feet.x < 2.86 && walker.feet.y > -0.11, degrees + " degrees: it stops at the deck's edge, at "
                    + walker.feet);
        }
    }

    @Test
    void aSneakingBodyJumpsOffALeaningFloorsEdge() {
        Walker walker = new Walker(List.of(), floor(lean(20))).walk(200, way(0), SNEAK, true);
        double from = walker.feet.y;
        walker.speed = HeldWalk.jump(walker.speed, walker.ground, true, 0.42, way(0), true);
        walker.walk(4, way(0), SNEAK, true);
        assertTrue(walker.feet.y > from + 0.7, "it rose from " + from + " to " + walker.feet.y);
    }
}
