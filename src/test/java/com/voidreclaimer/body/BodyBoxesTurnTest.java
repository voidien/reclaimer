package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.BodyBoxes.Box;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

/** The turned-box backend (held bodies, plan step 3.1): boxes placed and turned by any turn, and which way a move met what it hit. */
class BodyBoxesTurnTest {
    private static final double EPS = 1e-9;
    private static final Vec3 FEET = new Vec3(12.5, 64, -3.25);
    /** A Mech-like body: a tall box over the feet and a shorter one ahead of it. */
    private static final Chassis BODY = new Chassis(TestBigBodies.FREIGHTER.chassis.sizeClass(), "root", List.of(
            new Socket("torso", List.of(), false, Optional.empty(), Vec3.ZERO, "body").withBoxes(new HitBox(new Vec3(0, 1.5, 0), new Vec3(1, 3, 1))),
            new Socket("nose", List.of(), false, Optional.empty(), Vec3.ZERO, "body").withBoxes(new HitBox(new Vec3(0.25, 1, 1.5), new Vec3(0.5, 0.5, 2)))));

    private static void same(Vector3dc expected, Vector3dc actual, String what) {
        assertEquals(0.0, new Vector3d(expected).sub(actual).length(), 1e-9, what + ": " + expected + " against " + actual);
    }

    private static void same(Box expected, Box actual, String what) {
        same(expected.middle(), actual.middle(), what + ", middle");
        same(expected.half(), actual.half(), what + ", half");
        for (Vector3dc axis : List.of(new Vector3d(1, 0, 0), new Vector3d(0, 1, 0), new Vector3d(0, 0, 1))) {
            same(expected.turn().transform(new Vector3d(axis)), actual.turn().transform(new Vector3d(axis)), what + ", axis " + axis);
        }
    }

    private static Quaterniond randomTurn(Random random) {
        return new Quaterniond().rotateXYZ(random.nextDouble() * 7, random.nextDouble() * 7, random.nextDouble() * 7);
    }

    @Test
    void aTurnMadeOfAYawAndAPitchPlacesAsTheyDo() {
        Random random = new Random(3);
        for (int i = 0; i < 50; i++) {
            float yaw = random.nextFloat() * 720f - 360f;
            float pitch = random.nextFloat() * 180f - 90f;
            List<Box> angles = BodyBoxes.place(BODY, id -> true, FEET, yaw, pitch, 2.0);
            List<Box> turned = BodyBoxes.place(BODY, id -> true, FEET, BodyBoxes.turn(yaw, pitch), 2.0);
            for (int b = 0; b < angles.size(); b++) {
                same(angles.get(b), turned.get(b), "box " + b + " at " + yaw + ", " + pitch);
            }
        }
    }

    @Test
    void turningPlacedBoxesIsPlacingThemTurned() {
        Random random = new Random(5);
        for (int i = 0; i < 50; i++) {
            Quaterniond first = randomTurn(random);
            Quaterniond then = randomTurn(random);
            List<Box> turned = BodyBoxes.turn(BodyBoxes.place(BODY, id -> true, FEET, first, 1.5), then, FEET);
            List<Box> placed = BodyBoxes.place(BODY, id -> true, FEET, new Quaterniond(then).mul(first), 1.5);
            for (int b = 0; b < placed.size(); b++) {
                same(placed.get(b), turned.get(b), "box " + b);
            }
        }
    }

    @Test
    void aBodyStoodOnAWallReachesAlongTheWallsUp() {
        // The wall's up is east: a quarter turn clockwise about Z, seen from the south, takes the body's up (+Y) to +X.
        Quaterniond onWall = new Quaterniond().rotationZ(-Math.PI / 2);
        Box torso = BodyBoxes.place(BODY, "torso"::equals, FEET, onWall, 1.0).get(0);
        AABB bounds = torso.bounds();
        assertEquals(3.0, bounds.getXsize(), EPS, "the torso's height lies along east");
        assertEquals(1.0, bounds.getYsize(), EPS);
        same(new Vector3d(FEET.x + 1.5, FEET.y, FEET.z), torso.middle(), "the torso's middle, 1.5 east of the feet");
    }

