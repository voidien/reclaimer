package com.voidreclaimer.client.render.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/**
 * The ship cameras' SENSOR picture ({@link SensorPictureMath}, {@code cam-stylized}): a vessel shows as its own blocks, read in its
 * plot and placed in the world by its pose; the picture turns with a rolled camera; a vessel's blocks are drawn in their own colour.
 */
class SensorPictureMathTest {
    private static final double FOV = 70.0;
    /** A camera at the origin looking north (-Z), its picture's up toward +Y. */
    private static final Quaternionf NORTH = CameraFeedRules.rotation(180f, 0f, 0f);

    /** A 4 by 4 by 1 slab of a vessel's own blocks at plot x 1000..1003, y 64..67, z 5000. */
    private static boolean slab(int x, int y, int z) {
        return x >= 1000 && x <= 1003 && y >= 64 && y <= 67 && z == 5000;
    }

    @Test
    void aVesselShowsAsItsBlocksWhereItsPosePutsThem() {
        CameraBenchMath.View view = SensorPictureMath.view(0, 0, 0, FOV);
        int[] bounds = {1000, 64, 5000, 1003, 67, 5000};
        // Its pose puts the plot's (1002, 66, 5000) ten blocks ahead of the camera: (0, 0, -10).
        double[] localEye = {1002, 66, 5010};
        List<CameraBenchMath.Point> points = new ArrayList<>();
        SensorPictureMath.hull(view, NORTH, 64, SensorPictureMathTest::slab, bounds, localEye, p -> p.sub(1002, 66, 5010), points);
        assertFalse(points.isEmpty(), "the vessel's blocks are seen");
        for (CameraBenchMath.Point point : points) {
            assertEquals(CameraBenchMath.HULL, point.kind());
            assertEquals(9.5, point.depth(), 1e-6, "on the slab, nine and a half blocks ahead");
            assertTrue(Math.abs(point.x() - CameraBenchMath.WIDTH / 2) < 30 && Math.abs(point.y() - CameraBenchMath.HEIGHT / 2) < 30,
                    "near the middle of the picture: " + point);
        }
        // Without its pose (the plot's own place) the same blocks are far away and out of range.
        List<CameraBenchMath.Point> unturned = new ArrayList<>();
        SensorPictureMath.hull(view, NORTH, 64, SensorPictureMathTest::slab, bounds, localEye, p -> {}, unturned);
        assertTrue(unturned.isEmpty(), "the plot itself is not in the world");
        // Just out of range in the vessel's own frame (the nearest block 9.53 away), though inside the box round the eye: none read at all.
        List<CameraBenchMath.Point> short_ = new ArrayList<>();
        int[] turned = {0};
        SensorPictureMath.hull(view, NORTH, 9.5, SensorPictureMathTest::slab, bounds, localEye, p -> {
            turned[0]++;
            p.sub(1002, 66, 5010);
        }, short_);
        assertTrue(short_.isEmpty(), "past the range");
        assertEquals(0, turned[0], "a block past the range in the vessel's own frame is not even turned into the world");
    }

    @Test
    void thePictureRollsWithTheCamera() {
        CameraBenchMath.View view = SensorPictureMath.view(0, 0, 0, FOV);
        // A thing ahead and to the right of a camera looking north: on the picture's right.
        List<double[]> thing = List.<double[]>of(new double[] {3, 0, -10});
        CameraBenchMath.Point level = SensorPictureMath.world(view, NORTH, 64, (x, y, z) -> false, thing).get(0);
        assertTrue(level.x() > CameraBenchMath.WIDTH / 2 + 5 && Math.abs(level.y() - CameraBenchMath.HEIGHT / 2) <= 1, "right: " + level);
        // The same camera rolled a quarter turn (its vessel on its side): the thing is now above or below the middle.
        Quaternionf rolled = new Quaternionf().rotationZ((float) Math.PI / 2).mul(NORTH);
        CameraBenchMath.Point turned = SensorPictureMath.world(view, rolled, 64, (x, y, z) -> false, thing).get(0);
        assertTrue(Math.abs(turned.x() - CameraBenchMath.WIDTH / 2) <= 1 && Math.abs(turned.y() - CameraBenchMath.HEIGHT / 2) > 5, "rolled: " + turned);
    }

    @Test
    void aVesselsBlocksAreDrawnInTheirOwnColour() {
        List<CameraBenchMath.Point> rock = List.of(new CameraBenchMath.Point(80, 44, 5.0, CameraBenchMath.BLOCK));
        List<CameraBenchMath.Point> hull = List.of(new CameraBenchMath.Point(80, 44, 5.0, CameraBenchMath.HULL));
        int[] a = SensorPictureMath.draw(rock, 64, FOV);
        int[] b = SensorPictureMath.draw(hull, 64, FOV);
        int middle = 22 * SensorPictureMath.WIDTH + 40;
        int empty = 0;
        assertTrue(a[middle] != a[empty] && b[middle] != b[empty], "both drawn");
        assertTrue(a[middle] != b[middle], "a hull is not drawn as rock");
        int blue = b[middle] & 0xFF, red = b[middle] >> 16 & 0xFF;
        assertTrue(blue > red, "a hull is a cool colour");
        assertEquals(SensorPictureMath.WIDTH * SensorPictureMath.HEIGHT, a.length);
    }
}
