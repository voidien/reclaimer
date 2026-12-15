package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.marks.ar.ArShape;
import java.util.Map;
import java.util.Random;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

/** The AR renderer's pure parts (the {@code ar-render} PR): frames to world space, a layer's turn and scale, the meshes and the distance cut. */
class ArRenderMathTest {
    private static final double EPS = 1e-6;
    /** Body at 100, 64, 100 facing west (yaw 90); the eyes 1.6 up, looking south (yaw 0) and level. */
    private static final ArSpace.View VIEW = new ArSpace.View(new Vector3d(100, 64, 100), 90, new Vector3d(100, 65.6, 100), 0, 0);
    private static final ArSpace.Vessels NONE = (id, origin, turn) -> false;

    private static ArGroup layer(ArGroup.Frame frame, ArGroup.Anchor anchor, String vessel, double x, double y, double z, double yaw,
            double pitch, double roll, double scale) {
        return new ArGroup(frame, anchor, vessel, x, y, z, yaw, pitch, roll, scale, true, Map.of());
    }

    private static Vector3d world(ArGroup group, ArSpace.View view, ArSpace.Vessels vessels, double x, double y, double z) {
        Matrix4d m = new Matrix4d();
        assertTrue(ArSpace.toWorld(group, view, vessels, m), "the layer is drawn");
        return m.transformPosition(new Vector3d(x, y, z));
    }

    private static void near(double x, double y, double z, Vector3dc got) {
        assertEquals(x, got.x(), EPS, "x of " + got);
        assertEquals(y, got.y(), EPS, "y of " + got);
        assertEquals(z, got.z(), EPS, "z of " + got);
    }

