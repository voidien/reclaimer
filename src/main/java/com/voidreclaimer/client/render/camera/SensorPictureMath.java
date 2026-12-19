package com.voidreclaimer.client.render.camera;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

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
    /** The distance from a 16-block section's middle to its corners, with a block to spare for float rounding. */
    private static final double SECTION_RADIUS = 8 * Math.sqrt(3) + 1;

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

    /** One 16-block section's blocks as the client holds them: {@code x y z} within it, 0 to 15. */
    @FunctionalInterface
    public interface Section {
        boolean solid(int x, int y, int z);
    }

    /** The section at these section coordinates, or null when there is nothing in it to read (no chunk, outside the build height, only air). */
    @FunctionalInterface
    public interface SectionSource {
        Section section(int sectionX, int sectionY, int sectionZ);
    }

    /**
     * The world read section by section ({@code sensor-feed-budget}): a block's section is looked up once and kept while the reads stay in
     * it, as the picture's loops do (a cell's samples, its wall check and most of its open-side checks fall in one section), rather than
     * finding the chunk and section again for every block. It answers {@link Sections} too, from the same lookup. One picture's reads; a
     * new one is made for each, so a changed block is never read from an old section.
     */
    public static final class SectionBlocks implements CameraBenchMath.Blocks, Sections {
        private final SectionSource source;
        private boolean held;
        private int heldX, heldY, heldZ;
        private Section section;
        private int lookups;

        public SectionBlocks(SectionSource source) {
            this.source = source;
        }

        private Section at(int sectionX, int sectionY, int sectionZ) {
            if (!held || sectionX != heldX || sectionY != heldY || sectionZ != heldZ) {
                section = source.section(sectionX, sectionY, sectionZ);
                heldX = sectionX;
                heldY = sectionY;
                heldZ = sectionZ;
                held = true;
                lookups++;
            }
            return section;
        }

        @Override
        public boolean solid(int x, int y, int z) {
            Section in = at(x >> 4, y >> 4, z >> 4);
            return in != null && in.solid(x & 15, y & 15, z & 15);
        }

        @Override
        public boolean empty(int sectionX, int sectionY, int sectionZ) {
            return at(sectionX, sectionY, sectionZ) == null;
        }

        /** Sections looked up so far (for the tests). */
        public int lookups() {
            return lookups;
        }
    }

    /**
     * Which of a SENSOR picture's two textures a new picture goes into ({@code sensor-feed-budget}). They take turns, so the one written was
     * last shown an update ago and the graphics driver need not wait for frames still drawing from it (the upload was most of an update's
     * cost); and a picture the same as the one shown is not uploaded at all.
     */
    public static final class Swap {
        private int shown = -1;
        private int[] last;

        /** The texture (0 or 1) to upload {@code argb} into, which is then the one shown; or -1 when it is the picture shown already. */
        public int next(int[] argb) {
            if (shown >= 0 && Arrays.equals(argb, last)) {
                return -1;
            }
            shown = shown < 0 ? 0 : 1 - shown;
            last = argb;
            return shown;
        }

        /** The texture shown, or -1 before the first picture. */
        public int shown() {
            return shown;
        }

        /** The textures are gone: the next picture is uploaded whatever it is. */
        public void reset() {
            shown = -1;
            last = null;
        }
    }

    /**
     * {@link CameraBenchMath#project} for one picture's many points, the same sums in the same order (so the same pixels) with the lens
     * worked out once and no vector made a point ({@code sensor-feed-budget}).
     */
    private static final class Projector {
        private final CameraBenchMath.View view;
        private final Quaternionf toCamera;
        private final double tan;
        private final double aspect;
        private final Vector3f v = new Vector3f();

        Projector(CameraBenchMath.View view, Quaternionf toCamera) {
            this.view = view;
            this.toCamera = toCamera;
            this.tan = Math.tan(Math.toRadians(view.fov()) / 2.0);
            this.aspect = (double) view.width() / view.height();
        }

        /**
         * Whether anything within {@code radius} of {@code (px, py, pz)} may land in the picture: false only when the whole ball is behind
         * the camera or past one of the picture's four sides (the distance from its middle to that side's plane is more than the radius).
         */
        boolean mayShow(double px, double py, double pz, double radius) {
            v.set((float) (px - view.x()), (float) (py - view.y()), (float) (pz - view.z())).rotate(toCamera);
            double depth = -v.z;
            if (depth < -radius) {
                return false;
            }
            double across = tan * aspect;
            double up = tan;
            return (Math.abs(v.x) - across * depth) / Math.sqrt(1 + across * across) <= radius
                    && (Math.abs(v.y) - up * depth) / Math.sqrt(1 + up * up) <= radius;
        }

        CameraBenchMath.Pixel project(double px, double py, double pz) {
            v.set((float) (px - view.x()), (float) (py - view.y()), (float) (pz - view.z())).rotate(toCamera);
            double depth = -v.z;
            if (depth < 0.05) {
                return null;
            }
            double nx = v.x / depth / tan / aspect;
            double ny = v.y / depth / tan;
            if (nx < -1.0 || nx >= 1.0 || ny <= -1.0 || ny > 1.0) {
                return null;
            }
            int x = (int) Math.floor((nx + 1.0) / 2.0 * view.width());
            int y = (int) Math.floor((1.0 - ny) / 2.0 * view.height());
            return new CameraBenchMath.Pixel(Math.min(view.width() - 1, x), Math.min(view.height() - 1, y), depth);
        }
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
     * leaves its section, as 16 is a whole number of strides), and so are sections wholly out of the camera's view, which are not even
     * asked about ({@code sensor-feed-budget}).
     */
    public static List<CameraBenchMath.Point> world(CameraBenchMath.View view, Quaternionf turn, double range, CameraBenchMath.Blocks blocks,
            Sections sections, List<double[]> things) {
        return world(view, turn, range, blocks, sections, things, true);
    }

    /** {@link #world(CameraBenchMath.View, Quaternionf, double, CameraBenchMath.Blocks, Sections, List)}, with sections out of view skipped or not (for the tests). */
    static List<CameraBenchMath.Point> world(CameraBenchMath.View view, Quaternionf turn, double range, CameraBenchMath.Blocks blocks,
            Sections sections, List<double[]> things, boolean cull) {
        Projector lens = new Projector(view, new Quaternionf(turn).conjugate());
        List<CameraBenchMath.Point> points = new ArrayList<>();
        int cx = (int) Math.floor(view.x()), cy = (int) Math.floor(view.y()), cz = (int) Math.floor(view.z());
        int r = (int) Math.ceil(range);
        double rangeSq = range * range;
        int[] cell = new int[3];
        for (int sx = (cx - r) >> 4; sx <= (cx + r) >> 4; sx++) {
            for (int sy = (cy - r) >> 4; sy <= (cy + r) >> 4; sy++) {
                for (int sz = (cz - r) >> 4; sz <= (cz + r) >> 4; sz++) {
                    if ((cull && !lens.mayShow((sx << 4) + 8.0, (sy << 4) + 8.0, (sz << 4) + 8.0, SECTION_RADIUS)) || sections.empty(sx, sy, sz)) {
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
                                CameraBenchMath.Pixel pixel = lens.project(x + 0.5, y + 0.5, z + 0.5);
                                if (pixel == null) {
                                    continue;
                                }
                                if (blocks.solid(x, y, z)) {
                                    if (open(blocks, x, y, z)) {
                                        points.add(new CameraBenchMath.Point(pixel.x(), pixel.y(), pixel.depth(), CameraBenchMath.BLOCK));
                                    }
                                    continue;
                                }
                                wall(view, lens, rangeSq, blocks, x, y, z, cell, points);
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
            CameraBenchMath.Pixel pixel = lens.project(thing[0], thing[1], thing[2]);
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
    private static void wall(CameraBenchMath.View view, Projector lens, double rangeSq, CameraBenchMath.Blocks blocks, int x, int y, int z,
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
                CameraBenchMath.Pixel pixel = lens.project(cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5);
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
        Projector lens = new Projector(view, new Quaternionf(turn).conjugate());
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
                    CameraBenchMath.Pixel pixel = lens.project(at.x, at.y, at.z);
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
