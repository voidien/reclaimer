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

    /** A one-block world wall at {@code z} across x and y -8..8: the known issue's stone wall, here off or on the every-fourth-block grid. */
    private static CameraBenchMath.Blocks wall(int fromZ, int toZ) {
        return (x, y, z) -> x >= -8 && x <= 8 && y >= -8 && y <= 8 && z >= fromZ && z <= toZ;
    }

    private static List<CameraBenchMath.Point> blocks(List<CameraBenchMath.Point> points) {
        return points.stream().filter(p -> p.kind() == CameraBenchMath.BLOCK).toList();
    }

    @Test
    void aOneBlockWallOffTheGridShowsAsItsNearFace() {
        CameraBenchMath.View view = SensorPictureMath.view(0.5, 0.5, 0.5, FOV);
        // z -10 is two blocks off the grid (-12, -8): its samples were all air, and the wall was not in the picture.
        List<CameraBenchMath.Point> off = blocks(SensorPictureMath.world(view, NORTH, 64, wall(-10, -10), List.of()));
        assertTrue(off.size() >= 9, "a thin wall off the grid shows: " + off.size());
        // On the grid it shows as before.
        List<CameraBenchMath.Point> on = blocks(SensorPictureMath.world(view, NORTH, 64, wall(-12, -12), List.of()));
        assertTrue(on.size() >= 9, "a thin wall on the grid shows: " + on.size());
        for (CameraBenchMath.Point point : on) {
            assertEquals(12.0, point.depth(), 1e-6, "on the wall twelve blocks ahead");
        }
        // Two blocks thick, between samples: the face toward the camera (z -10, ten blocks ahead of the eye), never the far one behind it.
        List<CameraBenchMath.Point> thick = blocks(SensorPictureMath.world(view, NORTH, 64, wall(-11, -10), List.of()));
        assertFalse(thick.isEmpty());
        for (CameraBenchMath.Point point : thick) {
            assertEquals(10.0, point.depth(), 1e-6, "the near face: " + point);
        }
        // Looking south at the same kind of wall behind the camera's other side: walked the other way, the near face again.
        Quaternionf south = CameraFeedRules.rotation(0f, 0f, 0f);
        List<CameraBenchMath.Point> behind = blocks(SensorPictureMath.world(view, south, 64,
                (x, y, z) -> x >= -8 && x <= 8 && y >= -8 && y <= 8 && (z == 10 || z == 11), List.of()));
        assertFalse(behind.isEmpty(), "a wall off the grid the other way shows");
        for (CameraBenchMath.Point point : behind) {
            assertEquals(10.0, point.depth(), 1e-6, "the near face looking south: " + point);
        }
        // Looking south with a range of 9 at a wall at z 10 (ten ahead): the sample at z 8 is in range, but the block its column finds is not.
        assertTrue(blocks(SensorPictureMath.world(view, south, 9, wall(10, 10), List.of())).isEmpty(), "past the range");
    }

    @Test
    void anEmptySectionIsNotReadAndRockAddsNoReads() {
        CameraBenchMath.View view = SensorPictureMath.view(0.5, 0.5, 0.5, FOV);
        int[] reads = {0};
        CameraBenchMath.Blocks counted = (x, y, z) -> {
            reads[0]++;
            return x >= -8 && x <= 8 && y >= -8 && y <= 8 && z == -10;
        };
        // Every section empty: nothing read and nothing shown, but things still are.
        List<CameraBenchMath.Point> none = SensorPictureMath.world(view, NORTH, 64, counted, (sx, sy, sz) -> true,
                List.<double[]>of(new double[] {0, 0, -5}));
        assertEquals(0, reads[0], "an empty section is not read");
        assertEquals(1, none.size());
        assertEquals(CameraBenchMath.ENTITY, none.get(0).kind());
        // Only the wall's section (z -16..-1, round the middle) read: it shows.
        List<CameraBenchMath.Point> one = SensorPictureMath.world(view, NORTH, 64, counted, (sx, sy, sz) -> !(sx >= -1 && sx <= 0 && sy >= -1 && sy <= 0 && sz == -1),
                List.of());
        assertFalse(blocks(one).isEmpty(), "the wall's own sections are read");
        // Solid everywhere: each sample is read with its six neighbours only for an open side, and no wall check (no sample is empty).
        int[] solidReads = {0};
        SensorPictureMath.world(view, NORTH, 16, (x, y, z) -> {
            solidReads[0]++;
            return true;
        }, List.of());
        int[] airReads = {0};
        SensorPictureMath.world(view, NORTH, 16, (x, y, z) -> {
            airReads[0]++;
            return false;
        }, List.of());
        assertEquals(7 * (airReads[0] / 4), solidReads[0], "a sample in rock reads itself and its six sides, no more; in air it reads its column's three");
    }
}
