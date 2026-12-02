package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FlightAttitudeTest {
    private static final double CLOSE = 1.0e-4;

    private static void near(Vec3 expected, Vec3 actual, String what) {
        assertTrue(expected.distanceTo(actual) < CLOSE, what + ": " + actual + ", not " + expected);
    }

    @Test
    void unrolledItIsVanillasView() {
        Random random = new Random(7);
        for (int i = 0; i < 200; i++) {
            float yaw = random.nextFloat() * 720f - 360f;
            float pitch = random.nextFloat() * 180f - 90f;
            FlightInput all = FlightInput.of(true, false, false, true, true, false);
            Vec3 vanilla = FlightPhysics.thrustDirection(pitch, yaw, all);
            // Vanilla's sines come from a table, good to about 1e-4.
            assertTrue(vanilla.distanceTo(FlightAttitude.level(yaw, pitch).basis().along(all.forwardAxis(), all.strafeAxis(), all.verticalAxis())) < 2.0e-3,
                    "at yaw " + yaw + " and pitch " + pitch);
        }
    }

    @Test
    void itsAxesAreAtRightAngles() {
        FlightAttitude.Basis b = new FlightAttitude(37f, -21f, 64f).basis();
        assertEquals(0.0, b.forward().dot(b.up()), 1e-9);
        assertEquals(0.0, b.forward().dot(b.right()), 1e-9);
        near(b.forward().cross(b.up()), b.right(), "the right is the look across the up");
    }

    @Test
    void rollingRightTipsTheUpToTheRight() {
        // Looking south, the right is west (-X).
        FlightAttitude.Basis b = new FlightAttitude(0f, 0f, 90f).basis();
        near(new Vec3(0, 0, 1), b.forward(), "the look");
        near(new Vec3(-1, 0, 0), b.up(), "the top of the screen");
        near(new Vec3(0, -1, 0), b.right(), "the right of the screen");
        near(b.forward(), new FlightAttitude(0f, 0f, 0f).roll(90).basis().forward(), "a roll moved the look");
    }

    @Test
    void itComesBackFromItsAxes() {
        Random random = new Random(11);
        for (int i = 0; i < 200; i++) {
            FlightAttitude a = new FlightAttitude(random.nextFloat() * 360f - 180f, random.nextFloat() * 170f - 85f, random.nextFloat() * 359f - 180f);
            FlightAttitude back = FlightAttitude.of(a.basis(), a.yaw());
            assertEquals(a.yaw(), back.yaw(), 1e-3, a + " came back as " + back);
            assertEquals(a.pitch(), back.pitch(), 1e-3, a + " came back as " + back);
            assertEquals(0.0, FlightAttitude.wrap(a.roll() - back.roll()), 1e-3, a + " came back as " + back);
        }
    }

    @Test
    void levelAndUnrolledTheFreeTurnIsVanillas() {
        FlightAttitude turned = FlightAttitude.level(30f, 0f).turn(25.0, 15.0);
        assertEquals(55f, turned.yaw(), 1e-3);
        assertEquals(15f, turned.pitch(), 1e-3);
        assertEquals(0f, turned.roll(), 1e-3);
    }

    @Test
    void pitchedTheFreeTurnIsAboutTheBodysOwnUp() {
        // Looking down, a turn about the body's own up is no longer one about the world's: it rolls, as in Space Engineers.
        FlightAttitude turned = FlightAttitude.level(0f, 45f).turn(30.0, 0.0);
        assertTrue(Math.abs(turned.roll()) > 1f, "a free turn while looking down kept the view level: " + turned);
        near(FlightAttitude.level(0f, 45f).basis().up(), FlightAttitude.level(0f, 45f).turn(30.0, 0.0).turn(-30.0, 0.0).basis().up(), "a turn back undoes it");
    }

    @Test
    void unrolledTheLevelTurnIsVanillas() {
        FlightAttitude turned = FlightAttitude.level(30f, 10f).turnLevel(25.0, 15.0);
        assertEquals(55f, turned.yaw(), 1e-3);
        assertEquals(25f, turned.pitch(), 1e-3);
        assertEquals(0f, turned.roll(), 1e-3);
        assertEquals(90f, FlightAttitude.level(0f, 80f).turnLevel(0.0, 30.0).pitch(), 1e-3, "it stops at straight down");
    }

    @Test
    void rolledTheLevelTurnGoesTheWayTheScreenShows() {
        // Rolled right a quarter turn, the mouse to the right looks down and the mouse down looks left; the roll stays.
        FlightAttitude right = new FlightAttitude(0f, 0f, 90f).turnLevel(10.0, 0.0);
        assertEquals(0f, right.yaw(), 1e-3);
        assertEquals(10f, right.pitch(), 1e-3);
        assertEquals(90f, right.roll(), 1e-3);
        FlightAttitude down = new FlightAttitude(0f, 0f, 90f).turnLevel(0.0, 10.0);
        assertEquals(-10f, down.yaw(), 1e-3);
        assertEquals(0f, down.pitch(), 1e-3);
        // The look moves toward the screen's right either way: the free turn agrees for a small turn.
        near(new FlightAttitude(0f, 0f, 90f).turn(1.0, 0.0).basis().forward(), new FlightAttitude(0f, 0f, 90f).turnLevel(1.0, 0.0).basis().forward(), "the free turn");
        near(new FlightAttitude(0f, 0f, 90f).turn(0.0, 1.0).basis().forward(), new FlightAttitude(0f, 0f, 90f).turnLevel(0.0, 1.0).basis().forward(), "the free turn");
    }

    @Test
    void rolledTheMouseTurnsTheWayTheScreenShows() {
        // Rolled right a quarter turn, the screen's right is the world's down: the mouse to the right looks down.
        FlightAttitude turned = new FlightAttitude(0f, 0f, 90f).turn(10.0, 0.0);
        assertEquals(0f, turned.yaw(), 1e-3);
        assertEquals(10f, turned.pitch(), 1e-3);
        assertEquals(90f, turned.roll(), 1e-3);
    }

    @Test
    void pitchedAndRolledOnlyTheFreeTurnGoesTheWayTheMouseDoes() {
        // The owner's report of 2026-11-09: looking well down and rolled, the mouse to the right should move the look to the screen's right.
        FlightAttitude at = new FlightAttitude(30f, 70f, 45f);
        FlightAttitude.Basis before = at.basis();
        double free = at.mouseTurn(true, 0.5, 0.0).basis().forward().subtract(before.forward()).normalize().dot(before.right());
        double level = at.mouseTurn(false, 0.5, 0.0).basis().forward().subtract(before.forward()).normalize().dot(before.right());
        assertTrue(free > 0.9999, "the free turn went " + Math.toDegrees(Math.acos(Math.min(1.0, free))) + " degrees off the screen's right");
        // The level turn yaws about the world's up, which at this pitch moves the look a third as far: about 26 degrees off.
        assertTrue(level < 0.95, "the level turn went the mouse's way after all: " + level);
    }

    @Test
    void pitchingPastStraightUpGoesOverTheTop() {
        FlightAttitude start = FlightAttitude.level(0f, -80f);
        FlightAttitude over = start.turn(0.0, -20.0);
        // 100° up from south is 80° up looking north, upside down.
        assertEquals(-80f, over.pitch(), 1e-3);
        assertEquals(180f, Math.abs(FlightAttitude.wrap(over.yaw())), 1e-3);
        assertEquals(180f, Math.abs(over.roll()), 1e-3);
        near(new Vec3(0, Math.sin(Math.toRadians(80)), -Math.cos(Math.toRadians(80))), over.basis().forward(), "the look");
        // Its top turned on with the look, 190° round from south: north, and a little down.
        near(new Vec3(0, -Math.cos(Math.toRadians(80)), -Math.sin(Math.toRadians(80))), over.basis().up(), "the up");
    }

    @Test
    void aLoopComesBackLevel() {
        FlightAttitude a = FlightAttitude.level(45f, 0f);
        for (int i = 0; i < 36; i++) {
            a = a.turn(0.0, -10.0);
        }
        assertEquals(0.0, FlightAttitude.wrap(a.yaw() - 45f), 1e-2, "after a loop " + a);
        assertEquals(0f, a.pitch(), 1e-2, "after a loop " + a);
        assertEquals(0f, a.roll(), 1e-2, "after a loop " + a);
    }

    @Test
    void theYawIsNeverWrapped() {
        FlightAttitude a = FlightAttitude.level(170f, 0f).turn(20.0, 0.0);
        assertEquals(190f, a.yaw(), 1e-3);
    }

    @Test
    void halfWayBetweenTwoTicksIsHalfTheTurn() {
        FlightAttitude.Basis from = FlightAttitude.level(0f, 0f).basis();
        FlightAttitude.Basis to = new FlightAttitude(10f, 0f, 20f).basis();
        FlightAttitude half = FlightAttitude.of(FlightAttitude.between(from, to, 0.5), 0f);
        assertEquals(5f, half.yaw(), 0.2);
        assertEquals(10f, half.roll(), 0.2);
        assertEquals(0f, half.pitch(), 0.2);
    }
    /**
     * The flight camera (client/camera/FlightCamera) rolls by {@code ShipCameraMath.roll} of the body's rolled up: with that roll, vanilla's
     * camera ({@code Camera.setRotation}: rotationYXZ(pi - yaw, -pitch, -roll), the screen's top its (0, 1, 0) and its right (1, 0, 0)) shows
     * the body's up at the top of the screen and its right on the right, so the screen shows the axes the thrust goes along.
     */
    @Test
    void theFlightCameraShowsTheRolledAxes() {
        Random random = new Random(11);
        for (int i = 0; i < 200; i++) {
            float yaw = random.nextFloat() * 720f - 360f;
            float pitch = random.nextFloat() * 170f - 85f;
            float roll = random.nextFloat() * 360f - 180f;
            FlightAttitude.Basis b = new FlightAttitude(yaw, pitch, roll).basis();
            float camera = com.voidreclaimer.ship.ShipCameraMath.roll(new org.joml.Vector3d(b.up().x, b.up().y, b.up().z), yaw, pitch, 0f);
            org.joml.Quaternionf view = new org.joml.Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yaw),
                    -(float) Math.toRadians(pitch), -(float) Math.toRadians(camera));
            org.joml.Vector3f top = view.transform(new org.joml.Vector3f(0, 1, 0));
            org.joml.Vector3f right = view.transform(new org.joml.Vector3f(1, 0, 0));
            String at = "at yaw " + yaw + ", pitch " + pitch + ", roll " + roll + " (camera " + camera + ")";
            near(b.up(), new Vec3(top.x, top.y, top.z), "the screen's top " + at);
            near(b.right(), new Vec3(right.x, right.y, right.z), "the screen's right " + at);
        }
    }
    /** Taking off from a frame, the roll that makes the body's up the frame's up, as near as the look allows. */
    @Test
    void rollTowardBringsTheUpToTheFramesUp() {
        Random random = new Random(13);
        for (int i = 0; i < 200; i++) {
            float yaw = random.nextFloat() * 720f - 360f;
            float pitch = random.nextFloat() * 170f - 85f;
            float roll = random.nextFloat() * 360f - 180f;
            Vec3 up = new FlightAttitude(yaw, pitch, roll).basis().up();
            assertEquals(0.0, FlightAttitude.wrap(FlightAttitude.rollToward(yaw, pitch, up, 0f) - roll), 1e-2, "at roll " + roll);
        }
        // A wall's up, east, seen looking south: rolled right a quarter turn would put the up to the west (the right), so it's a quarter left.
        assertEquals(-90f, FlightAttitude.rollToward(0f, 0f, new Vec3(1, 0, 0), 0f), 1e-3);
        // Looking straight along the up: every roll is as near.
        assertEquals(12f, FlightAttitude.rollToward(0f, -90f, new Vec3(0, 1, 0), 12f), 0f);
    }

    /** A hull pitched 20° bow down under a crew member looking along it tips its look 20° down with it (positive pitch looks down). */
    @Test
    void aHullPitchedUnderALookTipsItWithTheHull() {
        FlightAttitude a = FlightAttitude.level(0f, 0f).turnedBy(new org.joml.Quaterniond().rotateX(Math.toRadians(20)));
        assertEquals(0f, a.yaw(), 1e-3);
        assertEquals(20f, a.pitch(), 1e-3);
    }

    /** Rolled 20° about its length (south), a hull tips a look across it (east) 20° up: the hull's roll turns where the crew looks. */
    @Test
    void aHullRolledUnderALookAcrossItTipsItUpOrDown() {
        FlightAttitude a = FlightAttitude.level(-90f, 0f).turnedBy(new org.joml.Quaterniond().rotateZ(Math.toRadians(20)));
        assertEquals(-90f, a.yaw(), 1e-3);
        assertEquals(-20f, a.pitch(), 1e-3);
    }

    /** A quarter turn about the world's up the way the portal's turn goes (south to east) is a yaw of -90: vanilla's yaw goes south to west. */
    @Test
    void aQuarterTurnAboutTheUpTurnsTheYawBack() {
        FlightAttitude a = FlightAttitude.level(0f, 10f).turnedBy(new org.joml.Quaterniond().rotateY(Math.PI / 2));
        assertEquals(-90f, a.yaw(), 1e-3);
        assertEquals(10f, a.pitch(), 1e-3);
    }

    /** Any turn: the look turned is the turned look, the yaw the one nearest the old, never wrapped; and the turn back brings it back. */
    @Test
    void aTurnedLookIsTheLookTurned() {
        Random random = new Random(17);
        for (int i = 0; i < 300; i++) {
            float yaw = random.nextFloat() * 1440f - 720f;
            float pitch = pitchOf(random, i);
            org.joml.Quaterniond rotation = turnOf(random);
            FlightAttitude a = FlightAttitude.level(yaw, pitch).turnedBy(rotation);
            FlightAttitude.Basis was = FlightAttitude.level(yaw, pitch).basis();
            Vec3 look = was.forward();
            String at = "at yaw " + yaw + ", pitch " + pitch + ", turn " + rotation;
            near(turned(rotation, look), FlightAttitude.level(a.yaw(), a.pitch()).basis().forward(), "the look " + at);
            // The whole view turns, its roll with it, straight down or up too.
            near(turned(rotation, was.up()), a.basis().up(), "the top of the view " + at);
            assertTrue(Math.abs(a.yaw() - yaw) <= 180.001f, "the yaw nearest the old " + at + ": " + a.yaw());
            FlightAttitude back = FlightAttitude.level(a.yaw(), a.pitch()).turnedBy(new org.joml.Quaterniond(rotation).conjugate());
            near(look, FlightAttitude.level(back.yaw(), back.pitch()).basis().forward(), "turned back " + at);
        }
    }

    /**
     * Vanilla's view (no roll) looking straight down, turned about the up the way the portal's turn goes: the screen's top turns with it,
     * so the yaw does (review of tilted-crew-view). Kept as it was, the crew member looking at its feet came out of a level ship's crossing
     * turned the old way. Looking straight up, the top of the screen is behind the way the body faces, and the yaw turns the same.
     */
    @Test
    void aLookStraightDownOrUpTurnsItsYawWithTheTurn() {
        FlightAttitude half = FlightAttitude.level(0f, 90f).levelTurnedBy(new org.joml.Quaterniond().rotateY(Math.PI));
        assertEquals(180f, Math.abs(half.yaw()), 1e-3);
        assertEquals(90f, half.pitch(), 1e-3);
        assertEquals(0f, half.roll(), 0f);
        FlightAttitude quarter = FlightAttitude.level(0f, 90f).levelTurnedBy(new org.joml.Quaterniond().rotateY(Math.PI / 2));
        assertEquals(-90f, quarter.yaw(), 1e-3);
        assertEquals(90f, quarter.pitch(), 1e-3);
        FlightAttitude up = FlightAttitude.level(0f, -90f).levelTurnedBy(new org.joml.Quaterniond().rotateY(Math.PI / 2));
        assertEquals(-90f, up.yaw(), 1e-3);
        assertEquals(-90f, up.pitch(), 1e-3);
        // A flying body keeps its yaw there and takes the turn in its roll, which its client keeps: the same view.
        FlightAttitude flying = FlightAttitude.level(0f, 90f).turnedBy(new org.joml.Quaterniond().rotateY(Math.PI / 2));
        near(quarter.basis().up(), flying.basis().up(), "a flying body's top of the view");
    }

    /**
     * Vanilla's view turned, any look and any turn, straight down and up among them: no roll; the look turned is the turned look and the
     * yaw the one nearest the old, never wrapped; and turned about the up alone, as a level ship's crossing turns its crew, the whole view
     * turns, the top of the screen too, and the yaw by the turn.
     */
    @Test
    void aTurnedLevelLookIsTheLookTurned() {
        Random random = new Random(23);
        for (int i = 0; i < 600; i++) {
            float yaw = random.nextFloat() * 1440f - 720f;
            float pitch = pitchOf(random, i);
            boolean aboutUp = random.nextBoolean();
            double angle = random.nextDouble() * 4.0 * Math.PI - 2.0 * Math.PI;
            org.joml.Quaterniond rotation = aboutUp ? new org.joml.Quaterniond().rotateY(angle) : turnOf(random);
            FlightAttitude a = FlightAttitude.level(yaw, pitch).levelTurnedBy(rotation);
            FlightAttitude.Basis was = FlightAttitude.level(yaw, pitch).basis();
            String at = "at yaw " + yaw + ", pitch " + pitch + ", turn " + rotation;
            assertEquals(0f, a.roll(), 0f, "no roll " + at);
            near(turned(rotation, was.forward()), a.basis().forward(), "the look " + at);
            assertTrue(Math.abs(a.yaw() - yaw) <= 180.001f, "the yaw nearest the old " + at + ": " + a.yaw());
            if (aboutUp) {
                near(turned(rotation, was.up()), a.basis().up(), "the top of the view " + at);
                assertEquals(pitch, a.pitch(), 1e-3, "the pitch " + at);
                assertEquals(0f, FlightAttitude.wrap((float) (a.yaw() - (yaw - Math.toDegrees(angle)))), 1e-2, "the yaw turned by the turn " + at);
            }
        }
    }

    /** Every third pitch straight down or up, where a look has no yaw of its own and vanilla's clamp puts a player who looks at its feet. */
    private static float pitchOf(Random random, int i) {
        return switch (i % 6) {
            case 1 -> 90f;
            case 4 -> -90f;
            default -> random.nextFloat() * 180f - 90f;
        };
    }

    private static org.joml.Quaterniond turnOf(Random random) {
        return new org.joml.Quaterniond().rotateXYZ(random.nextDouble() * 6.3, random.nextDouble() * 6.3, random.nextDouble() * 6.3);
    }

    private static Vec3 turned(org.joml.Quaterniondc rotation, Vec3 direction) {
        org.joml.Vector3d t = rotation.transform(new org.joml.Vector3d(direction.x, direction.y, direction.z));
        return new Vec3(t.x, t.y, t.z);
    }
}
