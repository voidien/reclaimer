package com.voidreclaimer.client.render.camera;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The parts of the camera benchmark ({@code /vrclient camtest}, {@link CameraBench}) that need no game: where a world point lands in a
 * camera's picture, the gate that lets a camera update a few times a second, the sensor view's point list and the two drawn pictures
 * (sensor and stylized sensor) as plain pixels. No game classes, so it is unit tested.
 *
 * <p>The camera turns as the game's own does ({@code Camera.setRotation}): yaw and pitch in degrees, the rotation
 * {@code rotationYXZ(PI - yaw, -pitch, 0)}, looking down its own -Z.
 */
public final class CameraBenchMath {
    /** The benchmark's picture: 160 by 90 (the owner's answer n1215m-cam-rate). */
    public static final int WIDTH = 160;
    public static final int HEIGHT = 90;
    /** Updates a second (the same answer); {@code /vrclient camtest rate} changes it for a measurement, within {@link #MAX_RATE}. */
    public static final int RATE = 5;
    public static final int MAX_RATE = 60;
    /** The stylized picture is drawn at half size each way, then shown at the same size as the others: cheaper and grainier. */
    public static final int STYLIZED_WIDTH = WIDTH / 2;
    public static final int STYLIZED_HEIGHT = HEIGHT / 2;
    /** What a point stands for, which sets its colour. */
    public static final int BLOCK = 0;
    public static final int ENTITY = 1;
    public static final int VESSEL = 2;
    /**
     * A block of a vessel's own, read in its plot and turned into the world by its pose (the ship cameras' SENSOR picture,
     * {@code cam-stylized}): drawn as a block is, in a band of its own colour, so a ship stands out from rock.
     */
    public static final int HULL = 3;

    private CameraBenchMath() {}

