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
    /** The world is sampled every fourth block (the benchmark's stylized stride); a vessel's blocks every second, so a small ship shows. */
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

    /** The world's blocks and things {@code range} round the camera, every {@link #WORLD_STRIDE}th block. */
    public static List<CameraBenchMath.Point> world(CameraBenchMath.View view, Quaternionf turn, double range, CameraBenchMath.Blocks blocks,
            List<double[]> things) {
        return new ArrayList<>(CameraBenchMath.collect(view, new Quaternionf(turn).conjugate(), 0.0, range, WORLD_STRIDE, blocks, things, List.of()));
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
