package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.PlateShape;
import java.util.ArrayList;
import java.util.List;

/**
 * One flat side of a window, cut into its glass and its steel (windows-domes, the owner's answer n1225d-windows: a wide window has its frame only
 * round the edge). An edge has steel unless another window's side goes on past it in the same plane; where a side goes on past both edges of a
 * corner but not across it, as in the bend of an L, the corner alone has. Pure maths, so it is tested without the game.
 */
final class WindowPane {
    /** How wide the steel is: two texels. */
    static final float STEEL = 2 / 16f;
    /** How far a rivet lies over the steel, so the two are never in one plane. */
    private static final float OVER = 0.002f;
    private static final float NEAR = 1e-3f;
    /** Bits of a mask for edges; those above are for corners. */
    static final int EDGES = 16;

    /** What a piece is painted with. */
    enum Kind { GLASS, STEEL, RIVET }

    /**
     * A flat piece: its corners (x, y, z each) counterclockwise seen from outside and, for steel, how far along its edge (0 to 1) and in from it (in
     * blocks) each is, and whether it is a top or left edge, which the light falls on.
     */
    record Piece(Kind kind, float[] corners, float[] along, float[] in, boolean lit) {}

    /** A side of a window some blocks off, for {@link #mask}. */
    record Beside(PlateShape.Side side, int x, int y, int z) {
        float at(int corner, int axis) {
            return side.corners()[3 * corner + axis] + (axis == 0 ? x : axis == 1 ? y : z);
        }
    }

    private WindowPane() {}

    /** Every edge has steel: a window seen alone. */
    static int alone(PlateShape.Side side) {
        return (1 << side.count()) - 1;
    }

    /** The edges of {@code side} that have steel (edge i goes from corner i to the next), and from bit {@link #EDGES} the corners that have it alone. */
    static int mask(PlateShape.Side side, List<Beside> around) {
        List<Beside> flush = around.stream().filter(other -> flush(side, other)).toList();
        int count = side.count();
        int edges = 0;
        for (int i = 0; i < count; i++) {
            int edge = i;
            if (flush.stream().noneMatch(other -> goesOn(side, edge, other))) {
                edges |= 1 << i;
            }
        }
        int corners = 0;
        for (int i = 0; i < count; i++) {
            if ((edges & (1 << i | 1 << (i + count - 1) % count)) == 0) {
                double turn = angle(side, i);
                for (Beside other : flush) {
                    turn += angleAt(other, side.corners(), 3 * i);
                }
                if (turn < 2 * Math.PI - 0.01) {
                    corners |= 1 << i;
                }
            }
        }
        return edges | corners << EDGES;
    }

    /** Whether {@code other} faces the same way in the same plane. */
    private static boolean flush(PlateShape.Side side, Beside other) {
        PlateShape.Side to = other.side();
        if (side.nx() * to.nx() + side.ny() * to.ny() + side.nz() * to.nz() < 0.999f) {
            return false;
        }
        float[] c = side.corners();
        return Math.abs((other.at(0, 0) - c[0]) * side.nx() + (other.at(0, 1) - c[1]) * side.ny() + (other.at(0, 2) - c[2]) * side.nz()) < NEAR;
    }

    /** Whether {@code other}, in the same plane, has all of this edge as part of one of its own, run the other way: it lies past it. */
    private static boolean goesOn(PlateShape.Side side, int edge, Beside other) {
        float[] c = side.corners();
        int a = 3 * edge;
        int b = 3 * ((edge + 1) % side.count());
        for (int i = 0; i < other.side().count(); i++) {
            int next = (i + 1) % other.side().count();
            double dx = other.at(next, 0) - other.at(i, 0);
            double dy = other.at(next, 1) - other.at(i, 1);
            double dz = other.at(next, 2) - other.at(i, 2);
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double from = on(other, i, dx / length, dy / length, dz / length, length, c, b);
            double to = on(other, i, dx / length, dy / length, dz / length, length, c, a);
            if (from >= 0 && to > from) {
                return true;
            }
        }
        return false;
    }

    /** How far along the edge from corner {@code i} of {@code other}, {@code length} long, the point is; -1 when it is not on it. */
    private static double on(Beside other, int i, double dx, double dy, double dz, double length, float[] point, int p) {
        double x = point[p] - other.at(i, 0);
        double y = point[p + 1] - other.at(i, 1);
        double z = point[p + 2] - other.at(i, 2);
        double along = x * dx + y * dy + z * dz;
        double off = x * x + y * y + z * z - along * along;
        return off < NEAR * NEAR * 4 && along > -NEAR && along < length + NEAR ? Math.max(0, along) : -1;
    }

    private static double angle(PlateShape.Side side, int corner) {
        return angleAt(new Beside(side, 0, 0, 0), side.corners(), 3 * corner);
    }