    /** A camera: where it is, which way it looks (degrees, the game's own yaw and pitch), its vertical field of view and its picture. */
    public record View(double x, double y, double z, float yaw, float pitch, double fov, int width, int height) {
        /** The rotation the game's camera would have, world from camera. */
        public Quaternionf rotation() {
            return new Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yaw), (float) -Math.toRadians(pitch), 0f);
        }
    }

    /** A world point as the camera sees it: its pixel (x right, y down) and its distance along the camera's look. */
    public record Pixel(int x, int y, double depth) {}

    /** A point of the sensor view: its pixel, its depth and what it stands for. */
    public record Point(int x, int y, double depth, int kind) {}

    /** Where {@code (px, py, pz)} lands in {@code view}'s picture, or null when it is behind the camera, too near or off the picture. */
    public static Pixel project(View view, Quaternionf toCamera, double px, double py, double pz) {
        Vector3f v = new Vector3f((float) (px - view.x), (float) (py - view.y), (float) (pz - view.z)).rotate(toCamera);
        double depth = -v.z;
        if (depth < 0.05) {
            return null;
        }
        double tan = Math.tan(Math.toRadians(view.fov) / 2.0);
        double aspect = (double) view.width / view.height;
        double nx = v.x / depth / tan / aspect;
        double ny = v.y / depth / tan;
        if (nx < -1.0 || nx >= 1.0 || ny <= -1.0 || ny > 1.0) {
            return null;
        }
        int x = (int) Math.floor((nx + 1.0) / 2.0 * view.width);
        int y = (int) Math.floor((1.0 - ny) / 2.0 * view.height);
        return new Pixel(Math.min(view.width - 1, x), Math.min(view.height - 1, y), depth);
    }

    /** {@link #project} with the rotation worked out here; a caller projecting many points works it out once ({@link #toCamera}). */
    public static Pixel project(View view, double px, double py, double pz) {
        return project(view, toCamera(view), px, py, pz);
    }

    /** The real picture's shortest and longest range, blocks ({@code /vrclient camtest range}); 0 stands for the whole render distance. */
    public static final int MIN_RANGE = 16;
    public static final int MAX_RANGE = 512;

    /**
     * The terrain fog for the real picture at {@code range} blocks, as {start, end}, given the game's own {@code start} and {@code end}:
     * the end pulled in to the range (never pushed out), the start before it by vanilla's own margin (a tenth, 4 to 64 blocks). Sodium
     * searches for visible sections only as far as an opaque fog's end, so this is what keeps a camera's section search to its range.
     * A range of 0 leaves the fog as it was.
     */
    public static float[] fog(int range, float start, float end) {
        if (range <= 0 || range >= end) {
            return new float[] {start, end};
        }
        float far = range;
        float near = far - Math.clamp(far / 10f, 4f, 64f);
        return new float[] {Math.min(start, near), far};
    }

    /** The rotation from world to camera, the inverse of {@link View#rotation}. */
    public static Quaternionf toCamera(View view) {
        return view.rotation().conjugate();
    }

    /** Lets a camera update at most {@code rate} times a second: the first ask is due, then one each period. */
    public static final class Gate {
        private long period;
        private int rate;
        private long last;
        private boolean started;

        public Gate(int rate) {
            setRate(rate);
        }

        /** Updates a second from now on, kept within 1 and {@link #MAX_RATE}. */
        public void setRate(int rate) {
            this.rate = Math.clamp(rate, 1, MAX_RATE);
            this.period = 1_000_000_000L / this.rate;
        }

        public int rate() {
            return rate;
        }

        /** Whether an update is due at {@code now} (nanoseconds); a due one is counted as done. */
        public boolean due(long now) {
            if (started && now - last < period) {
                return false;
            }
            // Keep to the beat, but never run two at once after a long pause.
            last = started && now - last < 2 * period ? last + period : now;
            started = true;
            return true;
        }

        public void reset() {
            started = false;
        }
    }

    /** Which blocks are there, as the client knows them. */
    @FunctionalInterface
    public interface Blocks {
        boolean solid(int x, int y, int z);
    }

    /**
     * The sensor view's points: every {@code stride}th block from {@code nearest} to {@code range} from the camera that is solid with an open side (a
     * surface; buried blocks are left out), each thing in {@code things} ({x, y, z} centres) and the eight corners and centre of each box
     * in {@code boxes} ({minX, minY, minZ, maxX, maxY, maxZ}), as far as each lands in the picture within range.
     */
    public static List<Point> collect(View view, double range, int stride, Blocks blocks, List<double[]> things, List<double[]> boxes) {
        return collect(view, 0.0, range, stride, blocks, things, boxes);
    }

    /** {@link #collect} for the blocks from {@code nearest} out only (a coarser shell round a finer middle); things and boxes from 0. */
    public static List<Point> collect(View view, double nearest, double range, int stride, Blocks blocks, List<double[]> things, List<double[]> boxes) {
        return collect(view, toCamera(view), nearest, range, stride, blocks, things, boxes);
    }

    /**
     * {@link #collect} for a camera turned by {@code toCamera} (world to camera) rather than by its view's yaw and pitch: a ship camera
     * rolls with its vessel, which a yaw and pitch cannot say.
     */
    public static List<Point> collect(View view, Quaternionf toCamera, double nearest, double range, int stride, Blocks blocks, List<double[]> things,
            List<double[]> boxes) {
        List<Point> points = new ArrayList<>();
        int cx = (int) Math.floor(view.x);
        int cy = (int) Math.floor(view.y);
        int cz = (int) Math.floor(view.z);
        int r = (int) Math.ceil(range);
        double rangeSq = range * range;
        double nearestSq = nearest * nearest;
        for (int dx = -r - Math.floorMod(cx - r, stride); dx <= r; dx += stride) {
            for (int dy = -r - Math.floorMod(cy - r, stride); dy <= r; dy += stride) {
                for (int dz = -r - Math.floorMod(cz - r, stride); dz <= r; dz += stride) {
                    int distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq > rangeSq || distSq < nearestSq) {
                        continue;
                    }
                    int x = cx + dx;
                    int y = cy + dy;
                    int z = cz + dz;
                    Pixel pixel = project(view, toCamera, x + 0.5, y + 0.5, z + 0.5);
                    if (pixel == null || !blocks.solid(x, y, z) || !open(blocks, x, y, z)) {
                        continue;
                    }
                    points.add(new Point(pixel.x, pixel.y, pixel.depth, BLOCK));
                }
            }
        }
        for (double[] thing : things) {
            add(points, view, toCamera, range, thing[0], thing[1], thing[2], ENTITY);
        }
        for (double[] box : boxes) {
            for (int corner = 0; corner < 8; corner++) {
                add(points, view, toCamera, range, (corner & 1) == 0 ? box[0] : box[3], (corner & 2) == 0 ? box[1] : box[4],
                        (corner & 4) == 0 ? box[2] : box[5], VESSEL);
            }
            add(points, view, toCamera, range, (box[0] + box[3]) / 2, (box[1] + box[4]) / 2, (box[2] + box[5]) / 2, VESSEL);
        }
        return points;
    }

    private static boolean open(Blocks blocks, int x, int y, int z) {
        return !blocks.solid(x + 1, y, z) || !blocks.solid(x - 1, y, z) || !blocks.solid(x, y + 1, z) || !blocks.solid(x, y - 1, z)
                || !blocks.solid(x, y, z + 1) || !blocks.solid(x, y, z - 1);
    }

    private static void add(List<Point> points, View view, Quaternionf toCamera, double range, double x, double y, double z, int kind) {
        double dx = x - view.x;
        double dy = y - view.y;
        double dz = z - view.z;
        if (dx * dx + dy * dy + dz * dz > range * range) {
            return;
        }
        Pixel pixel = project(view, toCamera, x, y, z);
        if (pixel != null) {
            points.add(new Point(pixel.x, pixel.y, pixel.depth, kind));
        }
    }

    /**
     * The sensor picture, ARGB: a dark green screen, each point a dot as bright as it is near (nearest wins a pixel), a block 2 pixels
     * across up close and 1 far off, a thing a 3 pixel cross, a vessel's points a 2 pixel cyan square.
     */
    public static int[] drawSensor(List<Point> points, int width, int height, double range) {
        int[] argb = new int[width * height];
        Arrays.fill(argb, 0xFF041008);
        double[] depth = new double[width * height];
        Arrays.fill(depth, Double.MAX_VALUE);
        for (Point point : points) {
            double near = 1.0 - Math.min(1.0, point.depth / range);
            int level = 60 + (int) Math.round(195 * near);
            int colour = switch (point.kind) {
                case ENTITY -> 0xFF000000 | level << 16 | level << 8 | level / 3;
                case VESSEL -> 0xFF000000 | (level / 3) << 16 | level << 8 | level;
                default -> 0xFF000000 | (level / 4) << 16 | level << 8 | (level / 4);
            };
            switch (point.kind) {
                case ENTITY -> {
                    plot(argb, depth, width, height, point.x, point.y, point.depth, colour);
                    plot(argb, depth, width, height, point.x - 1, point.y, point.depth, colour);
                    plot(argb, depth, width, height, point.x + 1, point.y, point.depth, colour);
                    plot(argb, depth, width, height, point.x, point.y - 1, point.depth, colour);
                    plot(argb, depth, width, height, point.x, point.y + 1, point.depth, colour);
                }
                case VESSEL -> square(argb, depth, width, height, point, colour, 2);
                default -> square(argb, depth, width, height, point, colour, point.depth < range / 3 ? 2 : 1);
            }
        }
        return argb;
    }

    /**
     * The stylized picture, ARGB, at its own (smaller) size: each point's depth in one of four bands, a block's point drawn as a square
     * as wide as the blocks it stands for look from there ({@code splat} pixels at one block away, at most 8), nearest wins a pixel; then
     * only every other row is drawn (scan lines), and a pixel whose band differs from the one to its left or two rows up is drawn bright
     * (an edge).
     */
    public static int[] drawStylized(List<Point> points, int width, int height, double range, int fromWidth, int fromHeight, double splat) {
        return drawStylized(points, width, height, range, fromWidth, fromHeight, splat, splat);
    }

    /**
     * {@link #drawStylized} with a vessel's blocks ({@link #HULL}) as well: each drawn as a block, {@code hullSplat} pixels at one block
     * away (they are sampled finer than the world's), in four bands of their own; an edge between a hull band and any other is drawn too.
     */
    public static int[] drawStylized(List<Point> points, int width, int height, double range, int fromWidth, int fromHeight, double splat,
            double hullSplat) {
        int[] band = new int[width * height];
        Arrays.fill(band, -1);
        double[] depth = new double[width * height];
        Arrays.fill(depth, Double.MAX_VALUE);
        for (Point point : points) {
            int x = point.x * width / fromWidth;
            int y = point.y * height / fromHeight;
            boolean block = point.kind == BLOCK || point.kind == HULL;
            int b = block ? Math.min(3, (int) (point.depth / range * 4)) + (point.kind == HULL ? HULL_BAND : 0) : 4;
            double across = point.kind == HULL ? hullSplat : splat;
            int size = block ? (int) Math.max(1, Math.min(8, Math.round(across / Math.max(point.depth, 0.05)))) : 1;
            int from = -(size - 1) / 2;
            for (int dy = from; dy < from + size; dy++) {
                for (int dx = from; dx < from + size; dx++) {
                    int px = x + dx;
                    int py = y + dy;
                    if (px < 0 || py < 0 || px >= width || py >= height) {
                        continue;
                    }
                    int i = py * width + px;
                    if (point.depth < depth[i]) {
                        depth[i] = point.depth;
                        band[i] = b;
                    }
                }
            }
        }
        int[] argb = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                if ((y & 1) == 1) {
                    argb[i] = 0xFF000000;
                    continue;
                }
                int b = band[i];
                boolean edge = b >= 0 && ((x > 0 && band[i - 1] != b) || (y > 1 && band[i - 2 * width] != b));
                argb[i] = b < 0 ? 0xFF100804 : edge ? (b >= HULL_BAND ? 0xFFA0F4FF : 0xFFFFD070) : STYLIZED_BANDS[b];
            }
        }
        return argb;
    }

    /** The four depth bands, near to far, a thing or vessel box, then a vessel's own blocks' four bands from {@link #HULL_BAND}. */
    private static final int[] STYLIZED_BANDS = {0xFFE09030, 0xFFB06820, 0xFF784414, 0xFF48280C, 0xFFFFFFFF, 0xFF40C8E0, 0xFF2C94AC, 0xFF1C6478,
            0xFF103C48};
    private static final int HULL_BAND = 5;

    private static void square(int[] argb, double[] depth, int width, int height, Point point, int colour, int size) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                plot(argb, depth, width, height, point.x + x, point.y + y, point.depth, colour);
            }
        }
    }

    private static void plot(int[] argb, double[] depth, int width, int height, int x, int y, double d, int colour) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return;
        }
        int i = y * width + x;
        if (d < depth[i]) {
            depth[i] = d;
            argb[i] = colour;
        }
    }

    /** Bytes a picture takes on the graphics card: four a pixel for colour, four more for a depth buffer. */
    public static long bytes(int width, int height, boolean withDepth) {
        return (long) width * height * (withDepth ? 8 : 4);
    }
}