    /** Solid blocks from corner to corner, both included. */
    private static List<Box> blocks(int x1, int y1, int z1, int x2, int y2, int z2) {
        List<Box> blocks = new ArrayList<>();
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    blocks.add(Box.of(new AABB(x, y, z, x + 1, y + 1, z + 1)));
                }
            }
        }
        return blocks;
    }

    @Test
    void aMoveSaysWhichWayOutOfWhatItMet() {
        Box cube = Box.of(new AABB(-0.5, 1.5, -0.5, 0.5, 2.5, 0.5));
        List<Box> floor = blocks(-3, 0, -3, 3, 0, 3);
        BodyBoxes.Moved fall = BodyBoxes.move(List.of(cube), floor, new Vec3(0.2, -1.0, 0.0));
        assertEquals(1, fall.normals().size(), "one floor met: " + fall.normals());
        same(new Vector3d(0, 1, 0), new Vector3d(fall.normals().get(0).x, fall.normals().get(0).y, fall.normals().get(0).z), "the floor's way out");
        assertTrue(fall.grounded(new Vec3(0, 1, 0), Math.cos(Math.toRadians(45))), "landed on the floor");
        assertFalse(fall.grounded(new Vec3(1, 0, 0), Math.cos(Math.toRadians(45))), "with east as up the floor is a wall");

        // Into a wall to the east: its way out is west.
        List<Box> wall = blocks(2, -3, -3, 2, 6, 3);
        BodyBoxes.Moved slide = BodyBoxes.move(List.of(cube), wall, new Vec3(3.0, 0.0, 0.5));
        assertEquals(1, slide.normals().size(), "one wall met: " + slide.normals());
        assertEquals(-1.0, slide.normals().get(0).x, EPS);
        assertFalse(slide.grounded(new Vec3(0, 1, 0), 0.5), "a wall isn't ground with world up");
        assertTrue(slide.grounded(new Vec3(-1, 0, 0), 0.5), "it is with its own way out as up");

        BodyBoxes.Moved free = BodyBoxes.move(List.of(cube), floor, new Vec3(0, 0.5, 0));
        assertTrue(free.normals().isEmpty() && !free.grounded(new Vec3(0, 1, 0), 0.0), "met nothing");
    }

    @Test
    void aTurnedBodyLandsOnATurnedDeck() {
        // A deck tilted 30 degrees about Z, and a body stood along its up, falling along its down onto it.
        Quaterniond tilt = new Quaterniond().rotationZ(Math.toRadians(30));
        Vec3 up = new Vec3(tilt.transform(new Vector3d(0, 1, 0)).x, tilt.transform(new Vector3d(0, 1, 0)).y, 0);
        Box deck = new Box("", new Vector3d(0, 0, 0), new Vector3d(6, 0.5, 6), tilt);
        List<Box> body = BodyBoxes.turn(BodyBoxes.place(BODY, "torso"::equals, Vec3.ZERO, new Quaterniond(), 1.0), tilt, Vec3.ZERO);
        body = List.of(body.get(0).moved(up.scale(1.5)));
        BodyBoxes.Moved landed = BodyBoxes.move(body, List.of(deck), up.scale(-2.0));
        assertTrue(landed.grounded(up, Math.cos(Math.toRadians(1))), "stood on the deck along its up: " + landed.normals());
        assertFalse(landed.grounded(new Vec3(0, 1, 0), Math.cos(Math.toRadians(20))), "the world's up is 30 degrees off the deck's");
        assertEquals(1.0, landed.move().length(), 1e-6, "it fell the 1.0 between it and the deck");
    }

    /**
     * A body stood along a point field's way leans off the level deck under it, by up to 45 degrees and the switching margin, as the face
     * that holds it is the nearest (held bodies, plan step 3.2c). Its turned box lands on the deck's axis blocks by a corner or an edge,
     * and still stands along its own up, with the margin the sweep will ask (50 degrees).
     */
    @Test
    void aLeaningBodyStandsOnALevelDeck() {
        List<Box> floor = blocks(-4, 0, -4, 4, 0, 4);
        double steepest = Math.cos(Math.toRadians(50));
        for (Vector3d about : List.of(new Vector3d(0, 0, 1), new Vector3d(1, 0, 1).normalize(), new Vector3d(1, 0, -0.3).normalize())) {
            for (double degrees : new double[] {10, 30, 45}) {
                Quaterniond lean = new Quaterniond().rotationAxis(Math.toRadians(degrees), about.x, about.y, about.z);
                Vector3d u = lean.transform(new Vector3d(0, 1, 0));
                Vec3 up = new Vec3(u.x, u.y, u.z);
                Vec3 feet = new Vec3(0.3, 2.5, 0.2);
                Vec3 middle = feet.add(up.scale(0.9));
                Box body = new Box("body", new Vector3d(middle.x, middle.y, middle.z), new Vector3d(0.3, 0.9, 0.3), lean);
                BodyBoxes.Moved landed = BodyBoxes.move(List.of(body), floor, up.scale(-3.0));
                String what = degrees + " degrees about " + about + ": " + landed.normals();
                assertTrue(landed.move().length() < 3.0 - 1e-6, "stopped by the deck, " + what);
                assertTrue(landed.grounded(up, steepest), "stands along its own up, " + what);
                assertFalse(landed.grounded(up.scale(-1), steepest), "not along its down, " + what);
            }
        }
    }
}
