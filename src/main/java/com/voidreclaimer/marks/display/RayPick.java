package com.voidreclaimer.marks.display;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.List;

/**
 * Where a ray first meets a world display's shape, in the shape's own layer frame: pure, shared by the client's pick and the server's
 * recheck of a look or click ({@code display-events-world}). The ray is {@code origin + t * direction}; the direction need not be
 * one long, so a caller that moves a world ray into a layer's frame by a matrix (scale included) and does not renormalise gets back the
 * same {@code t} as in the world, and hits in different layers compare by it.
 *
 * <p>Each kind is hit as: a box and a block as boxes (a block one wide), a sphere and an upright cylinder exactly, a line and an arrow
 * as a capsule of their width (at least {@link #THINNEST}), text and an item as a box of their size (text {@link #LETTER} of its size a
 * character wide, both ways, since it turns to face the viewer), a mesh by its triangles.
 */
public final class RayPick {
    /** No hit. */
    public static final double MISS = Double.POSITIVE_INFINITY;
    /** The thinnest a line is to the pick, in blocks, so a hairline can still be aimed at. */
    public static final double THINNEST = 0.1;
    /** How wide a character of text is to the pick, as a share of the text's size. */
    public static final double LETTER = 0.6;

    private static final double EPSILON = 1e-9;

    private RayPick() {}

    /** The smallest {@code t >= 0} where the ray meets {@code form}, or {@link #MISS}. A ray that starts inside a solid hits at 0. */
    public static double hit(ArShape.Form form, double ox, double oy, double oz, double dx, double dy, double dz) {
        return switch (form) {
            case ArShape.Box b -> box(b.x(), b.y(), b.z(), b.w() / 2, b.h() / 2, b.d() / 2, ox, oy, oz, dx, dy, dz);
            case ArShape.Block b -> box(b.x(), b.y(), b.z(), 0.5, 0.5, 0.5, ox, oy, oz, dx, dy, dz);
            case ArShape.Item i -> box(i.x(), i.y(), i.z(), i.size() / 2, i.size() / 2, i.size() / 2, ox, oy, oz, dx, dy, dz);
            case ArShape.Text t -> {
                double half = Math.max(t.size(), t.plain().length() * t.size() * LETTER) / 2;
                yield box(t.x(), t.y(), t.z(), half, t.size() / 2, half, ox, oy, oz, dx, dy, dz);
            }
            case ArShape.Sphere s -> sphere(s.x(), s.y(), s.z(), s.r(), ox, oy, oz, dx, dy, dz);
            case ArShape.Cylinder c -> cylinder(c, ox, oy, oz, dx, dy, dz);
            case ArShape.Line l -> capsule(l.x(), l.y(), l.z(), l.x2(), l.y2(), l.z2(), Math.max(THINNEST, l.width()) / 2, ox, oy, oz, dx, dy, dz);
            case ArShape.Mesh m -> mesh(m.triangles(), ox, oy, oz, dx, dy, dz);
            // A flat panel: a box as thin as the thinnest line, so a look along its face still finds it.
            case ArShape.Feed f -> box(f.x(), f.y(), f.z(), f.w() / 2, f.h() / 2, THINNEST / 2, ox, oy, oz, dx, dy, dz);
        };
    }