    @Test
    void aWorldLayerIsInWorldCoordinates() {
        ArGroup group = layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 10, 20, 30, 0, 0, 0, 1);
        near(11, 20, 30, world(group, VIEW, NONE, 1, 0, 0));
    }

    @Test
    void aBodyLayerFollowsTheBodysPlaceAndYawNotTheLook() {
        ArGroup group = layer(ArGroup.Frame.PLAYER, ArGroup.Anchor.BODY, null, 0, 0, 0, 0, 0, 0, 1);
        // Two ahead of a body facing west (yaw 90), level with the feet, whatever the head looks at.
        near(98, 64, 100, world(group, VIEW, NONE, 0, 0, 2));
        near(100, 65, 100, world(group, VIEW, NONE, 0, 1, 0));
        ArSpace.View south = new ArSpace.View(new Vector3d(0, 0, 0), 0, new Vector3d(0, 1.6, 0), 0, 0);
        near(0, 0, 2, world(group, south, NONE, 0, 0, 2));
    }

    @Test
    void aHeadLayerTurnsWithTheLook() {
        ArGroup group = layer(ArGroup.Frame.PLAYER, ArGroup.Anchor.HEAD, null, 0, 0, 0, 0, 0, 0, 1);
        near(100, 65.6, 102, world(group, VIEW, NONE, 0, 0, 2));
        ArSpace.View east = new ArSpace.View(new Vector3d(0, 0, 0), 0, new Vector3d(0, 1.6, 0), -90, 0);
        near(2, 1.6, 0, world(group, east, NONE, 0, 0, 2));
        ArSpace.View down = new ArSpace.View(new Vector3d(0, 0, 0), 0, new Vector3d(0, 1.6, 0), 0, 90);
        near(0, -0.4, 0, world(group, down, NONE, 0, 0, 2));
        ArSpace.View up = new ArSpace.View(new Vector3d(0, 0, 0), 0, new Vector3d(0, 1.6, 0), 0, -45);
        near(0, 1.6 + Math.sqrt(2), Math.sqrt(2), world(group, up, NONE, 0, 0, 2));
    }

    @Test
    void aVesselLayerFollowsItsVesselsPoseAndOneNotHereIsNotDrawn() {
        ArSpace.Vessels one = (id, origin, turn) -> {
            if (!id.equals("ship")) {
                return false;
            }
            origin.set(5, 0, 0);
            turn.set(new Quaterniond().rotateY(Math.toRadians(90)));
            return true;
        };
        ArGroup group = layer(ArGroup.Frame.VESSEL, ArGroup.Anchor.BODY, "ship", 0, 0, 1, 0, 0, 0, 1);
        // The vessel's +z turned 90 degrees about up is +x: its block 0, 0, 1 lies one east of its origin.
        near(6, 0, 0, world(group, VIEW, one, 0, 0, 0));
        near(6, 1, 0, world(group, VIEW, one, 0, 1, 0));
        Matrix4d out = new Matrix4d();
        assertFalse(ArSpace.toWorld(layer(ArGroup.Frame.VESSEL, ArGroup.Anchor.BODY, "gone", 0, 0, 0, 0, 0, 0, 1), VIEW, one, out));
        assertFalse(ArSpace.toWorld(layer(ArGroup.Frame.VESSEL, ArGroup.Anchor.BODY, null, 0, 0, 0, 0, 0, 0, 1), VIEW, one, out));
    }

    @Test
    void aLayerTurnsByYawPitchAndRollThenScalesThenMoves() {
        ArSpace.View view = VIEW;
        // Yaw 90 turns its front (+z) west, as the player's yaw does.
        near(-2, 0, 0, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 0, 0, 0, 90, 0, 0, 1), view, NONE, 0, 0, 2));
        // Pitch 90 lifts the nose.
        near(0, 2, 0, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 0, 0, 0, 0, 90, 0, 1), view, NONE, 0, 0, 2));
        // Roll 90 lowers the right side (west, -x, facing south).
        near(0, -1, 0, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 0, 0, 0, 0, 0, 90, 1), view, NONE, -1, 0, 0));
        // Yaw first, then pitch in the turned frame: yaw 90 then pitch 90 still lifts the nose straight up.
        near(0, 2, 0, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 0, 0, 0, 90, 90, 0, 1), view, NONE, 0, 0, 2));
        // Yaw 90 then roll 90: the right wing (now north, -z) goes down.
        near(0, -1, 0, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 0, 0, 0, 90, 0, 90, 1), view, NONE, -1, 0, 0));
        // Scaled about its origin, then moved to its place.
        near(13, 20, 30, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 10, 20, 30, 0, 0, 0, 3), view, NONE, 1, 0, 0));
        near(10, 20, 27, world(layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 10, 20, 30, 90, 0, 0, 3), view, NONE, -1, 0, 0));
    }

    @Test
    void theRendererPlacesALayerWhereTheServersRebindReadsIt() {
        // A layer kept in place across a frame change (display-rebind) is worked out by ArRebind on the server: the renderer must agree.
        Random random = new Random(1215);
        for (int i = 0; i < 2_000; i++) {
            ArSpace.View view = new ArSpace.View(new Vector3d(random.nextGaussian() * 500, random.nextGaussian() * 100, random.nextGaussian() * 500),
                    random.nextDouble() * 720 - 360, new Vector3d(random.nextGaussian() * 500, random.nextGaussian() * 100, random.nextGaussian() * 500),
                    random.nextDouble() * 720 - 360, random.nextDouble() * 180 - 90);
            Quaterniond vesselTurn = new Quaterniond().rotateXYZ(random.nextDouble() * 7, random.nextDouble() * 7, random.nextDouble() * 7);
            Vector3d vesselAt = new Vector3d(random.nextGaussian() * 1000, random.nextGaussian() * 1000, random.nextGaussian() * 1000);
            ArSpace.Vessels vessels = (id, origin, turn) -> {
                origin.set(vesselAt);
                turn.set(vesselTurn);
                return true;
            };
            ArGroup.Frame frame = ArGroup.Frame.values()[random.nextInt(3)];
            ArGroup.Anchor anchor = random.nextBoolean() ? ArGroup.Anchor.HEAD : ArGroup.Anchor.BODY;
            ArGroup group = layer(frame, anchor, "v", random.nextGaussian() * 20, random.nextGaussian() * 20, random.nextGaussian() * 20,
                    random.nextDouble() * 360 - 180, random.nextDouble() * 180 - 90, random.nextDouble() * 360 - 180, 0.1 + random.nextDouble() * 4);
            ArRebind.Pose pose = switch (frame) {
                case WORLD -> ArRebind.Pose.WORLD;
                case PLAYER -> anchor == ArGroup.Anchor.HEAD ? ArRebind.head(view.eye().x(), view.eye().y(), view.eye().z(), view.headYaw(), view.headDown())
                        : ArRebind.body(view.body().x(), view.body().y(), view.body().z(), view.bodyYaw());
                case VESSEL -> new ArRebind.Pose(vesselAt, vesselTurn);
            };
            Vector3d p = new Vector3d(random.nextGaussian() * 5, random.nextGaussian() * 5, random.nextGaussian() * 5);
            Vector3d inFrame = ArRebind.turn(group.yaw(), group.pitch(), group.roll()).transform(new Vector3d(p).mul(group.scale()))
                    .add(group.x(), group.y(), group.z());
            Vector3d expected = ArRebind.toWorld(pose, inFrame.x, inFrame.y, inFrame.z);
            Vector3d got = world(group, view, vessels, p.x, p.y, p.z);
            assertTrue(expected.distance(got) < 1e-6, "case " + i + ": " + group + " drew " + p + " at " + got + ", the server has " + expected);
        }
    }

    @Test
    void eachKindDrawsTheTrianglesItCounts() {
        for (ArShape.Kind kind : new ArShape.Kind[] {ArShape.Kind.BOX, ArShape.Kind.SPHERE, ArShape.Kind.CYLINDER, ArShape.Kind.LINE,
                ArShape.Kind.ARROW}) {
            assertEquals(kind.triangles(), ArMeshes.drawn(kind), kind + " draws what it counts toward cc.arTriangles");
        }
        assertEquals(12, ArMeshes.triangles(ArMeshes.BOX));
        assertEquals(192, ArMeshes.triangles(ArMeshes.SPHERE));
        assertEquals(64, ArMeshes.triangles(ArMeshes.CYLINDER));
        assertEquals(12, ArMeshes.triangles(ArMeshes.CONE));
    }

    @Test
    void everyMeshIsClosedWoundOutwardAndUnitSized() {
        check(ArMeshes.BOX, new Vector3d(), 0.5 * Math.sqrt(3));
        check(ArMeshes.SPHERE, new Vector3d(), 1);
        check(ArMeshes.CYLINDER, new Vector3d(), Math.sqrt(1.25));
        check(ArMeshes.CONE, new Vector3d(0, 0, 0.25), 1);
        // A sphere's corners lie on its surface; a cylinder's rim at radius 1 and its caps at half a block.
        for (int i = 0; i < ArMeshes.SPHERE.length; i += 3) {
            assertEquals(1, new Vector3d(ArMeshes.SPHERE[i], ArMeshes.SPHERE[i + 1], ArMeshes.SPHERE[i + 2]).length(), 1e-5);
        }
        for (int i = 0; i < ArMeshes.CYLINDER.length; i += 3) {
            assertEquals(0.5, Math.abs(ArMeshes.CYLINDER[i + 1]), 1e-6);
        }
        // Shaded lighter facing up.
        float[] shade = ArMeshes.shade(ArMeshes.BOX);
        for (int t = 0; t < shade.length; t++) {
            double ny = ArMeshes.normal(ArMeshes.BOX, t).y;
            assertTrue(ny > 0.5 ? shade[t] == 1f : ny < -0.5 ? shade[t] < 0.7f : shade[t] == 0.8f, "triangle " + t + " shade " + shade[t]);
        }
    }

    private static void check(float[] mesh, Vector3d inside, double farthest) {
        for (int t = 0; t < ArMeshes.triangles(mesh); t++) {
            int i = t * 9;
            Vector3d centroid = new Vector3d((mesh[i] + mesh[i + 3] + mesh[i + 6]) / 3.0, (mesh[i + 1] + mesh[i + 4] + mesh[i + 7]) / 3.0,
                    (mesh[i + 2] + mesh[i + 5] + mesh[i + 8]) / 3.0);
            assertTrue(ArMeshes.normal(mesh, t).dot(centroid.sub(inside)) > 0, "triangle " + t + " faces outward");
        }
        for (int i = 0; i < mesh.length; i += 3) {
            assertTrue(new Vector3d(mesh[i], mesh[i + 1], mesh[i + 2]).length() <= farthest + 1e-5, "corner " + i / 3 + " inside the unit size");
        }
    }

    @Test
    void eachShapeTakesItsPlaceAndSize() {
        Matrix4d m = new Matrix4d();
        assertTrue(ArMeshes.shapeToLayer(new ArShape.Box(1, 2, 3, 2, 4, 6), m));
        near(2, 4, 6, m.transformPosition(new Vector3d(0.5, 0.5, 0.5)));
        near(0, 0, 0, m.transformPosition(new Vector3d(-0.5, -0.5, -0.5)));
        assertTrue(ArMeshes.shapeToLayer(new ArShape.Sphere(1, 2, 3, 4), m));
        near(1, 6, 3, m.transformPosition(new Vector3d(0, 1, 0)));
        assertTrue(ArMeshes.shapeToLayer(new ArShape.Cylinder(1, 2, 3, 2, 10), m));
        near(3, 7, 3, m.transformPosition(new Vector3d(1, 0.5, 0)));
        assertFalse(ArMeshes.shapeToLayer(new ArShape.Text(0, 0, 0, "hi", 1), m), "text is drawn by the font");
    }

    @Test
    void aLineRunsFromItsStartToItsEndAndAnArrowEndsInItsHead() {
        Matrix4d m = new Matrix4d();
        ArShape.Line line = new ArShape.Line(1, 2, 3, 4, 6, 3, 0.5, false);
        assertTrue(ArMeshes.shapeToLayer(line, m));
        near(1, 2, 3, m.transformPosition(new Vector3d(0, 0, -0.5)));
        near(4, 6, 3, m.transformPosition(new Vector3d(0, 0, 0.5)));
        assertEquals(0.5, m.transformDirection(new Vector3d(1, 0, 0)).length(), EPS, "as wide as its width");
        assertEquals(0.5, m.transformDirection(new Vector3d(0, 1, 0)).length(), EPS);
        assertFalse(ArMeshes.headToLayer(line, m), "a line has no head");
        // Straight up, where the world's up cannot be its side.
        assertTrue(ArMeshes.shapeToLayer(new ArShape.Line(0, 0, 0, 0, 5, 0, 0.5, false), m));
        near(0, 5, 0, m.transformPosition(new Vector3d(0, 0, 0.5)));

        ArShape.Line arrow = new ArShape.Line(0, 0, 0, 0, 0, 10, 0.5, true);
        assertTrue(ArMeshes.shapeToLayer(arrow, m));
        near(0, 0, 8, m.transformPosition(new Vector3d(0, 0, 0.5)));
        assertTrue(ArMeshes.headToLayer(arrow, m));
        near(0, 0, 8, m.transformPosition(new Vector3d(0, 0, 0)));
        near(0, 0, 10, m.transformPosition(new Vector3d(0, 0, 1)));
        near(1, 0, 8, m.transformPosition(new Vector3d(1, 0, 0)));
        // A short arrow's head takes at most half of it.
        ArShape.Line stub = new ArShape.Line(0, 0, 0, 0, 0, 1, 0.5, true);
        assertTrue(ArMeshes.headToLayer(stub, m));
        near(0, 0, 0.5, m.transformPosition(new Vector3d(0, 0, 0)));

        assertFalse(ArMeshes.shapeToLayer(new ArShape.Line(1, 1, 1, 1, 1, 1, 0.5, true), m), "a line of no length is drawn as nothing");
        assertFalse(ArMeshes.headToLayer(new ArShape.Line(1, 1, 1, 1, 1, 1, 0.5, true), m));
    }

    @Test
    void aShapeFartherThanTheDistanceIsNotDrawn() {
        Vector3d player = new Vector3d(0, 64, 0);
        assertTrue(ArSpace.within(new Vector3d(512, 64, 0), player, 512));
        assertFalse(ArSpace.within(new Vector3d(512.0005, 64, 0), player, 512));
        assertTrue(ArSpace.within(new Vector3d(300, 64 + 300, 300), player, 520));
        assertFalse(ArSpace.within(new Vector3d(300, 64 + 300, 300), player, 519));
        // A shape's place is its centre (a line's start), through its layer.
        ArGroup group = layer(ArGroup.Frame.WORLD, ArGroup.Anchor.BODY, null, 500, 64, 0, 0, 0, 0, 1);
        Vector3d place = world(group, VIEW, NONE, 0, 0, 0);
        ArSpace.place(new ArShape.Line(20, 0, 0, -500, 0, 0, 1, false), place);
        Matrix4d m = new Matrix4d();
        ArSpace.toWorld(group, VIEW, NONE, m);
        assertFalse(ArSpace.within(m.transformPosition(place), player, 512));
        near(10, 0, 0, ArSpace.place(new ArShape.Box(10, 0, 0, 1, 1, 1), new Vector3d()));
        near(1, 2, 3, ArSpace.place(new ArShape.Text(1, 2, 3, "x", 1), new Vector3d()));
    }
}
