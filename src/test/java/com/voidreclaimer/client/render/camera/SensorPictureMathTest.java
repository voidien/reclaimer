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

    /** A world for the section reader: solid on a slanted pattern where y is 0 or more, nothing below. */
    private static boolean pattern(int x, int y, int z) {
        return y >= 0 && Math.floorMod(x + 2 * y + 3 * z, 7) == 0;
    }

    @Test
    void theSectionReaderReadsEachBlockOfItsOwnSectionAndLooksEachUpOnce() {
        int[] lookups = {0};
        SensorPictureMath.SectionSource source = (sx, sy, sz) -> {
            lookups[0]++;
            return sy < 0 ? null : (x, y, z) -> pattern(sx * 16 + x, sy * 16 + y, sz * 16 + z);
        };
        SensorPictureMath.SectionBlocks blocks = new SensorPictureMath.SectionBlocks(source);
        // Every block of one section: one lookup.
        for (int x = 16; x < 32; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = -16; z < 0; z++) {
                    assertEquals(pattern(x, y, z), blocks.solid(x, y, z), x + " " + y + " " + z);
                }
            }
        }
        assertEquals(1, lookups[0], "a section is looked up once while the reads stay in it");
        assertEquals(1, blocks.lookups());
        assertFalse(blocks.empty(1, 0, -1), "the section just read holds blocks");
        assertEquals(1, lookups[0], "asking whether it is empty looks nothing up again");
        // Across sections on every axis and both sides of zero, each block reads as its own section has it.
        for (int x = -20; x <= 20; x += 3) {
            for (int y = -20; y <= 20; y += 3) {
                for (int z = -20; z <= 20; z += 3) {
                    assertEquals(pattern(x, y, z), blocks.solid(x, y, z), x + " " + y + " " + z);
                }
            }
        }
        assertTrue(blocks.empty(0, -1, 0), "a section the source has nothing in is empty");
        assertFalse(blocks.solid(0, -7, 0));
        // The picture reads the same through it as straight from the world.
        CameraBenchMath.View view = SensorPictureMath.view(0.5, 4.5, 0.5, FOV);
        SensorPictureMath.SectionBlocks fresh = new SensorPictureMath.SectionBlocks(source);
        List<CameraBenchMath.Point> direct = SensorPictureMath.world(view, NORTH, 40, SensorPictureMathTest::pattern, List.of());
        assertEquals(direct, SensorPictureMath.world(view, NORTH, 40, fresh, fresh, List.of()));
        assertFalse(direct.isEmpty());
    }

    @Test
    void thePicturesTwoTexturesTakeTurnsAndTheSamePictureIsNotUploaded() {
        SensorPictureMath.Swap swap = new SensorPictureMath.Swap();
        assertEquals(-1, swap.shown(), "nothing shown before the first picture");
        assertEquals(0, swap.next(new int[] {1, 2}));
        assertEquals(-1, swap.next(new int[] {1, 2}), "the picture shown already is not uploaded");
        assertEquals(0, swap.shown());
        assertEquals(1, swap.next(new int[] {1, 3}), "a new picture goes into the other texture");
        assertEquals(1, swap.shown());
        assertEquals(0, swap.next(new int[] {1, 2}), "and the next back into the first");
        swap.reset();
        assertEquals(-1, swap.shown());
        assertEquals(0, swap.next(new int[] {1, 2}), "after the textures are let go, the same picture is uploaded again");
    }

    @Test
    void sectionsOutOfViewAreNotAskedAboutAndThePictureIsTheSame() {
        // A scattered world: the picture with the sections out of view skipped is the picture with every section read, whichever way it looks.
        CameraBenchMath.Blocks scattered = (x, y, z) -> Math.floorMod(x * 7 + y * 13 + z * 5, 11) < 3;
        CameraBenchMath.View view = SensorPictureMath.view(3.2, 70.6, -5.9, FOV);
        for (Quaternionf turn : List.of(NORTH, CameraFeedRules.rotation(0f, 0f, 0f), CameraFeedRules.rotation(90f, 40f, 0f),
                CameraFeedRules.rotation(-135f, -70f, 30f), CameraFeedRules.rotation(200f, 85f, -60f))) {
            List<CameraBenchMath.Point> all = SensorPictureMath.world(view, turn, 48, scattered, (sx, sy, sz) -> false, List.of(), false);
            List<CameraBenchMath.Point> culled = SensorPictureMath.world(view, turn, 48, scattered, (sx, sy, sz) -> false, List.of(), true);
            assertFalse(all.isEmpty());
            assertEquals(all, culled, "skipping sections out of view loses nothing seen");
        }
        // Looking north from the origin, no section wholly behind the camera (z 16 and on) or wholly beside the view is asked about.
        CameraBenchMath.View origin = SensorPictureMath.view(0.5, 0.5, 0.5, FOV);
        List<int[]> asked = new ArrayList<>();
        SensorPictureMath.world(origin, NORTH, 64, (x, y, z) -> false, (sx, sy, sz) -> {
            asked.add(new int[] {sx, sy, sz});
            return true;
        }, List.of());
        assertFalse(asked.isEmpty());
        assertTrue(asked.stream().allMatch(a -> a[2] <= 0), "no section behind the camera is asked about");
        assertTrue(asked.stream().noneMatch(a -> a[2] == -1 && Math.abs(a[0]) >= 3), "nor one far off to the side close by");
        assertTrue(asked.stream().noneMatch(a -> a[2] == -1 && Math.abs(a[1]) >= 3), "nor one far above or below close by");
        assertTrue(asked.stream().anyMatch(a -> a[0] == 0 && a[1] == 0 && a[2] == -4), "one ahead is");
    }
}
