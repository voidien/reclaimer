package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.GravityField;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GravityOverlayTest {
    /**
     * A box field is drawn as the room it pulls in: each corner is inside the box, and a step out from it along any of the box's three
     * axes is outside, so every face of the drawing is a face of the field. Its edges are the box's sides, the height with the
     * {@link GravityField#BEHIND} under the face. On a wall in the world's axes, and on a deck turned 30 degrees, as on a ship.
     */
    @Test
    void aBoxFieldIsDrawnAsTheRoomItPullsIn() {
        Vec3[] wall = GravityField.boxAxes(Direction.EAST);
        double c = Math.cos(Math.toRadians(30));
        double s = Math.sin(Math.toRadians(30));
        List<Vec3[]> frames = List.of(
                new Vec3[] {new Vec3(1, 0, 0), wall[0], wall[1]},
                new Vec3[] {new Vec3(0, c, s), new Vec3(1, 0, 0), new Vec3(0, -s, c)});
        for (Vec3[] frame : frames) {
            Vec3 up = frame[0];
            GravityField.Box box = new GravityField.Box(frame[1], frame[2], 6, 4, 2);
            Vec3 centre = new Vec3(10.5, 64.5, 3.5);
            List<Vec3> corners = GravityOverlay.boxCorners(centre, up, box);
            assertEquals(8, corners.size());
            Vec3 middle = corners.stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0 / 8);
            for (Vec3 corner : corners) {
                assertTrue(GravityField.inBox(centre, up, box, corner.add(middle.subtract(corner).scale(0.001))), "a corner just inside is in the field: " + corner);
                for (Vec3 axis : List.of(up, box.across(), box.along())) {
                    Vec3 out = corner.add(axis.scale(Math.signum(corner.subtract(middle).dot(axis)) * 0.01));
                    assertFalse(GravityField.inBox(centre, up, box, out), "a step out of " + corner + " along " + axis + " is still in the field");
                }
            }
            DebugShapes shapes = new DebugShapes();
            shapes.box(corners, 1);
            List<Double> sides = shapes.lines().stream().map(line -> Math.round(line.from().distanceTo(line.to()) * 1000) / 1000.0).sorted().toList();
            assertEquals(List.of(2.0, 2.0, 2.0, 2.0, 4.25, 4.25, 4.25, 4.25, 6.0, 6.0, 6.0, 6.0), sides, "the edges are the depth, the height and the width");
        }
    }
}
