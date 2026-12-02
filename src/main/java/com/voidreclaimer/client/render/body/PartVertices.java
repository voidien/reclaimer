package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * A body part's vertices as its base pass writes them, so its accent pass can be drawn from them instead of posing the model
 * a second time through GeckoLib. The two passes share every position, texture coordinate, overlay and normal: only the
 * texture (the render type), the colour and the light differ, and those are the same for the whole part. Each vertex goes on
 * to the base buffer in the same one call it came in, so the base pass keeps {@code BufferBuilder}'s fast path, and is kept
 * already posed, so the replay puts it through no matrix.
 *
 * <p>One instance is shared by every part on the render thread: {@link #begin} clears it for the next part. A vertex written
 * piecemeal ({@code addVertex(x, y, z)} and then its elements) is passed on as it came but not kept, and the recording is then
 * not {@link #whole}: the caller draws that part's accent the old way.
 */
final class PartVertices implements VertexConsumer {
    /** x, y, z, u, v and the normal's x, y, z of each vertex. */
    private static final int FLOATS = 8;

    private float[] floats = new float[FLOATS * 256];
    private int[] overlays = new int[256];
    private int count;
    private boolean whole;
    private VertexConsumer target;

    /** Starts recording a part, every write going on to {@code target}; whatever an earlier part left is dropped. */
    VertexConsumer begin(VertexConsumer target) {
        this.target = target;
        count = 0;
        whole = true;
        return this;
    }

    /** Stops passing writes on; the vertices stay for {@link #replay}. */
    void end() {
        target = null;
    }

    /** Whether every vertex since {@link #begin} came in the one whole-vertex call, so {@link #replay} draws the part entire. */
    boolean whole() {
        return whole;
    }

    /** How many vertices were kept since {@link #begin}. */
    int vertices() {
        return count;
    }

    /** Writes every kept vertex to {@code out} again, in the order it came, with {@code colour} and {@code light} in place of its own. */
    void replay(VertexConsumer out, int colour, int light) {
        float[] f = floats;
        for (int i = 0; i < count; i++) {
            int at = i * FLOATS;
            out.addVertex(f[at], f[at + 1], f[at + 2], colour, f[at + 3], f[at + 4], overlays[i], light, f[at + 5], f[at + 6], f[at + 7]);
        }
    }

    @Override
    public void addVertex(float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        target.addVertex(x, y, z, colour, u, v, overlay, light, nx, ny, nz);
        if (count == overlays.length) {
            overlays = java.util.Arrays.copyOf(overlays, count * 2);
            floats = java.util.Arrays.copyOf(floats, count * 2 * FLOATS);
        }
        int at = count * FLOATS;
        float[] f = floats;
        f[at] = x;
        f[at + 1] = y;
        f[at + 2] = z;
        f[at + 3] = u;
        f[at + 4] = v;
        f[at + 5] = nx;
        f[at + 6] = ny;
        f[at + 7] = nz;
        overlays[count] = overlay;
        count++;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        whole = false;
        target.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        whole = false;
        target.setColor(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        whole = false;
        target.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        whole = false;
        target.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        whole = false;
        target.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        whole = false;
        target.setNormal(x, y, z);
        return this;
    }
}
