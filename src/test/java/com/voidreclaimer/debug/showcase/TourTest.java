package com.voidreclaimer.debug.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.debug.TestScenes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TourTest {
    /** Where the view looks, {@code distance} along its gaze. */
    private static Vec3 along(TestScenes.View view, double distance) {
        double yaw = Math.toRadians(view.yaw());
        double pitch = Math.toRadians(view.pitch());
        Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        return view.at().add(forward.scale(distance));
    }

    @Test
    void aFramedViewLooksAtTheMiddleOfWhatWasBuilt() {
        AABB box = new AABB(10, 600, -40, 30, 610, -20);
        TestScenes.View view = Tour.framed(box);
        double distance = view.at().distanceTo(box.getCenter());
        Vec3 seen = along(view, distance);
        assertEquals(0.0, seen.distanceTo(box.getCenter()), 1e-6, "it looks straight at the middle");
        assertTrue(view.at().y > box.getCenter().y && view.at().z < box.getCenter().z, "from above and the north: " + view.at());
    }

    @Test
    void aBiggerExhibitIsSeenFromFurtherAndASmallOneNotTooClose() {
        double small = Tour.framed(new AABB(0, 0, 0, 1, 1, 1)).at().distanceTo(new Vec3(0.5, 0.5, 0.5));
        double big = Tour.framed(new AABB(0, 0, 0, 60, 30, 60)).at().distanceTo(new Vec3(30, 15, 30));
        assertTrue(small >= 8.0 - 1e-6, "never closer than 8: " + small);
        assertTrue(big > 3 * small && big < 160, "a 60-block exhibit is seen whole from inside the photo camera's reach: " + big);
    }
}
