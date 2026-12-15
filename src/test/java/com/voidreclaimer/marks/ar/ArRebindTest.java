package com.voidreclaimer.marks.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.display.DisplayChange;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * A layer moved to another frame without a jump ({@link ArRebind}; the {@code display-rebind} PR): world and frame round trips for seeded
 * poses, the yaw, pitch and roll read back from a turn, each keep alone and both, a place or turn the call gives winning, the body and head
 * frames' axes, the options read from a table, and the edit's rules (no keep without a frame change or on a new layer, a vessel not found
 * changing nothing).
 */
class ArRebindTest {
    private static final double CLOSE = 1e-6;
    private static final ArLimits LIMITS = new ArLimits(256, 8_192, 64, 20, 512);

    private static Quaterniond randomTurn(Random random) {
        return ArRebind.turn(random.nextDouble() * 720 - 360, random.nextDouble() * 360 - 180, random.nextDouble() * 720 - 360);
    }

    private static ArRebind.Pose randomPose(Random random) {
        return new ArRebind.Pose(new Vector3d(random.nextDouble() * 2000 - 1000, random.nextDouble() * 300, random.nextDouble() * 2000 - 1000),
                randomTurn(random));
    }

    private static void assertClose(Vector3d expected, Vector3d actual, String what) {
        assertTrue(expected.distance(actual) < CLOSE, what + ": " + expected + " but was " + actual);
    }

    private static void assertSameTurn(Quaterniondc expected, Quaterniondc actual, String what) {
        // q and -q are one turn.
        double dot = Math.abs(expected.x() * actual.x() + expected.y() * actual.y() + expected.z() * actual.z() + expected.w() * actual.w());
        assertTrue(Math.abs(1 - dot) < CLOSE, what + ": " + expected + " but was " + actual);
    }

    /** Where {@code local}, a point in the layer's own space, is in the world: its frame, place, turn and scale, as the renderer reads it. */
    private static Vector3d world(ArGroup group, ArRebind.Pose frame, Vector3d local) {
        Vector3d inFrame = ArRebind.turn(group.yaw(), group.pitch(), group.roll()).transform(new Vector3d(local).mul(group.scale()))
                .add(group.x(), group.y(), group.z());
        return ArRebind.toWorld(frame, inFrame.x, inFrame.y, inFrame.z);
    }

    private static Quaterniond worldTurn(ArGroup group, ArRebind.Pose frame) {
        return new Quaterniond(frame.turn()).mul(ArRebind.turn(group.yaw(), group.pitch(), group.roll()));
    }

    private static ArGroup randomGroup(Random random) {
        return ArGroup.NEW.update(ArGroup.Options.NONE.withPlace(random.nextDouble() * 40 - 20, random.nextDouble() * 40 - 20,
                        random.nextDouble() * 40 - 20).withYaw(random.nextDouble() * 360 - 180).withPitch(random.nextDouble() * 160 - 80)
                .withRoll(random.nextDouble() * 360 - 180).withScale(0.5 + random.nextDouble() * 3));
    }

    @Test
    void aPointGoesIntoAFrameAndBackToTheSamePlace() {
        Random random = new Random(1215);
        for (int i = 0; i < 1000; i++) {
            ArRebind.Pose frame = randomPose(random);
            Vector3d point = new Vector3d(random.nextDouble() * 4000 - 2000, random.nextDouble() * 400 - 200, random.nextDouble() * 4000 - 2000);
            assertClose(point, ArRebind.toWorld(frame, ArRebind.toFrame(frame, point).x, ArRebind.toFrame(frame, point).y,
                    ArRebind.toFrame(frame, point).z), "world to frame to world");
            Vector3d local = new Vector3d(random.nextDouble() * 50, random.nextDouble() * 50, random.nextDouble() * 50);
            Vector3d there = ArRebind.toWorld(frame, local.x, local.y, local.z);
            assertClose(local, ArRebind.toFrame(frame, there), "frame to world to frame");
            assertEquals(local.length(), there.sub(frame.origin()).length(), CLOSE, "a frame's turn stretches nothing");
        }
    }

