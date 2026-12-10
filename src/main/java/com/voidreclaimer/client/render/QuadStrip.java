package com.voidreclaimer.client.render;

/**
 * Writes ribbons of quads as one triangle strip, for a look that draws thousands of quads a frame (the black hole's disk, its bent arcs
 * and rings, {@link BlackHoleLook}): a ribbon of {@code n} quads costs {@code 2 (n + 1)} vertices rather than {@code 4 n}, and two
 * ribbons are joined by two repeated vertices, whose triangles have no area. The triangles are the quads' own: a quad written for
 * {@code QUADS} as {@code v0 v1 v2 v3} is drawn as {@code (v0, v1, v2)} and {@code (v2, v3, v0)}, so a ribbon is given as its edges'
 * pairs, each edge's {@code v1}-side point first ({@link #pair}), and each quad keeps its {@code v0}-{@code v2} diagonal: the same
 * triangles, the same colours across them. The look's render types draw both faces, so a strip's turning order does not matter.
 * Allocation free; one writer per thread.
 */
public final class QuadStrip {
    /** Where the vertices go, in order: a position and a packed colour ({@code setColor(int)}'s ARGB). */
    @FunctionalInterface
    public interface Out {
        void put(float x, float y, float z, int argb);
    }

    private Out out;
    /** Whether a vertex has been written since {@link #begin}, and whether the next pair starts a new ribbon. */
    private boolean any;
    private boolean fresh;
    private float lastX, lastY, lastZ;
    private int lastArgb;
    private int vertices;

    /** Starts a strip written to {@code out}: the strip's render type's batch must be open, and ended after the last ribbon. */
    public void begin(Out out) {
        this.out = out;
        any = false;
        fresh = true;
        vertices = 0;
    }

    /** Starts a new ribbon: the next {@link #pair} is its first edge. */
    public void ribbon() {
        fresh = true;
    }

    /**
     * The next edge of the ribbon: {@code (x1, y1, z1)} is the point a {@code QUADS} quad would write second and third ({@code v1}
     * at its first edge, {@code v2} at its second), {@code (x0, y0, z0)} the one it writes first and fourth ({@code v0}, {@code v3}).
     */
    public void pair(float x1, float y1, float z1, int argb1, float x0, float y0, float z0, int argb0) {
        if (fresh) {
            if (any) {
                // Two repeats join the ribbons: the last vertex again, then the new ribbon's first twice.
                put(lastX, lastY, lastZ, lastArgb);
                put(x1, y1, z1, argb1);
            }
            fresh = false;
        }
        put(x1, y1, z1, argb1);
        put(x0, y0, z0, argb0);
    }

    /** The vertices written since {@link #begin}, joins included. */
    public int vertices() {
        return vertices;
    }

    private void put(float x, float y, float z, int argb) {
        out.put(x, y, z, argb);
        lastX = x;
        lastY = y;
        lastZ = z;
        lastArgb = argb;
        any = true;
        vertices++;
    }

    /** The colour, each channel 0 to 1, packed as {@code setColor(int)} takes it, rounded as vanilla's {@code setColor(float, ...)} does. */
    public static int argb(float red, float green, float blue, float alpha) {
        return (int) (alpha * 255.0F) << 24 | ((int) (red * 255.0F) & 0xFF) << 16 | ((int) (green * 255.0F) & 0xFF) << 8
                | ((int) (blue * 255.0F) & 0xFF);
    }
}
