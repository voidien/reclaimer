package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.IrisShape;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An Iris Hatch's blades at one openness, ready to draw ({@link IrisHatchRenderer}): each blade polygon of {@link IrisShape#blades} as a
 * fan of triangles, each written as a quad whose last corner is its third again, with every corner's point in the door's square, its shade
 * and where it falls on the blade texture (out from the middle, and along the blade). None of that depends on the hatch, only on how far
 * open it is, so it is made once for each openness and shared: a shut or open hatch, as most are, is drawn from the same one every frame.
 */
final class IrisBladeMesh {
    /** How much darker every other blade is, so the eight read apart. */
    static final float SHADE_ODD = 0.82f;
    /** How many meshes are kept before the cache starts over: hatches mid-swing each ask for a new openness every frame. */
    static final int MOST_KEPT = 64;

    private static final Map<Integer, IrisBladeMesh> CACHE = new HashMap<>();

    /** The corners' points in the door's square, each from -1 to 1. */
    final double[] x;
    final double[] y;
    /** How far out from the middle each corner is, from 0 to 1 at the corners: the texture's u. */
    final float[] radius;
    /** How far along its blade each corner is, from 0 to 1: the texture's v. */
    final float[] along;
    final float[] shade;
    /** How many corners: four for each triangle. */
    final int corners;

    private IrisBladeMesh(int corners) {
        this.x = new double[corners];
        this.y = new double[corners];
        this.radius = new float[corners];
        this.along = new float[corners];
        this.shade = new float[corners];
        this.corners = corners;
    }

    /** The mesh at {@code openness}, from the cache when it was made before; its {@link #corners} is 0 when the hatch is fully open. */
    static IrisBladeMesh at(float openness) {
        int key = Float.floatToIntBits(openness);
        IrisBladeMesh mesh = CACHE.get(key);
        if (mesh == null) {
            if (CACHE.size() >= MOST_KEPT) {
                CACHE.clear();
            }
            mesh = of(openness);
            CACHE.put(key, mesh);
        }
        return mesh;
    }

    /** How many meshes the cache holds now. */
    static int kept() {
        return CACHE.size();
    }

    /** The mesh at {@code openness}, made anew. */
    static IrisBladeMesh of(float openness) {
        List<List<double[]>> blades = IrisShape.blades(openness);
        int corners = 0;
        for (List<double[]> polygon : blades) {
            corners += 4 * Math.max(0, polygon.size() - 2);
        }
        IrisBladeMesh mesh = new IrisBladeMesh(corners);
        double turn = Math.max(0f, Math.min(1f, openness)) * IrisShape.TWIST;
        double step = 2.0 * Math.PI / IrisShape.BLADES;
        int at = 0;
        for (int i = 0; i < blades.size(); i++) {
            List<double[]> polygon = blades.get(i);
            int blade = IrisShape.bladeOf(i);
            float shade = blade % 2 == 0 ? 1f : SHADE_ODD;
            double start = blade * step + turn;
            for (int k = 1; k + 1 < polygon.size(); k++) {
                double[][] fan = {polygon.get(0), polygon.get(k), polygon.get(k + 1), polygon.get(k + 1)};
                for (double[] p : fan) {
                    double angle = Math.atan2(p[1], p[0]) - start;
                    angle = angle - 2.0 * Math.PI * Math.floor(angle / (2.0 * Math.PI));
                    mesh.x[at] = p[0];
                    mesh.y[at] = p[1];
                    mesh.radius[at] = (float) (Math.hypot(p[0], p[1]) / IrisShape.CORNER);
                    mesh.along[at] = (float) Math.max(0.0, Math.min(1.0, angle > Math.PI ? 0.0 : angle / step));
                    mesh.shade[at] = shade;
                    at++;
                }
            }
        }
        return mesh;
    }
}