    @Test
    void theAnglesReadBackFromATurnMakeTheSameTurn() {
        Random random = new Random(51);
        for (int i = 0; i < 2000; i++) {
            Quaterniond turn = randomTurn(random);
            double[] angles = ArRebind.angles(turn);
            assertSameTurn(turn, ArRebind.turn(angles[0], angles[1], angles[2]), "angles " + angles[0] + ", " + angles[1] + ", " + angles[2]);
            assertTrue(angles[0] > -180 && angles[0] <= 180 && angles[1] >= -90 && angles[1] <= 90 && angles[2] > -180 && angles[2] <= 180,
                    "angles in their ranges: " + angles[0] + ", " + angles[1] + ", " + angles[2]);
        }
        double[] plain = ArRebind.angles(ArRebind.turn(30, 20, -10));
        assertEquals(30, plain[0], CLOSE);
        assertEquals(20, plain[1], CLOSE);
        assertEquals(-10, plain[2], CLOSE);
        for (double pitch : new double[] {90, -90}) {
            Quaterniond upright = ArRebind.turn(40, pitch, 25);
            double[] locked = ArRebind.angles(upright);
            assertEquals(pitch, locked[1], CLOSE, "straight up or down keeps its pitch");
            assertEquals(0, locked[2], CLOSE, "straight up or down puts the roll in the yaw");
            assertSameTurn(upright, ArRebind.turn(locked[0], locked[1], locked[2]), "straight up or down");
        }
    }

    @Test
    void theBodyAndHeadFramesTurnAsThePlayerDoes() {
        // A yaw of 90 faces west (-x), as the player's does; a look 90 down faces down.
        assertClose(new Vector3d(-1, 0, 0), ArRebind.body(0, 0, 0, 90).turn().transform(new Vector3d(0, 0, 1)), "the body facing west");
        assertClose(new Vector3d(0, 0, 1), ArRebind.body(5, 6, 7, 0).turn().transform(new Vector3d(0, 0, 1)), "the body facing south");
        assertClose(new Vector3d(0, -1, 0), ArRebind.head(0, 0, 0, 0, 90).turn().transform(new Vector3d(0, 0, 1)), "the look straight down");
        assertClose(new Vector3d(1, 2, 3), ArRebind.toWorld(ArRebind.head(1, 2, 3, 70, -30), 0, 0, 0), "the head frame's middle is the eyes");
        // A layer's pitch is nose up, its roll lowers the right side (+x is the left of a layer facing +z).
        assertClose(new Vector3d(0, 1, 0), ArRebind.turn(0, 90, 0).transform(new Vector3d(0, 0, 1)), "a pitch of 90 faces up");
        assertTrue(ArRebind.turn(0, 0, 30).transform(new Vector3d(-1, 0, 0)).y < 0, "a roll lowers the right side");
    }

    @Test
    void keepWorldLeavesEveryPointOfTheLayerWhereItWas() {
        Random random = new Random(7);
        for (int i = 0; i < 500; i++) {
            ArGroup old = randomGroup(random);
            ArRebind.Pose from = randomPose(random);
            ArRebind.Pose to = randomPose(random);
            ArGroup moved = old.update(ArRebind.rebind(old, from, to, new ArRebind.Keep(true, true), ArGroup.Options.NONE));
            for (Vector3d local : List.of(new Vector3d(), new Vector3d(1, 2, 3), new Vector3d(-4, 0.5, 2))) {
                assertClose(world(old, from, local), world(moved, to, local), "a point of the layer");
            }
            assertSameTurn(worldTurn(old, from), worldTurn(moved, to), "the layer's world turn");
            assertEquals(old.scale(), moved.scale(), "the scale is kept");
        }
    }

