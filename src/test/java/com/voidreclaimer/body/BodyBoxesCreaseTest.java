package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes.Box;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * A body that slides off one face of a wedge back into the other goes along the crease between them (known issue, held-jam-stands,
 * 2026-11-24: it went back and forth between the two faces until its slides ran out, and stood still in the groove).
 */
class BodyBoxesCreaseTest {
    /** Each face 60 degrees from the floor, so the two faces' normals are 120 degrees apart and a slide off one goes into the other. */
    private static final double STEEP = Math.toRadians(60);
    private static final double HALF = 0.25;

    /**
     * A groove along x with its bottom line through the world's middle: two slabs, each turned about x so its top face rises from the
     * line, one toward -z and one toward +z.
     */
    private static List<Box> groove() {
        return List.of(face(STEEP, -1), face(-STEEP, 1));
    }

    private static Box face(double angle, int side) {
        Quaterniond turn = new Quaterniond().rotateX(angle);
        Vector3d up = turn.transform(new Vector3d(0, 1, 0));
        // The top face's middle, one block up the slope from the groove's line, and the slab half a block under it.
        Vector3d onFace = new Vector3d(0, Math.sin(STEEP), side * Math.cos(STEEP));
        Vector3d middle = new Vector3d(onFace).fma(-0.5, up);
        return new Box("", middle, new Vector3d(5.0, 0.5, 1.0), turn);
    }

    private static Box body(double y, double z) {
        return new Box("", new Vector3d(0, y, z), new Vector3d(HALF, HALF, HALF), new Quaterniond());
    }

    /** The way out of a groove face's top. */
    private static Vector3d out(double angle) {
        return new Quaterniond().rotateX(angle).transform(new Vector3d(0, 1, 0));
    }

    /** What a body keeps after the groove goes into neither face: it is going along the crease, not into a wall it slid off. */
    private static void keepsNothingIntoTheFaces(BodyBoxes.Moved moved) {
        for (double angle : new double[] {STEEP, -STEEP}) {
            Vector3d out = out(angle);
            double into = moved.speed().x * out.x + moved.speed().y * out.y + moved.speed().z * out.z;
            assertTrue(into >= -1e-9, "the body kept " + moved.speed() + ", " + (-into) + " into the face out along " + out);
        }
    }

    /** Where a body in the middle of the groove sits on both faces: its two lower edges each on a face. */
    private static double wedged() {
        return HALF + HALF * Math.tan(STEEP);
    }

    @Test
    void aBodyFallingIntoAGrooveGoesOnAlongIt() {
        List<Box> groove = groove();
        Box body = body(wedged() + 0.01, 0.0);
        assertTrue(BodyBoxes.deepest(List.of(body), groove) < 1e-9, "the body starts clear of the groove");
        Vec3 velocity = new Vec3(0.4, -0.3, 0.0);
        Vec3 moved = BodyBoxes.move(List.of(body), groove, velocity).move();
        keepsNothingIntoTheFaces(BodyBoxes.move(List.of(body), groove, velocity));
        assertTrue(moved.x >= 0.8 * velocity.x, "a body that met both faces of a groove went " + moved + " of " + velocity);
        Box after = new Box("", new Vector3d(body.middle()).add(moved.x, moved.y, moved.z), body.half(), body.turn());
        assertTrue(BodyBoxes.deepest(List.of(after), groove) < 1e-4, "the body went into the groove's faces: moved " + moved);
    }

    @Test
    void aBodyComingInAtAnAngleGoesOnAlongTheGroove() {
        List<Box> groove = groove();
        Box body = body(wedged() + 0.05, -0.02);
        assertTrue(BodyBoxes.deepest(List.of(body), groove) < 1e-9, "the body starts clear of the groove");
        Vec3 velocity = new Vec3(0.3, -0.3, -0.1);
        Vec3 moved = BodyBoxes.move(List.of(body), groove, velocity).move();
        keepsNothingIntoTheFaces(BodyBoxes.move(List.of(body), groove, velocity));
        assertTrue(moved.x >= 0.8 * velocity.x, "a body that met one face, then the other, went " + moved + " of " + velocity);
        Box after = new Box("", new Vector3d(body.middle()).add(moved.x, moved.y, moved.z), body.half(), body.turn());
        assertTrue(BodyBoxes.deepest(List.of(after), groove) < 1e-4, "the body went into the groove's faces: moved " + moved);
    }

    @Test
    void aBodyOnTheFloorGoesUpARampThatLeansAway() {
        // Not a crease: the slide off the ramp goes up, away from the floor met before, so it is no groove and the body climbs.
        double ramp = Math.toRadians(30);
        Quaterniond turn = new Quaterniond().rotateZ(ramp);
        Vector3d up = turn.transform(new Vector3d(0, 1, 0));
        Vector3d along = turn.transform(new Vector3d(1, 0, 0));
        // The ramp's top face crosses the floor at x = 1, its lower edge a little under the floor so the body meets the face, not an edge.
        Vector3d lowEdge = new Vector3d(1, 0, 0).fma(-0.2, along);
        Vector3d middle = new Vector3d(lowEdge).fma(1.5, along).fma(-0.5, up);
        Box floor = new Box("", new Vector3d(0, -0.5, 0), new Vector3d(5.0, 0.5, 5.0), new Quaterniond());
        List<Box> blocks = List.of(floor, new Box("", middle, new Vector3d(1.5, 0.5, 5.0), turn));
        Box body = new Box("", new Vector3d(1.0 - HALF - 0.05, HALF + 0.001, 0.0), new Vector3d(HALF, HALF, HALF), new Quaterniond());
        assertTrue(BodyBoxes.deepest(List.of(body), blocks) < 1e-9, "the body starts clear of the floor and the ramp");
        Vec3 moved = BodyBoxes.move(List.of(body), blocks, new Vec3(0.6, -0.05, 0.0)).move();
        assertTrue(moved.x > 0.3 && moved.y > 0.1, "a body on the floor that met a ramp leaning away went " + moved);
    }

    @Test
    void aBodyOnOneFaceAloneStillSlidesDownIt() {
        // Not a crease: one face met, the slide goes down the face as before.
        List<Box> one = List.of(face(STEEP, -1));
        Box body = body(1.65, -0.5);
        assertTrue(BodyBoxes.deepest(List.of(body), one) < 1e-9, "the body starts clear of the face");
        Vec3 moved = BodyBoxes.move(List.of(body), one, new Vec3(0.0, -0.5, 0.0)).move();
        assertTrue(moved.z > 0.05 && moved.y < -0.05, "a body on one steep face slid " + moved);
    }
}
