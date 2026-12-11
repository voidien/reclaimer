package com.voidreclaimer.client.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The Orbital Computer's predicted path cut into dashes (docs/design/plans.md, "The Orbital Computer", PR (4)): along the path's points
 * ({@code space/OrbitPlot.path}), a dash, a gap as long, a dash, each as long as its distance from the eye over {@link #PER_BLOCK}, so the
 * dashes look about the same size on screen and the path is thinned with distance; fainter farther off, none past the far plane, and at
 * most {@link #MOST_DASHES}. Pure, so {@code OrbitPathDotsTest} checks it.
 */
public final class OrbitPathDots {
    /** A piece of a dash, from one point to another, at an alpha. */
    public record Dash(Vec3 from, Vec3 to, float alpha) {}

    /** The most pieces drawn in a frame. */
    public static final int MOST_DASHES = 512;
    /** A dash (and a gap) is this many times shorter than its distance from the eye. */
    static final double PER_BLOCK = 48.0;
    /** No dash nor gap is shorter than this, in blocks. */
    static final double SHORTEST = 0.5;
    static final float NEAR_ALPHA = 0.9f;
    static final float FAR_ALPHA = 0.25f;

    private OrbitPathDots() {}

    /** The dashes along {@code points} seen from {@code eye}, with the far plane {@code far} blocks off. */
    public static List<Dash> dashes(List<Vec3> points, Vec3 eye, double far) {
        List<Dash> out = new ArrayList<>();
        if (points.size() < 2 || far <= 0) {
            return out;
        }
        boolean on = true;
        double left = length(points.get(0), eye);
        for (int i = 1; i < points.size() && out.size() < MOST_DASHES; i++) {
            Vec3 a = points.get(i - 1);
            Vec3 way = points.get(i).subtract(a);
            double size = way.length();
            if (size < 1e-9) {
                continue;
            }
            Vec3 unit = way.scale(1.0 / size);
            double t = 0;
            while (t < size && out.size() < MOST_DASHES) {
                double step = Math.min(left, size - t);
                Vec3 from = a.add(unit.scale(t));
                Vec3 to = a.add(unit.scale(t + step));
                t += step;
                left -= step;
                if (on) {
                    double distance = from.add(to).scale(0.5).distanceTo(eye);
                    if (distance <= far) {
                        out.add(new Dash(from, to, alpha(distance, far)));
                    }
                }
                if (left <= 1e-9) {
                    on = !on;
                    left = length(to, eye);
                }
            }
        }
        return out;
    }

    /** A dash's (or gap's) length starting at {@code at}. */
    static double length(Vec3 at, Vec3 eye) {
        return Math.max(SHORTEST, at.distanceTo(eye) / PER_BLOCK);
    }

    /** Fainter with distance: {@link #NEAR_ALPHA} at the eye, {@link #FAR_ALPHA} at the far plane. */
    static float alpha(double distance, double far) {
        double share = Math.clamp(distance / far, 0.0, 1.0);
        return (float) (NEAR_ALPHA + (FAR_ALPHA - NEAR_ALPHA) * share);
    }
}