    @Test
    void keepPlaceAloneKeepsThePlaceInTheWorldAndTheTurnInTheFrame() {
        Random random = new Random(8);
        for (int i = 0; i < 200; i++) {
            ArGroup old = randomGroup(random);
            ArRebind.Pose from = randomPose(random);
            ArRebind.Pose to = randomPose(random);
            ArGroup moved = old.update(ArRebind.rebind(old, from, to, new ArRebind.Keep(true, false), ArGroup.Options.NONE));
            assertClose(world(old, from, new Vector3d()), world(moved, to, new Vector3d()), "the layer's place in the world");
            assertEquals(List.of(old.yaw(), old.pitch(), old.roll()), List.of(moved.yaw(), moved.pitch(), moved.roll()), "the turn in the frame");
        }
    }

    @Test
    void keepTurnAloneKeepsTheWorldTurnAndThePlaceInTheFrame() {
        Random random = new Random(9);
        for (int i = 0; i < 200; i++) {
            ArGroup old = randomGroup(random);
            ArRebind.Pose from = randomPose(random);
            ArRebind.Pose to = randomPose(random);
            ArGroup moved = old.update(ArRebind.rebind(old, from, to, new ArRebind.Keep(false, true), ArGroup.Options.NONE));
            assertSameTurn(worldTurn(old, from), worldTurn(moved, to), "the layer's world turn");
            assertEquals(List.of(old.x(), old.y(), old.z()), List.of(moved.x(), moved.y(), moved.z()), "the place in the frame");
        }
    }

    @Test
    void aPlaceOrTurnTheCallGivesWinsOverTheKeep() {
        ArGroup old = ArGroup.NEW.update(ArGroup.Options.NONE.withPlace(10, 20, 30).withYaw(45));
        ArRebind.Pose to = ArRebind.body(100, 64, -50, 90);
        ArGroup.Options options = ArRebind.rebind(old, ArRebind.Pose.WORLD, to, new ArRebind.Keep(true, true),
                ArGroup.Options.NONE.withX(2).withYaw(0));
        Vector3d kept = ArRebind.toFrame(to, new Vector3d(10, 20, 30));
        assertEquals(2, options.x());
        assertEquals(kept.y, options.y(), CLOSE);
        assertEquals(kept.z, options.z(), CLOSE);
        assertEquals(0, options.yaw());
        assertEquals(0, options.pitch(), CLOSE);
        assertEquals(0, options.roll(), CLOSE);
    }

    @Test
    void theKeepsAreReadFromTheOptionsTable() {
        assertEquals(ArRebind.Keep.NONE, ArTables.keep(null).value());
        assertEquals(ArRebind.Keep.NONE, ArTables.keep(Map.of("frame", "body")).value());
        assertEquals(new ArRebind.Keep(true, true), ArTables.keep(Map.of("keepWorld", true)).value());
        assertEquals(new ArRebind.Keep(true, false), ArTables.keep(Map.of("keepPlace", true)).value());
        assertEquals(new ArRebind.Keep(false, true), ArTables.keep(Map.of("keepTurn", true)).value());
        assertEquals(new ArRebind.Keep(true, true), ArTables.keep(Map.of("keepWorld", true, "keepPlace", false)).value(), "a true keep wins");
        assertEquals(ArRebind.Keep.NONE, ArTables.keep(Map.of("keepWorld", false)).value());
        assertEquals(ArScene.BAD_GROUP, ArTables.keep(Map.of("keepWorld", 1.0)).why());
        assertEquals(ArScene.BAD_GROUP, ArTables.keep(Map.of("keepPlace", "yes")).why());
    }

