package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;

/** A dome of every width: closed, round, the same from every side, and whole when it is put together from its blocks. */
class DomeShapeTest {
    private static final double GLASS = 0.095;

    /** Whether something that moves from place to place gets from the middle of the foot to outside, over the ground and not through what stops it. */
    private static boolean leaks(int reach, Predicate<Vec3i> stops) {
        Set<Vec3i> seen = new HashSet<>();
        Deque<Vec3i> next = new ArrayDeque<>();
        next.add(Vec3i.ZERO);
        while (!next.isEmpty()) {
            Vec3i at = next.poll();
            if (Math.abs(at.getX()) > reach || Math.abs(at.getZ()) > reach || at.getY() > reach) {
                return true;
            }
            for (Direction way : Direction.values()) {
                Vec3i to = at.relative(way);
                if (to.getY() >= 0 && !stops.test(to) && seen.add(to)) {
                    next.add(to);
                }
            }
        }
        return false;
    }

    @Test
    void itIsClosedByItsBlocksAndByWhatABodyBumpsInto() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            DomeShape dome = DomeShape.of(width);
            assertTrue(!leaks(width, dome.cells()::containsKey), width + " wide has a way out between its blocks");
            assertTrue(!dome.cells().containsKey(Vec3i.ZERO), width + " wide has no room in it");
            // By half cubes, two to a block: the half at 0 is the upper one of the middle block's two.
            assertTrue(!leaks(2 * width, half -> {
                Vec3i block = new Vec3i(Math.floorDiv(half.getX(), 2), Math.floorDiv(half.getY(), 2), Math.floorDiv(half.getZ(), 2));
                DomeShape.Cell cell = dome.cells().get(block);
                return cell != null && (cell.halves() & 1 << (Math.floorMod(half.getX(), 2) | Math.floorMod(half.getZ(), 2) << 1 | Math.floorMod(half.getY(), 2) << 2)) != 0;
            }), width + " wide has a way out between the halves a ship bumps into");
            // By quarter cubes, four to a block, from the third up of the middle block's four.
            assertTrue(!leaks(4 * width, small -> {
                Vec3i block = new Vec3i(Math.floorDiv(small.getX(), 4), Math.floorDiv(small.getY(), 4), Math.floorDiv(small.getZ(), 4));
                DomeShape.Cell cell = dome.cells().get(block);
                return cell != null && (cell.quarters() & 1L << (Math.floorMod(small.getX(), 4) + 4 * Math.floorMod(small.getZ(), 4) + 16 * Math.floorMod(small.getY(), 4))) != 0;
            }), width + " wide has a way out between the quarters a body bumps into");
        }
    }

    @Test
    void itIsAsWideAsItSaysAndTheSameFromEverySide() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            DomeShape dome = DomeShape.of(width);
            int far = (width - 1) / 2;
            assertTrue(dome.cells().containsKey(new Vec3i(far, 0, 0)) && dome.cells().containsKey(new Vec3i(0, far, 0)), width + " wide does not reach as far");
            for (Vec3i at : dome.cells().keySet()) {
                assertTrue(Math.abs(at.getX()) <= far && Math.abs(at.getZ()) <= far && at.getY() >= 0 && at.getY() <= far, width + " wide has a block at " + at);
                assertTrue(dome.cells().containsKey(new Vec3i(-at.getZ(), at.getY(), at.getX())) && dome.cells().containsKey(new Vec3i(-at.getX(), at.getY(), at.getZ())),
                        width + " wide is lopsided at " + at);
            }
        }
        assertEquals(java.util.List.of(17, 45, 101, 157, 249, 333, 469), java.util.stream.IntStream.iterate(3, w -> w <= 15, w -> w + 2)
                .mapToObj(w -> DomeShape.of(w).cells().size()).toList(), "the blocks of each width");
    }

    /**
     * It takes as many Viewports as it has square blocks of glass, less than one a block, and gives back what it took: a block that a turn or a
     * mirror puts in another's place takes what that one does.
     */
    @Test
    void itTakesAsMuchGlassAsItShows() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            DomeShape dome = DomeShape.of(width);
            double out = width / 2.0 - GLASS;
            assertTrue(Math.abs(dome.glass() - 2 * Math.PI * out * out) < 3 + 0.04 * 2 * Math.PI * out * out, width + " wide takes " + dome.glass() + " Viewports for " + 2 * Math.PI * out * out);
            assertTrue(dome.glass() < dome.cells().size(), width + " wide takes " + dome.glass() + " Viewports for " + dome.cells().size() + " blocks");
            dome.cells().forEach((at, cell) -> {
                assertEquals(cell.glass(), dome.cells().get(new Vec3i(-at.getZ(), at.getY(), at.getX())).glass(), "turned, the block at " + at + " takes another number");
                assertEquals(cell.glass(), dome.cells().get(new Vec3i(-at.getX(), at.getY(), at.getZ())).glass(), "mirrored, the block at " + at + " takes another number");
            });
        }
        assertEquals(java.util.List.of(12, 36, 72, 120, 182, 254, 341), java.util.stream.IntStream.iterate(3, w -> w <= 15, w -> w + 2).mapToObj(w -> DomeShape.of(w).glass()).toList(),
                "the glass each width takes, as the wheel says it");
    }

    /** The pieces of the glass together are the whole faceted half ball, each as far from the middle as it should be. */
    @Test
    void nothingOfTheGlassIsLost() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            double out = width / 2.0 - GLASS;
            double area = 0;
            for (var cell : DomeShape.of(width).cells().entrySet()) {
                for (DomeShape.Part part : cell.getValue().parts()) {
                    float[] c = part.corners();
                    double x = 0;
                    double y = 0;
                    double z = 0;
                    for (int i = 3; i + 5 < c.length; i += 3) {
                        double ax = c[i] - c[0], ay = c[i + 1] - c[1], az = c[i + 2] - c[2];
                        double bx = c[i + 3] - c[0], by = c[i + 4] - c[1], bz = c[i + 5] - c[2];
                        x += ay * bz - az * by;
                        y += az * bx - ax * bz;
                        z += ax * by - ay * bx;
                    }
                    assertTrue(x * part.nx() + y * part.ny() + z * part.nz() > 0, "a piece is wound the other way");
                    for (float uv : part.uv()) {
                        assertTrue(uv >= 0 && uv <= (part.steel() ? 1 : 4), "a piece lies off its texture at " + uv);
                    }
                    if (!part.steel()) {
                        area += Math.sqrt(x * x + y * y + z * z) / 2;
                        double farX = c[0] + cell.getKey().getX(), farY = c[1] + cell.getKey().getY() + 0.5, farZ = c[2] + cell.getKey().getZ();
                        double far = Math.sqrt(farX * farX + farY * farY + farZ * farZ);
                        assertTrue(far <= out + 1e-4 && far > out * 0.96, width + " wide: glass " + far + " from the middle, not " + out);
                    }
                }
            }
            double ball = 2 * Math.PI * out * out;
            assertTrue(area < ball && area > ball * 0.96, width + " wide has " + area + " of glass, a half ball " + ball);
        }
    }

    @Test
    void aDomeOnAWallIsTheSameOneTurned() {
        for (Direction up : Direction.values()) {
            assertEquals(up.getNormal(), DomeShape.turn(new Vec3i(0, 1, 0), up));
            for (Vec3i at : DomeShape.of(5).cells().keySet()) {
                assertEquals(at, DomeShape.back(DomeShape.turn(at, up), up));
            }
            Vec3i x = DomeShape.turn(new Vec3i(1, 0, 0), up);
            Vec3i y = DomeShape.turn(new Vec3i(0, 1, 0), up);
            assertEquals(DomeShape.turn(new Vec3i(0, 0, 1), up), new Vec3i(x.getY() * y.getZ() - x.getZ() * y.getY(), x.getZ() * y.getX() - x.getX() * y.getZ(),
                    x.getX() * y.getY() - x.getY() * y.getX()), "a turn " + up + " mirrors it");
            int low = 0b00001111;
            int turned = (int) DomeShape.turn(low, 2, up);
            assertEquals(4, Integer.bitCount(turned));
            for (int i = 0; i < 8; i++) {
                Vec3i half = new Vec3i((i & 1) * 2 - 1, (i >> 2) * 2 - 1, (i >> 1 & 1) * 2 - 1);
                boolean foot = half.getX() * up.getStepX() + half.getY() * up.getStepY() + half.getZ() * up.getStepZ() < 0;
                assertEquals(foot, (turned & 1 << i) != 0, "the half at the foot of one that rises " + up);
            }
        }
        assertNotNull(DomeShape.of(15).ribs());
    }

    /** You bump into the glass wherever it is drawn, and a ship does: hardly any of it lies in a half or a quarter cube that is left open. */
    @Test
    void theGlassStandsInItsSolidCubes() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            double all = 0;
            double open = 0;
            double openQuarters = 0;
            for (DomeShape.Cell cell : DomeShape.of(width).cells().values()) {
                for (DomeShape.Part part : cell.parts()) {
                    float[] c = part.corners();
                    for (int i = 3; !part.steel() && i + 5 < c.length; i += 3) {
                        double ax = c[i] - c[0], ay = c[i + 1] - c[1], az = c[i + 2] - c[2];
                        double bx = c[i + 3] - c[0], by = c[i + 4] - c[1], bz = c[i + 5] - c[2];
                        double area = Math.sqrt(Math.pow(ay * bz - az * by, 2) + Math.pow(az * bx - ax * bz, 2) + Math.pow(ax * by - ay * bx, 2)) / 2;
                        for (int a = 0; a < 8; a++) {
                            for (int b = 0; a + b < 8; b++) {
                                double u = (a + 1 / 3.0) / 8;
                                double v = (b + 1 / 3.0) / 8;
                                int half = (c[0] + ax * u + bx * v > 0 ? 1 : 0) | (c[2] + az * u + bz * v > 0 ? 2 : 0) | (c[1] + ay * u + by * v > 0 ? 4 : 0);
                                all += area;
                                open += (cell.halves() & 1 << half) == 0 ? area : 0;
                                int quarter = quarter(c[0] + ax * u + bx * v) + 4 * quarter(c[2] + az * u + bz * v) + 16 * quarter(c[1] + ay * u + by * v);
                                openQuarters += (cell.quarters() & 1L << quarter) == 0 ? area : 0;
                            }
                        }
                    }
                }
            }
            assertTrue(open < all * 0.02, width + " wide: " + open / all + " of its glass can be flown through");
            assertTrue(openQuarters < all * 0.02, width + " wide: " + openQuarters / all + " of its glass can be walked through");
        }
    }

    private static int quarter(double at) {
        return Math.clamp((int) Math.floor((at + 0.5) * 4), 0, 3);
    }

    /** Nothing stops a body where a ship flies through: every quarter cube lies in a half cube that counts, and each block has one. */
    @Test
    void whatStopsABodyStopsAShip() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            for (var each : DomeShape.of(width).cells().entrySet()) {
                DomeShape.Cell cell = each.getValue();
                assertTrue(cell.quarters() != 0, width + " wide: nothing stops a body at " + each.getKey());
                for (int i = 0; i < 64; i++) {
                    int half = (i & 3) / 2 + 2 * ((i >> 2 & 3) / 2) + 4 * ((i >> 4) / 2);
                    assertTrue((cell.quarters() & 1L << i) == 0 || (cell.halves() & 1 << half) != 0, width + " wide: the quarter " + i + " at " + each.getKey() + " is in no half of " + cell.halves());
                }
            }
        }
    }

    /** What a body bumps into is at most half as thick as what a ship does, over the whole dome. */
    @Test
    void aBodyComesCloserThanAShip() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            double halves = 0;
            double quarters = 0;
            for (DomeShape.Cell cell : DomeShape.of(width).cells().values()) {
                halves += Integer.bitCount(cell.halves()) / 8.0;
                quarters += Long.bitCount(cell.quarters()) / 64.0;
            }
            assertTrue(quarters < halves * 0.6, width + " wide: a body bumps into " + quarters + " blocks, a ship into " + halves);
        }
    }

    /** A rib's texture lies across it from edge to edge: a corner pushed off it leaves a dark wedge on the ring (seen in the client, 2026-12-25). */
    @Test
    void aRibsTextureIsAsWideAsTheRib() {
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            for (DomeShape.Cell cell : DomeShape.of(width).cells().values()) {
                for (DomeShape.Part part : cell.parts()) {
                    float[] c = part.corners();
                    float[] uv = part.uv();
                    for (int i = 1; part.steel() && 3 * i + 5 < c.length; i++) {
                        double ax = c[3 * i] - c[0], ay = c[3 * i + 1] - c[1], az = c[3 * i + 2] - c[2];
                        double bx = c[3 * i + 3] - c[0], by = c[3 * i + 4] - c[1], bz = c[3 * i + 5] - c[2];
                        double area = Math.sqrt(Math.pow(ay * bz - az * by, 2) + Math.pow(az * bx - ax * bz, 2) + Math.pow(ax * by - ay * bx, 2)) / 2;
                        double across = Math.max(Math.abs(uv[2 * i + 1] - uv[1]), Math.abs(uv[2 * i + 3] - uv[1]));
                        assertTrue(area < 1e-4 || across > 1e-3, width + " wide: " + area + " of a rib has one line of its texture");
                    }
                }
            }
        }
    }
}
