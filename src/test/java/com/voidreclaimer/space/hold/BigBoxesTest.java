package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BodyBoxes.Box;
import com.voidreclaimer.body.TestBigBodies;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A big body's boxes stood in a frame (plan step 6.1): where they are on each face, how a yaw turns them, and what fits. */
class BigBoxesTest {
    private static final double EPS = 1e-9;
    private static final Vec3 FEET = new Vec3(10, 5, -3);

    /** A hull box over the feet and a nose box 4 ahead of it, each 2 wide, 1 tall and 2 long, their bottoms on the feet's level. */
    private static final Chassis LONG = new Chassis(TestBigBodies.FREIGHTER.chassis.sizeClass(), "root", List.of(
            socket("hull", new HitBox(new Vec3(0, 0.5, 0), new Vec3(2, 1, 2))),
            socket("nose", new HitBox(new Vec3(0, 0.5, 4), new Vec3(2, 1, 2)))));

    private static Socket socket(String id, HitBox... boxes) {
        return new Socket(id, List.of(), false, Optional.empty(), Vec3.ZERO, "body").withBoxes(boxes);
    }

    private static List<Box> stand(Direction face, float yaw) {
        return BigBoxes.stand(LONG, id -> true, FrameLook.basis(face), FEET, yaw, 1.0);
    }

    private static void assertMiddle(double x, double y, double z, Box box) {
        assertEquals(x, box.middle().x(), EPS);
        assertEquals(y, box.middle().y(), EPS);
        assertEquals(z, box.middle().z(), EPS);
    }

    @Test
    void onAFloorItStandsAsItFliesLevel() {
        for (float yaw : new float[] {0f, 37f, -90f, 180f}) {
            List<Box> flown = BodyBoxes.place(LONG, id -> true, FEET, yaw, 0f, 1.0);
            List<Box> stood = stand(Direction.UP, yaw);
            assertEquals(flown.size(), stood.size());
            for (int i = 0; i < flown.size(); i++) {
                assertMiddle(flown.get(i).middle().x(), flown.get(i).middle().y(), flown.get(i).middle().z(), stood.get(i));
                AABB a = flown.get(i).bounds();
                AABB b = stood.get(i).bounds();
                assertEquals(a.minX, b.minX, EPS);
                assertEquals(a.maxY, b.maxY, EPS);
                assertEquals(a.maxZ, b.maxZ, EPS);
            }
        }
    }

    @Test
    void theNoseIsAheadAlongTheFramesYaw() {
        // The same body by the same yaw: the nose is 4 from the hull along the way that yaw faces on each face, and never off the deck.
        for (Direction face : Direction.values()) {
            FrameLook.Basis basis = FrameLook.basis(face);
            for (float yaw : new float[] {0f, 90f, -45f}) {
                List<Box> boxes = stand(face, yaw);
                Vec3 ahead = FrameLook.look(basis, yaw, 0f).scale(4.0);
                Vec3 hull = FEET.add(basis.up().scale(0.5));
                assertMiddle(hull.x, hull.y, hull.z, boxes.get(0));
                assertMiddle(hull.x + ahead.x, hull.y + ahead.y, hull.z + ahead.z, boxes.get(1));
            }
        }
    }

    @Test
    void itStandsFlatOnAWall() {
        // On a wall whose up is east, the boxes are 1 thick along X, from the feet outward.
        for (Box box : stand(Direction.EAST, 30f)) {
            AABB bounds = box.bounds();
            assertEquals(FEET.x, bounds.minX, EPS);
            assertEquals(FEET.x + 1.0, bounds.maxX, EPS);
        }
        for (Box box : stand(Direction.DOWN, 0f)) {
            AABB bounds = box.bounds();
            assertEquals(FEET.y - 1.0, bounds.minY, EPS);
            assertEquals(FEET.y, bounds.maxY, EPS);
        }
    }

    @Test
    void theScaleGrowsItFromItsFeet() {
        List<Box> boxes = BigBoxes.stand(LONG, id -> true, FrameLook.basis(Direction.UP), FEET, 0f, 2.0);
        assertMiddle(FEET.x, FEET.y + 1.0, FEET.z + 8.0, boxes.get(1));
        assertEquals(2.0, boxes.get(1).half().x(), EPS);
    }

    @Test
    void anUnfittedSectionHasNoBox() {
        assertEquals(1, BigBoxes.stand(LONG, "hull"::equals, FrameLook.basis(Direction.UP), FEET, 0f, 1.0).size());
    }

    @Test
    void theYawOfAWayIsTheYawThatTurnsTheBodyToIt() {
        for (Direction face : Direction.values()) {
            FrameLook.Basis basis = FrameLook.basis(face);
            for (float yaw : new float[] {0f, 30f, 90f, -135f, 179f}) {
                // A body is built looking along -Z: where the turn points that is the way it looks in the frame.
                org.joml.Vector3d ahead = BigBoxes.turn(basis, yaw).transform(new org.joml.Vector3d(0, 0, -1));
                Vec3 way = new Vec3(ahead.x, ahead.y, ahead.z);
                assertEquals(yaw, BigBoxes.yaw(basis, way), 1e-4, face + " " + yaw);
                // Pitched up or down off the face, it is laid flat onto it.
                assertEquals(yaw, BigBoxes.yaw(basis, way.add(basis.up().scale(0.7))), 1e-4, face + " " + yaw + " pitched");
            }
            assertEquals(0f, BigBoxes.yaw(basis, basis.up()), "straight out of the deck");
        }
    }

    @Test
    void itFitsOnlyWholeInTheFieldAndClearOfBlocks() {
        List<Box> boxes = stand(Direction.UP, 0f);
        // It rests on a deck right under it: touching is clear.
        List<Box> deck = List.of(Box.of(new AABB(0, FEET.y - 1, -20, 20, FEET.y, 20)));
        assertTrue(BigBoxes.fits(boxes, deck, at -> true));
        assertTrue(BigBoxes.fits(boxes, List.of(), at -> true));
        // The field ends short of the nose (which reaches 5 ahead of the feet): the hull is in it, the body is not.
        assertFalse(BigBoxes.fits(boxes, deck, at -> at.z < FEET.z + 4.5));
        assertTrue(BigBoxes.fits(boxes, deck, at -> at.z < FEET.z + 5.5));
        // A post through the nose.
        List<Box> post = List.of(Box.of(new AABB(FEET.x - 0.5, FEET.y, FEET.z + 3.5, FEET.x + 0.5, FEET.y + 3, FEET.z + 4.5)));
        assertFalse(BigBoxes.fits(boxes, post, at -> true));
        // Turned a quarter, the nose is clear of that post.
        assertTrue(BigBoxes.fits(stand(Direction.UP, 90f), post, at -> true));
        // A body with no boxes is not a big body: nothing to stand.
        assertFalse(BigBoxes.fits(List.of(), List.of(), at -> true));
    }
}