    @Test
    void anEditKeepsOnlyAcrossAFrameChangeOfALayerThereAndAVesselNotFoundChangesNothing() {
        String vessel = "c74ed503-57ff-432c-921b-8b5d283e9a22";
        ArRebind.Pose body = ArRebind.body(100, 64, -50, 30);
        ArRebind.Pose head = ArRebind.head(100, 65.62, -50, 10, -20);
        Map<String, ArRebind.Pose> vessels = new HashMap<>();
        ArRebind.Frames frames = group -> switch (group.frame()) {
            case WORLD -> ArRebind.Pose.WORLD;
            case PLAYER -> group.anchor() == ArGroup.Anchor.HEAD ? head : body;
            case VESSEL -> vessels.get(group.vessel());
        };
        ArRebind.Keep both = new ArRebind.Keep(true, true);
        List<DisplayChange> out = new ArrayList<>();
        ArScene scene = new ArScene();
        ArGroup.Options atPoint = ArGroup.Options.NONE.withPlace(110, 70, -40).withYaw(20);
        assertNull(ArEdits.setGroup(scene, 7, "new", ArGroup.Options.NONE.withFrame(ArGroup.Frame.PLAYER).withAnchor(ArGroup.Anchor.BODY),
                both, ArScene.BAD_GROUP, () -> null, frames, LIMITS, out::add));
        ArGroup made = scene.groups().get("new");
        assertEquals(List.of(0.0, 0.0, 0.0, 0.0, 0.0, 0.0), List.of(made.x(), made.y(), made.z(), made.yaw(), made.pitch(), made.roll()),
                "a keep on a layer the call makes keeps nothing");

        assertNull(ArEdits.setGroup(scene, 7, "m", atPoint, both, ArScene.BAD_GROUP, () -> null, frames, LIMITS, out::add));
        assertNull(ArEdits.setGroup(scene, 7, "m", ArGroup.Options.NONE.withFrame(ArGroup.Frame.WORLD), both, ArScene.BAD_GROUP, () -> null,
                frames, LIMITS, out::add));
        assertEquals(110, scene.groups().get("m").x(), "a keep with no frame change keeps nothing");

        assertNull(ArEdits.setGroup(scene, 7, "m", ArGroup.Options.NONE.withFrame(ArGroup.Frame.PLAYER).withAnchor(ArGroup.Anchor.BODY), both,
                ArScene.BAD_GROUP, () -> null, frames, LIMITS, out::add));
        ArGroup onBody = scene.groups().get("m");
        assertClose(new Vector3d(110, 70, -40), ArRebind.toWorld(body, onBody.x(), onBody.y(), onBody.z()), "the layer stayed in the world");
        assertEquals(onBody, ((DisplayChange.Layer) out.getLast()).place(), "the client is sent the new place");

        assertNull(ArEdits.setGroup(scene, 7, "m", ArGroup.Options.NONE.withAnchor(ArGroup.Anchor.HEAD), new ArRebind.Keep(true, false),
                ArScene.BAD_GROUP, () -> null, frames, LIMITS, out::add));
        ArGroup onHead = scene.groups().get("m");
        assertClose(new Vector3d(110, 70, -40), ArRebind.toWorld(head, onHead.x(), onHead.y(), onHead.z()), "body to head is a frame change");

        int sent = out.size();
        ArGroup.Options toVessel = ArGroup.Options.NONE.withFrame(ArGroup.Frame.VESSEL).withVessel(vessel);
        assertEquals(ProgramAr.NO_VESSEL, ArEdits.setGroup(scene, 7, "m", toVessel, both, ArScene.BAD_GROUP, () -> null, frames, LIMITS, out::add));
        assertEquals(onHead, scene.groups().get("m"), "a vessel not found changes nothing");
        assertEquals(sent, out.size(), "a vessel not found sends nothing");
        assertNull(ArEdits.setGroup(scene, 7, "m", toVessel, ArRebind.Keep.NONE, ArScene.BAD_GROUP, () -> null, frames, LIMITS, out::add));
        assertEquals(onHead.x(), scene.groups().get("m").x(), "with no keep the layer's numbers stay as they were, as before");

        ArRebind.Pose ship = new ArRebind.Pose(new Vector3d(90, 60, -60), ArRebind.turn(70, 5, -3));
        vessels.put(vessel, ship);
        assertNull(ArEdits.setGroup(scene, 7, "m", ArGroup.Options.NONE.withFrame(ArGroup.Frame.WORLD), both, ArScene.BAD_GROUP, () -> null,
                frames, LIMITS, out::add));
        ArGroup inWorld = scene.groups().get("m");
        assertClose(ArRebind.toWorld(ship, onHead.x(), onHead.y(), onHead.z()), new Vector3d(inWorld.x(), inWorld.y(), inWorld.z()),
                "from a vessel to the world");
    }
}
