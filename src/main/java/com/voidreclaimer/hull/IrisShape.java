package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.List;

/**
 * The shape of an Iris Hatch (the owner's answers of 2026-11-04): a round opening in a door of w x h blocks, from 1 x 1 to 16 x 16,
 * that grows from the middle as it opens, and eight blades around it that turn as they draw back. Worked in the door's own square,
 * from -1 to 1 across each way, so a door that isn't square opens as an oval. Fully open, the opening reaches the corners, so the whole
 * door is clear and a shuttle fits. Pure, so it can be unit tested.
 */
public final class IrisShape {
    /** How far the corners are from the middle: the opening's size fully open. */
    public static final double CORNER = Math.sqrt(2.0);
    public static final int BLADES = 8;
    /** How far the blades turn, in radians, from shut to open. */
    public static final double TWIST = Math.PI / 3.0;
    private static final int SLICES = 6;

    private IrisShape() {}

    /** The opening's radius at {@code openness}, in the door's square. */
    public static double aperture(float openness) {
        return Math.max(0f, Math.min(1f, openness)) * CORNER;
    }

    /**
     * Whether the block {@code (i, j)} of a w x h door lets things through with the door {@code openness} open: only once the opening
     * covers all of it, so nothing catches on a blade.
     */
    public static boolean clear(int i, int j, int w, int h, float openness) {
        double r = aperture(openness);
        double farthest = 0;
        for (int du = 0; du <= 1; du++) {
            for (int dv = 0; dv <= 1; dv++) {
                double x = (i + du) / (w / 2.0) - 1.0;
                double y = (j + dv) / (h / 2.0) - 1.0;
                farthest = Math.max(farthest, Math.hypot(x, y));
            }
        }
        return farthest <= r + 1e-6;
    }

    /**
     * The blades at {@code openness}, as convex polygons in the door's square (each point {x, y}, both from -1 to 1), cut to the square:
     * each blade a ring sector from the opening out past the corners, turned by how far open it is. Empty when fully open.
     */
    public static List<List<double[]>> blades(float openness) {
        double inner = aperture(openness);
        double outer = CORNER + 0.01;
        List<List<double[]>> polygons = new ArrayList<>();
        if (openness >= 1f) {
            return polygons;
        }
        double turn = Math.max(0f, Math.min(1f, openness)) * TWIST;
        double step = 2.0 * Math.PI / BLADES;
        for (int blade = 0; blade < BLADES; blade++) {
            double start = blade * step + turn;
            for (int slice = 0; slice < SLICES; slice++) {
                double a = start + step * slice / SLICES;
                double b = start + step * (slice + 1) / SLICES;
                List<double[]> quad = List.of(
                        point(inner, a), point(outer, a), point(outer, b), point(inner, b));
                List<double[]> clipped = clipToSquare(quad);
                if (clipped.size() >= 3) {
                    polygons.add(clipped);
                }
            }
        }
        return polygons;
    }

    /** Which blade a polygon from {@link #blades} belongs to, for shading them apart. */
    public static int bladeOf(int polygon) {
        return polygon / SLICES;
    }

    private static double[] point(double radius, double angle) {
        return new double[] {radius * Math.cos(angle), radius * Math.sin(angle)};
    }

    /** A convex polygon cut to the square from -1 to 1 (Sutherland and Hodgman, one edge of the square at a time). */
    static List<double[]> clipToSquare(List<double[]> polygon) {
        List<double[]> out = polygon;
        for (int edge = 0; edge < 4; edge++) {
            out = clipEdge(out, edge);
            if (out.isEmpty()) {
                break;
            }
        }
        return out;
    }

    private static List<double[]> clipEdge(List<double[]> in, int edge) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            double[] p = in.get(i);
            double[] q = in.get((i + 1) % in.size());
            boolean pIn = inside(p, edge);
            boolean qIn = inside(q, edge);
            if (pIn) {
                out.add(p);
            }
            if (pIn != qIn) {
                out.add(cross(p, q, edge));
            }
        }
        return out;
    }

    private static boolean inside(double[] p, int edge) {
        return switch (edge) {
            case 0 -> p[0] >= -1.0;
            case 1 -> p[0] <= 1.0;
            case 2 -> p[1] >= -1.0;
            default -> p[1] <= 1.0;
        };
    }

    private static double[] cross(double[] p, double[] q, int edge) {
        double bound = edge == 0 || edge == 2 ? -1.0 : 1.0;
        int axis = edge < 2 ? 0 : 1;
        double t = (bound - p[axis]) / (q[axis] - p[axis]);
        return new double[] {p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t};
    }
}
