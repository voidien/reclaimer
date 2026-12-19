package com.voidreclaimer.client.render.camera;

import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * The parts of the ship cameras' SENSOR picture ({@code cam-stylized}, PR 6; {@link SensorPicture}) that need no game: the benchmark's
 * stylized picture ({@link CameraBenchMath#drawStylized}, depth bands with edges on scan lines at 80 by 45) from a camera turned by a
 * whole turn, as a ship camera rolls with its vessel, with each vessel's own blocks read in its plot and turned into the world by its
 * pose, so a ship shows as its blocks, not only its box (the benchmark's gap). No game classes, so it is unit tested.
 */
public final class SensorPictureMath {
    /** The picture's own size: the benchmark's stylized one, half the real picture's each way. */
    public static final int WIDTH = CameraBenchMath.STYLIZED_WIDTH;
    public static final int HEIGHT = CameraBenchMath.STYLIZED_HEIGHT;
    /**
     * The world is sampled every fourth block (the benchmark's stylized stride), with a wall check along one column of each empty
     * sample's cell so a thin wall off the grid shows; a vessel's blocks every second, so a small ship shows.
     */
    public static final int WORLD_STRIDE = 4;
    public static final int HULL_STRIDE = 2;

    private SensorPictureMath() {}

    /** Turns a point of a vessel's own frame (its plot) into the world, in place: the vessel's drawn pose. */
    @FunctionalInterface
    public interface ToWorld {
        void apply(Vector3d local);
    }

    /**
     * A camera at {@code x y z} as the benchmark's view (its turn is given beside it, world from camera, as {@code Camera.setRotation}
     * gives it): projections are made at the real picture's 160 by 90 and drawn at half that.
     */
    public static CameraBenchMath.View view(double x, double y, double z, double fov) {
        return new CameraBenchMath.View(x, y, z, 0f, 0f, fov, CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT);
    }

    /** Which 16-block sections of the world hold no block at all (section coordinates), so the picture reads none of them. */
    @FunctionalInterface
    public interface Sections {
        boolean empty(int sectionX, int sectionY, int sectionZ);
    }

    /** {@link #world(CameraBenchMath.View, Quaternionf, double, CameraBenchMath.Blocks, Sections, List)} with every section read. */
    public static List<CameraBenchMath.Point> world(CameraBenchMath.View view, Quaternionf turn, double range, CameraBenchMath.Blocks blocks,
            List<double[]> things) {
        return world(view, turn, range, blocks, (x, y, z) -> false, things);
    }

    /**
     * The world's blocks and things {@code range} round the camera: every {@link #WORLD_STRIDE}th block on a grid fixed in the world
     * that is solid with an open side, as the benchmark's stylized picture; and where such a sample is empty, a wall check along one
     * column of its cell ({@code fix-sensor-thin-wall}): the three blocks between it and the next sample along the axis the camera looks
     * along most there, read walking away from the camera, the first solid one with an open side added. So a one-block wall off the grid
     * shows; a sample inside rock reads nothing more. Sections {@code sections} calls empty are skipped whole (a cell's column never
     * leaves its section, as 16 is a whole number of strides).
     */
    public static List<CameraBenchMath.Point> world(CameraBenchMath.View view, Quaternionf turn, double range, CameraBenchMath.Blocks blocks,
            Sections sections, List<double[]> things) {
        Quaternionf toCamera = new Quaternionf(turn).conjugate();
        List<CameraBenchMath.Point> points = new ArrayList<>();
        int cx = (int) Math.floor(view.x()), cy = (int) Math.floor(view.y()), cz = (int) Math.floor(view.z());
        int r = (int) Math.ceil(range);
        double rangeSq = range * range;
        int[] cell = new int[3];
        for (int sx = (cx - r) >> 4; sx <= (cx + r) >> 4; sx++) {
            for (int sy = (cy - r) >> 4; sy <= (cy + r) >> 4; sy++) {
                for (int sz = (cz - r) >> 4; sz <= (cz + r) >> 4; sz++) {
                    if (sections.empty(sx, sy, sz)) {
                        continue;
                    }
                    int fromX = Math.max(sx << 4, cx - r), toX = Math.min((sx << 4) + 15, cx + r);
                    int fromY = Math.max(sy << 4, cy - r), toY = Math.min((sy << 4) + 15, cy + r);
                    int fromZ = Math.max(sz << 4, cz - r), toZ = Math.min((sz << 4) + 15, cz + r);
                    for (int x = fromX + Math.floorMod(-fromX, WORLD_STRIDE); x <= toX; x += WORLD_STRIDE) {
                        for (int y = fromY + Math.floorMod(-fromY, WORLD_STRIDE); y <= toY; y += WORLD_STRIDE) {
                            for (int z = fromZ + Math.floorMod(-fromZ, WORLD_STRIDE); z <= toZ; z += WORLD_STRIDE) {
                                int dx = x - cx, dy = y - cy, dz = z - cz;
                                if (dx * dx + dy * dy + dz * dz > rangeSq) {
                                    continue;
                                }
                                CameraBenchMath.Pixel pixel = CameraBenchMath.project(view, toCamera, x + 0.5, y + 0.5, z + 0.5);
                                if (pixel == null) {
                                    continue;
                                }
                                if (blocks.solid(x, y, z)) {
                                    if (open(blocks, x, y, z)) {
                                        points.add(new CameraBenchMath.Point(pixel.x(), pixel.y(), pixel.depth(), CameraBenchMath.BLOCK));
                                    }
                                    continue;
                                }
                                wall(view, toCamera, rangeSq, blocks, x, y, z, cell, points);
                            }
                        }
                    }
                }
            }
        }
        for (double[] thing : things) {
            double dx = thing[0] - view.x(), dy = thing[1] - view.y(), dz = thing[2] - view.z();
            if (dx * dx + dy * dy + dz * dz > rangeSq) {
                continue;
            }
            CameraBenchMath.Pixel pixel = CameraBenchMath.project(view, toCamera, thing[0], thing[1], thing[2]);
            if (pixel != null) {
                points.add(new CameraBenchMath.Point(pixel.x(), pixel.y(), pixel.depth(), CameraBenchMath.ENTITY));
            }
        }
        return points;
    }

    /**
     * The wall check of the empty sample at {@code x y z}: along the axis of the largest part of the look from the camera to it, its
     * cell's three blocks past it ({@code +1..+3}), walked away from the camera, so the first solid one is the face the camera sees.
     */
    private static void wall(CameraBenchMath.View view, Quaternionf toCamera, double rangeSq, CameraBenchMath.Blocks blocks, int x, int y, int z,
            int[] cell, List<CameraBenchMath.Point> points) {
        double lx = x + 0.5 - view.x(), ly = y + 0.5 - view.y(), lz = z + 0.5 - view.z();
        double ax = Math.abs(lx), ay = Math.abs(ly), az = Math.abs(lz);
        int axis = ax >= ay && ax >= az ? 0 : ay >= az ? 1 : 2;
        double along = axis == 0 ? lx : axis == 1 ? ly : lz;
        for (int i = 1; i < WORLD_STRIDE; i++) {
            int k = along >= 0 ? i : WORLD_STRIDE - i;
            cell[0] = x;
            cell[1] = y;
            cell[2] = z;
            cell[axis] += k;
            if (!blocks.solid(cell[0], cell[1], cell[2])) {
                continue;
            }
            double bx = cell[0] + 0.5 - view.x(), by = cell[1] + 0.5 - view.y(), bz = cell[2] + 0.5 - view.z();
            if (bx * bx + by * by + bz * bz <= rangeSq && open(blocks, cell[0], cell[1], cell[2])) {
                CameraBenchMath.Pixel pixel = CameraBenchMath.project(view, toCamera, cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5);
                if (pixel != null) {
                    points.add(new CameraBenchMath.Point(pixel.x(), pixel.y(), pixel.depth(), CameraBenchMath.BLOCK));
                }
            }
            return;
        }
    }

    /**
     * Adds to {@code out} one vessel's blocks the camera sees, as {@link CameraBenchMath#HULL} points: every {@link #HULL_STRIDE}th block
     * of its own frame within {@code bounds} ({minX, minY, minZ, maxX, maxY, maxZ}, block places, both ends in) and within {@code range}
     * of {@code localEye} (the camera's eye in the vessel's frame), solid with an open side, each block's middle turned into the world by
     * {@code toWorld} and projected there, kept only within {@code range} of the camera in the world too.
     */
    public static void hull(CameraBenchMath.View view, Quaternionf turn, double range, CameraBenchMath.Blocks blocks, int[] bounds, double[] localEye,
            ToWorld toWorld, List<CameraBenchMath.Point> out) {
        Quaternionf toCamera = new Quaternionf(turn).conjugate();
        int r = (int) Math.ceil(range);
        int fromX = Math.max(bounds[0], (int) Math.floor(localEye[0]) - r), toX = Math.min(bounds[3], (int) Math.floor(localEye[0]) + r);
        int fromY = Math.max(bounds[1], (int) Math.floor(localEye[1]) - r), toY = Math.min(bounds[4], (int) Math.floor(localEye[1]) + r);
        int fromZ = Math.max(bounds[2], (int) Math.floor(localEye[2]) - r), toZ = Math.min(bounds[5], (int) Math.floor(localEye[2]) + r);
        double rangeSq = range * range;
        Vector3d at = new Vector3d();
        // On a grid fixed in the vessel's frame, so its points hold still on the hull as the camera moves.
        for (int x = fromX + Math.floorMod(-fromX, HULL_STRIDE); x <= toX; x += HULL_STRIDE) {
            for (int y = fromY + Math.floorMod(-fromY, HULL_STRIDE); y <= toY; y += HULL_STRIDE) {
                for (int z = fromZ + Math.floorMod(-fromZ, HULL_STRIDE); z <= toZ; z += HULL_STRIDE) {
                    double lx = x + 0.5 - localEye[0], ly = y + 0.5 - localEye[1], lz = z + 0.5 - localEye[2];
                    if (lx * lx + ly * ly + lz * lz > rangeSq) {
                        continue;
                    }
                    toWorld.apply(at.set(x + 0.5, y + 0.5, z + 0.5));
                    double dx = at.x - view.x(), dy = at.y - view.y(), dz = at.z - view.z();
                    if (dx * dx + dy * dy + dz * dz > rangeSq) {
                        continue;
                    }
                    CameraBenchMath.Pixel pixel = CameraBenchMath.project(view, toCamera, at.x, at.y, at.z);
                    if (pixel == null || !blocks.solid(x, y, z) || !open(blocks, x, y, z)) {
                        continue;
                    }
                    out.add(new CameraBenchMath.Point(pixel.x(), pixel.y(), pixel.depth(), CameraBenchMath.HULL));
                }
            }
        }
    }

    private static boolean open(CameraBenchMath.Blocks blocks, int x, int y, int z) {
        return !blocks.solid(x + 1, y, z) || !blocks.solid(x - 1, y, z) || !blocks.solid(x, y + 1, z) || !blocks.solid(x, y - 1, z)
                || !blocks.solid(x, y, z + 1) || !blocks.solid(x, y, z - 1);
    }

    /** The picture, ARGB at {@link #WIDTH} by {@link #HEIGHT}: the points as depth bands with edges on scan lines, fading out at {@code range}. */
    public static int[] draw(List<CameraBenchMath.Point> points, double range, double fov) {
        double perBlock = HEIGHT / (2.0 * Math.tan(Math.toRadians(fov) / 2.0));
        return CameraBenchMath.drawStylized(points, WIDTH, HEIGHT, range, CameraBenchMath.WIDTH, CameraBenchMath.HEIGHT, WORLD_STRIDE * perBlock,
                HULL_STRIDE * perBlock);
    }
}