    /** The slab test for a box centred on {@code c} with half sizes {@code h}. */
    static double box(double cx, double cy, double cz, double hx, double hy, double hz,
            double ox, double oy, double oz, double dx, double dy, double dz) {
        double near = 0;
        double far = Double.POSITIVE_INFINITY;
        double[] o = {ox - cx, oy - cy, oz - cz};
        double[] d = {dx, dy, dz};
        double[] h = {hx, hy, hz};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(d[axis]) < EPSILON) {
                if (Math.abs(o[axis]) > h[axis]) {
                    return MISS;
                }
                continue;
            }
            double a = (-h[axis] - o[axis]) / d[axis];
            double b = (h[axis] - o[axis]) / d[axis];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
            if (near > far) {
                return MISS;
            }
        }
        return near;
    }

    static double sphere(double cx, double cy, double cz, double r, double ox, double oy, double oz, double dx, double dy, double dz) {
        double px = ox - cx;
        double py = oy - cy;
        double pz = oz - cz;
        double a = dx * dx + dy * dy + dz * dz;
        double b = px * dx + py * dy + pz * dz;
        double c = px * px + py * py + pz * pz - r * r;
        if (c <= 0) {
            return 0;
        }
        if (a < EPSILON || b >= 0) {
            return MISS;
        }
        double disc = b * b - a * c;
        return disc < 0 ? MISS : (-b - Math.sqrt(disc)) / a;
    }

    private static double cylinder(ArShape.Cylinder cyl, double ox, double oy, double oz, double dx, double dy, double dz) {
        double half = cyl.h() / 2;
        double bottom = cyl.y() - half;
        double top = cyl.y() + half;
        double px = ox - cyl.x();
        double pz = oz - cyl.z();
        double r2 = cyl.r() * cyl.r();
        double best = MISS;
        // The round side.
        double a = dx * dx + dz * dz;
        double b = px * dx + pz * dz;
        double c = px * px + pz * pz - r2;
        if (c <= 0 && oy >= bottom && oy <= top) {
            return 0;
        }
        if (a > EPSILON) {
            double disc = b * b - a * c;
            if (disc >= 0) {
                double t = (-b - Math.sqrt(disc)) / a;
                double y = oy + t * dy;
                if (t >= 0 && y >= bottom && y <= top) {
                    best = t;
                }
            }
        }
        // The two flat ends.
        if (Math.abs(dy) > EPSILON) {
            for (double plane : new double[] {bottom, top}) {
                double t = (plane - oy) / dy;
                double x = px + t * dx;
                double z = pz + t * dz;
                if (t >= 0 && t < best && x * x + z * z <= r2) {
                    best = t;
                }
            }
        }
        return best;
    }

    /** A capsule from {@code a} to {@code b} of radius {@code r}: the nearest of the two end spheres and the round side between. */
    static double capsule(double ax, double ay, double az, double bx, double by, double bz, double r,
            double ox, double oy, double oz, double dx, double dy, double dz) {
        double best = Math.min(sphere(ax, ay, az, r, ox, oy, oz, dx, dy, dz), sphere(bx, by, bz, r, ox, oy, oz, dx, dy, dz));
        double ux = bx - ax;
        double uy = by - ay;
        double uz = bz - az;
        double length2 = ux * ux + uy * uy + uz * uz;
        if (length2 < EPSILON) {
            return best;
        }
        // Work across the axis: the ray's and the offset's parts square to it.
        double px = ox - ax;
        double py = oy - ay;
        double pz = oz - az;
        double dDotU = (dx * ux + dy * uy + dz * uz) / length2;
        double pDotU = (px * ux + py * uy + pz * uz) / length2;
        double qx = dx - dDotU * ux;
        double qy = dy - dDotU * uy;
        double qz = dz - dDotU * uz;
        double sx = px - pDotU * ux;
        double sy = py - pDotU * uy;
        double sz = pz - pDotU * uz;
        double a = qx * qx + qy * qy + qz * qz;
        double b = qx * sx + qy * sy + qz * sz;
        double c = sx * sx + sy * sy + sz * sz - r * r;
        if (c <= 0 && pDotU >= 0 && pDotU <= 1) {
            return 0;
        }
        if (a > EPSILON) {
            double disc = b * b - a * c;
            if (disc >= 0) {
                double t = (-b - Math.sqrt(disc)) / a;
                double along = pDotU + t * dDotU;
                if (t >= 0 && along >= 0 && along <= 1 && t < best) {
                    best = t;
                }
            }
        }
        return best;
    }

    /** Möller and Trumbore's test over each triangle, both faces. */
    static double mesh(List<Float> triangles, double ox, double oy, double oz, double dx, double dy, double dz) {
        double best = MISS;
        for (int i = 0; i + 8 < triangles.size(); i += 9) {
            double ax = triangles.get(i);
            double ay = triangles.get(i + 1);
            double az = triangles.get(i + 2);
            double e1x = triangles.get(i + 3) - ax;
            double e1y = triangles.get(i + 4) - ay;
            double e1z = triangles.get(i + 5) - az;
            double e2x = triangles.get(i + 6) - ax;
            double e2y = triangles.get(i + 7) - ay;
            double e2z = triangles.get(i + 8) - az;
            double hx = dy * e2z - dz * e2y;
            double hy = dz * e2x - dx * e2z;
            double hz = dx * e2y - dy * e2x;
            double det = e1x * hx + e1y * hy + e1z * hz;
            if (Math.abs(det) < EPSILON) {
                continue;
            }
            double inv = 1 / det;
            double sx = ox - ax;
            double sy = oy - ay;
            double sz = oz - az;
            double u = inv * (sx * hx + sy * hy + sz * hz);
            if (u < 0 || u > 1) {
                continue;
            }
            double qx = sy * e1z - sz * e1y;
            double qy = sz * e1x - sx * e1z;
            double qz = sx * e1y - sy * e1x;
            double v = inv * (dx * qx + dy * qy + dz * qz);
            if (v < 0 || u + v > 1) {
                continue;
            }
            double t = inv * (e2x * qx + e2y * qy + e2z * qz);
            if (t >= 0 && t < best) {
                best = t;
            }
        }
        return best;
    }
}