    /** How much of a full turn round the point {@code other} fills: its angle at a corner, half a turn along an edge, nothing elsewhere. */
    private static double angleAt(Beside other, float[] point, int p) {
        int count = other.side().count();
        for (int i = 0; i < count; i++) {
            if (Math.abs(other.at(i, 0) - point[p]) + Math.abs(other.at(i, 1) - point[p + 1]) + Math.abs(other.at(i, 2) - point[p + 2]) < NEAR) {
                double[] to = way(other, i, (i + 1) % count);
                double[] back = way(other, i, (i + count - 1) % count);
                return Math.acos(Math.clamp(to[0] * back[0] + to[1] * back[1] + to[2] * back[2], -1, 1));
            }
        }
        for (int i = 0; i < count; i++) {
            double[] to = way(other, i, (i + 1) % count);
            double dx = other.at((i + 1) % count, 0) - other.at(i, 0);
            double dy = other.at((i + 1) % count, 1) - other.at(i, 1);
            double dz = other.at((i + 1) % count, 2) - other.at(i, 2);
            if (on(other, i, to[0], to[1], to[2], Math.sqrt(dx * dx + dy * dy + dz * dz), point, p) >= 0) {
                return Math.PI;
            }
        }
        return 0;
    }

    private static double[] way(Beside of, int from, int to) {
        double x = of.at(to, 0) - of.at(from, 0);
        double y = of.at(to, 1) - of.at(from, 1);
        double z = of.at(to, 2) - of.at(from, 2);
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / length, y / length, z / length};
    }

    /** An edge of a side: where it begins, the way it runs, the way in from it, and how long it is. */
    private record Edge(float[] from, float[] along, float[] in, float length) {
        static Edge of(PlateShape.Side side, int i) {
            float[] c = side.corners();
            int a = 3 * i;
            int b = 3 * ((i + 1) % side.count());
            float x = c[b] - c[a];
            float y = c[b + 1] - c[a + 1];
            float z = c[b + 2] - c[a + 2];
            float length = (float) Math.sqrt(x * x + y * y + z * z);
            x /= length;
            y /= length;
            z /= length;
            return new Edge(new float[] {c[a], c[a + 1], c[a + 2]}, new float[] {x, y, z},
                    new float[] {side.ny() * z - side.nz() * y, side.nz() * x - side.nx() * z, side.nx() * y - side.ny() * x}, length);
        }

        private float dot(float[] way, float[] c, int p) {
            return (c[p] - from[0]) * way[0] + (c[p + 1] - from[1]) * way[1] + (c[p + 2] - from[2]) * way[2];
        }

        float in(float[] c, int p) {
            return dot(in, c, p);
        }

        float along(float[] c, int p) {
            return dot(along, c, p);
        }
    }

    /** How far a point is on the side of a cut that is kept: below nothing is cut off. */
    @FunctionalInterface
    private interface Kept {
        float at(float[] corners, int p);
    }

    /** What is left of a polygon on the kept side of a cut; null for nothing. */
    private static float[] cut(float[] polygon, Kept kept) {
        if (polygon == null) {
            return null;
        }
        int count = polygon.length / 3;
        float[] out = new float[polygon.length + 6];
        int at = 0;
        boolean any = false;
        for (int i = 0; i < count; i++) {
            int p = 3 * i;
            int q = 3 * ((i + 1) % count);
            float a = kept.at(polygon, p);
            float b = kept.at(polygon, q);
            any |= a > 1e-5f;
            if (a >= -1e-5f) {
                if (at + 3 > out.length) {
                    out = java.util.Arrays.copyOf(out, out.length + 12);
                }
                System.arraycopy(polygon, p, out, at, 3);
                at += 3;
            }
            if (a > 1e-5f && b < -1e-5f || a < -1e-5f && b > 1e-5f) {
                if (at + 3 > out.length) {
                    out = java.util.Arrays.copyOf(out, out.length + 12);
                }
                float t = a / (a - b);
                for (int axis = 0; axis < 3; axis++) {
                    out[at++] = polygon[p + axis] + t * (polygon[q + axis] - polygon[p + axis]);
                }
            }
        }
        return any && at >= 9 ? java.util.Arrays.copyOf(out, at) : null;
    }

    /** {@code side} cut into glass and steel by a {@link #mask}. The pieces never overlap, but for the rivets, which lie on the steel. */
    static List<Piece> pieces(PlateShape.Side side, int mask) {
        int count = side.count();
        Edge[] edges = new Edge[count];
        for (int i = 0; i < count; i++) {
            edges[i] = Edge.of(side, i);
        }
        List<Piece> out = new ArrayList<>();
        if (!convex(side, edges)) {
            // Glass all over, and the steel lying on it.
            out.add(new Piece(Kind.GLASS, side.corners(), null, null, false));
            for (int i = 0; i < count; i++) {
                if ((mask >> i & 1) != 0) {
                    out.add(strip(side, edges[i], lifted(side, band(edges[i]))));
                }
            }
            return out;
        }
        float[] glass = side.corners();
        for (int i = 0; i < count; i++) {
            if ((mask >> i & 1) == 0) {
                continue;
            }
            Edge edge = edges[i];
            glass = cut(glass, (c, p) -> edge.in(c, p) - STEEL);
            float[] steel = cut(side.corners(), (c, p) -> STEEL - edge.in(c, p));
            for (int j = 0; j < count; j++) {
                if (j != i && (mask >> j & 1) != 0) {
                    Edge other = edges[j];
                    steel = cut(steel, (c, p) -> other.in(c, p) - edge.in(c, p));
                }
            }
            if (steel != null) {
                out.add(strip(side, edge, steel));
            }
        }
        List<float[]> panes = new ArrayList<>();
        if (glass != null) {
            panes.add(glass);
        }
        for (int i = 0; i < count; i++) {
            if ((mask >> EDGES + i & 1) == 0) {
                continue;
            }
            Edge edge = edges[i];
            Edge before = edges[(i + count - 1) % count];
            List<float[]> left = new ArrayList<>();
            for (float[] pane : panes) {
                add(left, cut(pane, (c, p) -> edge.in(c, p) - STEEL));
                add(left, cut(cut(pane, (c, p) -> STEEL - edge.in(c, p)), (c, p) -> before.in(c, p) - STEEL));
                // The corner itself, in two halves: the outer texel is only at its tip, where the strips past both edges have theirs.
                float[] corner = cut(cut(pane, (c, p) -> STEEL - edge.in(c, p)), (c, p) -> STEEL - before.in(c, p));
                float[] mine = cut(corner, (c, p) -> edge.in(c, p) - before.in(c, p));
                float[] its = cut(corner, (c, p) -> before.in(c, p) - edge.in(c, p));
                if (mine != null) {
                    out.add(strip(side, edge, mine));
                }
                if (its != null) {
                    out.add(strip(side, before, its));
                }
            }
            panes = left;
        }
        panes.forEach(pane -> out.add(new Piece(Kind.GLASS, pane, null, null, false)));
        rivets(side, mask, edges, out);
        return out;
    }

    private static void add(List<float[]> to, float[] polygon) {
        if (polygon != null) {
            to.add(polygon);
        }
    }

    /** A rivet in each square corner of steel, a texel wide. */
    private static void rivets(PlateShape.Side side, int mask, Edge[] edges, List<Piece> out) {
        int count = side.count();
        for (int i = 0; i < count; i++) {
            Edge next = edges[i];
            Edge before = edges[(i + count - 1) % count];
            if ((mask >> i & 1) == 0 || (mask >> (i + count - 1) % count & 1) == 0 || next.length() < 0.7f || before.length() < 0.7f
                    || Math.abs(next.along()[0] * before.along()[0] + next.along()[1] * before.along()[1] + next.along()[2] * before.along()[2]) > 0.2f) {
                continue;
            }
            float[] square = side.corners();
            for (Edge edge : new Edge[] {next, before}) {
                square = cut(cut(square, (c, p) -> edge.in(c, p) - 1 / 16f), (c, p) -> STEEL - edge.in(c, p));
            }
            if (square != null) {
                out.add(new Piece(Kind.RIVET, lifted(side, square), null, null, false));
            }
        }
    }

    private static Piece strip(PlateShape.Side side, Edge edge, float[] corners) {
        int count = corners.length / 3;
        float[] along = new float[count];
        float[] in = new float[count];
        for (int i = 0; i < count; i++) {
            along[i] = Math.clamp(edge.along(corners, 3 * i) / Math.max(1, edge.length()), 0f, 1f);
            in[i] = Math.clamp(edge.in(corners, 3 * i), 0f, STEEL);
        }
        // Which way in from the edge is, seen from outside: to the right or down is an edge at the left or the top.
        var face = side.paintedAs();
        float right = PlateSheet.across(0, face, edge.in()[0], edge.in()[2]) - PlateSheet.across(0, face, 0, 0);
        float down = PlateSheet.down(0, face, edge.in()[1], edge.in()[2]) - PlateSheet.down(0, face, 0, 0);
        return new Piece(Kind.STEEL, corners, along, in, right + down > 0);
    }

    private static float[] band(Edge edge) {
        float[] out = new float[12];
        for (int axis = 0; axis < 3; axis++) {
            float a = edge.from()[axis];
            float b = a + edge.along()[axis] * edge.length();
            out[axis] = a;
            out[3 + axis] = b;
            out[6 + axis] = b + edge.in()[axis] * STEEL;
            out[9 + axis] = a + edge.in()[axis] * STEEL;
        }
        return out;
    }

    private static float[] lifted(PlateShape.Side side, float[] corners) {
        float[] out = corners.clone();
        for (int i = 0; i < out.length; i += 3) {
            out[i] += side.nx() * OVER;
            out[i + 1] += side.ny() * OVER;
            out[i + 2] += side.nz() * OVER;
        }
        return out;
    }

    private static boolean convex(PlateShape.Side side, Edge[] edges) {
        for (Edge edge : edges) {
            for (int i = 0; i < side.count(); i++) {
                if (edge.in(side.corners(), 3 * i) < -NEAR) {
                    return false;
                }
            }
        }
        return true;
    }
}
