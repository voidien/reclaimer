package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A held body's look about its frame's up: vanilla's on a floor, a round trip along any up, and no flip at the world's vertical. */
class FrameLookTest {
    private static final double CLOSE = 1.0e-5;
    /** Vanilla's {@code directionFromRotation} reads Mth's table of sines, good to about 1e-4. */
    private static final double TABLE = 1.0e-3;

    private static double degreesBetween(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, a.normalize().dot(b.normalize())))));
    }

    @Test
    void onAnUnturnedFloorTheLookIsVanillas() {
        for (float yaw = -180; yaw <= 180; yaw += 30) {
            for (float pitch = -90; pitch <= 90; pitch += 15) {
                Vec3 ours = FrameLook.look(Direction.UP, yaw, pitch);
                Vec3 vanilla = Vec3.directionFromRotation(pitch, yaw);
                assertTrue(ours.distanceTo(vanilla) < TABLE, "yaw " + yaw + " pitch " + pitch + ": " + ours + " against vanilla's " + vanilla);
            }
        }
    }

    @Test
    void anglesComeBackFromTheirLookAlongEveryUp() {
        for (Direction up : Direction.values()) {
            for (float yaw = -170; yaw <= 170; yaw += 20) {
                for (float pitch = -85; pitch <= 85; pitch += 17) {
                    FrameLook.Angles back = FrameLook.fromLook(up, FrameLook.look(up, yaw, pitch), yaw + 5);
                    assertEquals(yaw, back.yaw(), 1.0e-3, up + " yaw");
                    assertEquals(pitch, back.pitch(), 1.0e-3, up + " pitch");
                }
            }
        }
    }

    @Test
    void lookingAlongUpKeepsTheLastYaw() {
        for (Direction up : Direction.values()) {
            Vec3 alongDown = new Vec3(-up.getStepX(), -up.getStepY(), -up.getStepZ());
            FrameLook.Angles angles = FrameLook.fromLook(up, alongDown, 123.0f);
            assertEquals(123.0f, angles.yaw(), up.toString());
            assertEquals(90.0f, angles.pitch(), 1.0e-3, up + ": straight down is pitch 90");
        }
    }

    @Test
    void theYawIsTheOneNearestTheLastNeverWrapped() {
        Vec3 look = FrameLook.look(Direction.UP, -5.0f, 0.0f);
        assertEquals(715.0f, FrameLook.fromLook(Direction.UP, look, 710.0f).yaw(), 1.0e-3);
        assertEquals(-5.0f, FrameLook.fromLook(Direction.UP, look, 10.0f).yaw(), 1.0e-3);
    }

    /** A body leaning off its face's axis (plan step 3.2d) measures its look about its own up; on the axis nothing changes. */
    @Test
    void aLeaningBasisStandsOnItsOwnUpAndIsTheFacesOnTheAxis() {
        for (Direction face : Direction.values()) {
            FrameLook.Basis flat = FrameLook.basis(face);
            assertEquals(flat, FrameLook.basis(face, HoldRule.axis(face)), "on the axis of " + face);
            Vec3 up = flat.up().add(flat.left().scale(0.4)).add(flat.forward().scale(-0.3)).normalize();
            FrameLook.Basis leaning = FrameLook.basis(face, up);
            assertEquals(up, leaning.up());
            assertEquals(0.0, leaning.left().dot(up), CLOSE);
            assertEquals(0.0, leaning.forward().dot(up), CLOSE);
            assertEquals(0.0, leaning.left().dot(leaning.forward()), CLOSE);
            assertTrue(leaning.up().cross(leaning.forward()).distanceTo(leaning.left()) < CLOSE, "right-handed as the face's own");
            assertTrue(degreesBetween(leaning.forward(), flat.forward()) < 25.0, "yaw 0 stays near the face's");
            // A level look lies across the leaning up, and its angles read back.
            Vec3 look = FrameLook.look(leaning, 70.0f, 0.0f);
            assertEquals(0.0, look.dot(up), CLOSE);
            FrameLook.Angles back = FrameLook.fromLook(leaning, FrameLook.look(leaning, 70.0f, -20.0f), 60.0f);
            assertEquals(70.0f, back.yaw(), 1.0e-3);
            assertEquals(-20.0f, back.pitch(), 1.0e-3);
        }
    }

    /**
     * Between two ticks the frame is drawn leaning from the old up to the new (plan step 3.2e): evenly along the least turn, and the look
     * carried to the drawn up starts where it looked a tick ago and ends where it looks now, turning steadily between.
     */
    @Test
    void theViewsTopIsSquareToTheLookAndTurnsWithTheYawStraightUp() {
        for (Direction up : Direction.values()) {
            FrameLook.Basis basis = FrameLook.basis(up);
            assertTrue(FrameLook.viewUp(basis, 40f, 0f).distanceTo(basis.up()) < CLOSE, up + ": a level look's top is the up");
            for (float pitch : new float[] {-90f, -60f, 0f, 35f, 90f}) {
                assertEquals(0.0, FrameLook.viewUp(basis, 70f, pitch).dot(FrameLook.look(basis, 70f, pitch)), CLOSE, up + " pitch " + pitch);
            }
            // Straight up the look is the same at every yaw, and only the top says which way the body faces.
            assertTrue(FrameLook.look(basis, 0f, -90f).distanceTo(FrameLook.look(basis, 90f, -90f)) < CLOSE);
            assertEquals(90.0, degreesBetween(FrameLook.viewUp(basis, 0f, -90f), FrameLook.viewUp(basis, 90f, -90f)), 1.0e-3, up + ": turns with the yaw");
            assertTrue(FrameLook.viewUp(basis, 0f, -90f).distanceTo(FrameLook.look(basis, 0f, 0f).scale(-1.0)) < CLOSE, up + ": the top is behind");
        }
    }

    @Test
    void betweenTicksTheFrameAndItsLookTurnEvenly() {
        Direction face = Direction.UP;
        Vec3 old = new Vec3(0.5, 1.0, 0.1).normalize();
        Vec3 now = new Vec3(0.3, 1.0, 0.4).normalize();
        assertEquals(now, FrameLook.between(null, now, 0.3f), "no old up: the up now");
        assertEquals(now, FrameLook.between(old, now, 1.0f));
        assertTrue(FrameLook.between(old, now, 0.0f).distanceTo(old) < CLOSE);
        FrameLook.Angles before = new FrameLook.Angles(40.0f, -10.0f);
        Vec3 lookedBefore = FrameLook.look(FrameLook.basis(face, old), before.yaw(), before.pitch());
        FrameLook.Angles look = FrameLook.carry(FrameLook.basis(face, old), FrameLook.basis(face, now), before);
        Vec3 looksNow = FrameLook.look(FrameLook.basis(face, now), look.yaw(), look.pitch());
        double whole = degreesBetween(old, now);
        double wholeLook = degreesBetween(lookedBefore, looksNow);
        assertTrue(wholeLook > 5.0, "the look turns enough to show: " + wholeLook);
        double lastTurned = -1.0;
        for (int step = 0; step <= 10; step++) {
            float partial = step / 10.0f;
            Vec3 up = FrameLook.between(old, now, partial);
            assertEquals(whole * partial, degreesBetween(old, up), 1.0e-3, "the up at " + partial);
            FrameLook.Basis drawn = FrameLook.basis(face, up);
            FrameLook.Angles carried = FrameLook.carry(FrameLook.basis(face, now), drawn, look);
            Vec3 looks = FrameLook.look(drawn, carried.yaw(), carried.pitch());
            double turned = degreesBetween(lookedBefore, looks);
            assertTrue(turned > lastTurned && Math.abs(turned - wholeLook * partial) < 0.5, "the look at " + partial + " has turned " + turned + " of " + wholeLook);
            lastTurned = turned;
        }
    }

    /**
     * The plan's lap (step 3.2e): a body walking straight round a ball, its up the way out from the middle, across four faces. Its look
     * is carried each time its up changes, so it keeps looking the way it walks, level, and ends the lap with the yaw it began with.
     */
    @Test
    void aLapOfABallBringsTheLookBack() {
        Vec3 a = new Vec3(1.0, 0.3, 0.2).normalize();
        Vec3 b = a.cross(new Vec3(0.1, 0.2, 1.0)).normalize();
        Direction face = HoldRule.nearestUp(a.x, a.y, a.z);
        Vec3 up = a;
        FrameLook.Angles look = FrameLook.fromLook(FrameLook.basis(face, up), b, 0.0f);
        float began = look.yaw();
        java.util.Set<Direction> faces = new java.util.HashSet<>();
        for (int step = 1; step <= 720; step++) {
            double t = Math.toRadians(step * 0.5);
            Vec3 next = a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
            Vec3 ahead = b.scale(Math.cos(t)).subtract(a.scale(Math.sin(t)));
            look = FrameLook.carry(FrameLook.basis(face, up), FrameLook.basis(face, next), look);
            Direction nextFace = HoldRule.nearestUp(next.x, next.y, next.z);
            if (nextFace != face) {
                // Another face takes it: the look itself stays, and is measured in the new face's basis.
                look = FrameLook.fromLook(FrameLook.basis(nextFace, next), FrameLook.look(FrameLook.basis(face, next), look.yaw(), look.pitch()), look.yaw());
                face = nextFace;
            }
            up = next;
            faces.add(face);
            Vec3 looks = FrameLook.look(FrameLook.basis(face, up), look.yaw(), look.pitch());
            assertTrue(degreesBetween(looks, ahead) < 0.05, "step " + step + " on " + face + ": it looks " + degreesBetween(looks, ahead) + "° off the way it walks");
            assertEquals(0.0f, look.pitch(), 0.05f, "step " + step + ": the look stays level");
        }
        assertEquals(4, faces.size(), "the lap crosses four faces: " + faces);
        assertTrue(Math.abs(FrameLook.wrap(look.yaw() - began)) < 1.0f, "the lap ends " + FrameLook.wrap(look.yaw() - began) + "° of yaw from where it began");
    }

    @Test
    void turningStopsAtItsOwnFloorNotTheWorlds() {
        FrameLook.Angles angles = new FrameLook.Angles(10.0f, 80.0f);
        assertEquals(90.0f, FrameLook.turn(angles, 0.0, 30.0).pitch());
        assertEquals(-90.0f, FrameLook.turn(angles, 0.0, -200.0).pitch());
        assertEquals(400.0f, FrameLook.turn(angles, 390.0, 0.0).yaw(), 1.0e-3);
    }

    /**
     * Standing on a wall (up east), a sweep of the mouse turns the look through the world's straight up. Vanilla's own pitch would stop
     * there, and a yaw read back from the world would flip it; the local angles carry on smoothly, and the world angles set from each look
     * still point where the body looks, so vanilla's raycasts stay right.
     */
    @Test
    void aSweepOnAWallCrossesTheWorldsVerticalWithoutAFlip() {
        Direction up = Direction.EAST;
        FrameLook.Angles local = new FrameLook.Angles(-60.0f, 0.0f);
        float worldYaw = 0.0f;
        Vec3 last = FrameLook.look(up, local.yaw(), local.pitch());
        boolean crossed = false;
        for (int step = 0; step < 120; step++) {
            local = FrameLook.turn(local, 1.0, 0.0);
            Vec3 look = FrameLook.look(up, local.yaw(), local.pitch());
            assertTrue(degreesBetween(last, look) < 1.0 + CLOSE, "step " + step + " jumped " + degreesBetween(last, look) + "°");
            crossed |= look.y > 1.0 - 1.0e-6;
            FrameLook.Angles world = FrameLook.world(look, worldYaw);
            worldYaw = world.yaw();
            Vec3 raycast = Vec3.directionFromRotation(world.pitch(), world.yaw());
            assertTrue(degreesBetween(raycast, look) < 0.1, "step " + step + ": vanilla would look along " + raycast + ", not " + look);
            assertEquals(0.0f, local.pitch(), "the local pitch stays level");
            last = look;
        }
        assertTrue(crossed, "the sweep never reached the world's straight up");
    }

    @Test
    void theEyesMoveFromAboveTheFeetToAlongTheFramesUp() {
        // On a floor nothing moves; on a wall facing east the eyes go 1.62 east and down by as much; on a ceiling they go 3.24 down.
        Vec3 floor = FrameLook.eyeShift(new Vec3(0, 1, 0), 1.62);
        assertEquals(0.0, floor.length(), CLOSE);
        Vec3 wall = FrameLook.eyeShift(new Vec3(1, 0, 0), 1.62);
        assertEquals(1.62, wall.x, CLOSE);
        assertEquals(-1.62, wall.y, CLOSE);
        assertEquals(0.0, wall.z, CLOSE);
        Vec3 ceiling = FrameLook.eyeShift(new Vec3(0, -1, 0), 1.62);
        assertEquals(-3.24, ceiling.y, CLOSE);
        // Feet plus vanilla's eye height plus the shift is the feet plus the eye height along up.
        Vec3 up = new Vec3(0.6, 0.0, 0.8);
        Vec3 eyes = new Vec3(0, 1.62, 0).add(FrameLook.eyeShift(up, 1.62));
        assertEquals(0.0, eyes.subtract(up.scale(1.62)).length(), CLOSE);
    }
}
