package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.blackhole.BlackHoleDisk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The full black hole look (black hole spike b, the owner's order of 2026-11-08; black holes Phase 4), like the black hole in Interstellar,
 * from plain quads with no shaders (Iris is unsupported) and nothing mixed into chunk rendering (Sodium): a black shadow, a flat accretion
 * disk round it whose near half crosses in front and far half hides behind, the bent image of the disk's far side as arcs over and under
 * the shadow, and a thin bright ring at its edge. The side of the disk turning toward the viewer is brighter. Stateless: what draws a
 * black hole ({@link DebugBlackHole}) says where and how big.
 */
public final class BlackHoleLook {
    /** The disk, in shadow radii: from just outside the bent arcs out to its faint edge. */
    private static final float DISK_INNER = 1.12f;
    private static final float DISK_OUTER = 6.5f;
    /** How far the look reaches from its middle, in shadow radii: the disk's outer edge, for culling. */
    static final float REACH = DISK_OUTER;
    /** The bent image of the far side, hugging the shadow. */
    private static final float ARC_INNER = 1.05f;
    private static final float ARC_OUTER = 2.3f;
    /** The thin ring of light that went round the hole. */
    private static final float RING_INNER = BlackHoleShape.RING_INNER;
    private static final float RING_OUTER = 1.05f;
    private static final int ARC_RINGS = BlackHoleShape.ARC_RINGS;
    /** Round the hole at each piece's edge, and the disk's colour by band (red, green and blue in turn), for each detail: built once. */
    private static final float[][] COS_BY = new float[BlackHoleShape.SEGMENTS + 1][], SIN_BY = new float[BlackHoleShape.SEGMENTS + 1][];
    private static final float[][] HEAT_BY = new float[BlackHoleShape.RINGS + 1][];
    /** The bent image's colour by band: the hot inner part of the disk's scale. */
    private static final float[] ARC_HEAT = new float[(ARC_RINGS + 1) * 3];
    private static final float[] SHADOW = {0f, 0f, 0f}, RING = {1.0f, 0.86f, 0.62f};

    static {
        for (int j = 0; j <= ARC_RINGS; j++) {
            for (int ch = 0; ch < 3; ch++) {
                ARC_HEAT[j * 3 + ch] = BlackHoleShape.heat(0.4f * j / ARC_RINGS, ch);
            }
        }
    }

    /**
     * What one frame works with, kept between frames so a look makes no garbage: the disk's brightness at each vertex, the frame's far
     * plane for {@link FarSize#squeeze}, and this black hole's detail, its tables and its disk axes ({@link BlackHoleDisk}). Render
     * thread only.
     */
    private static final float[] GLOW = new float[(BlackHoleShape.SEGMENTS + 1) * (BlackHoleShape.RINGS + 1)];
    private static float far = Float.MAX_VALUE;
    private static int segments = BlackHoleShape.SEGMENTS, rings = BlackHoleShape.RINGS;
    private static float[] cos, sin, heat;
    private static float ux, uy, uz, vx, vy, vz;
    /** This look's motes ({@link InfallMotes}): how many, whose, at what time, how big, and a scratch point and colour. Render thread. */
    private static int motes;
    private static long moteSeed;
    private static double moteTime;
    private static float moteHalf;
    private static double motePixelShare;
    private static final double[] MOTE = new double[4];
    /** Every mote's spot this frame ({@link InfallMotes#at}, four values each), worked out once for both sides. */
    private static final double[] MOTE_SPOTS = new double[InfallMotes.count(0) * 4];
    private static boolean motesPlaced;
    private static final float[] MOTE_COLOUR = new float[3];
    private static float nx, ny, nz;
    /** What every alpha drawn is scaled by: the look's strength for its light, 1 for its shadow. */
    private static float scale = 1f;
    /**
     * The strip the look's ribbons go through and where it writes (render thread); the disk's points this frame ({@link #diskGrid}), the
     * bent image's brightness at each edge round, the last point {@link #screenPoint} placed, and the draw calls of the look drawn last.
     */
    private static final QuadStrip STRIP = new QuadStrip();
    private static VertexConsumer stripOut;
    private static Matrix4f stripPose;
    private static final QuadStrip.Out TO_BUFFER = (x, y, z, argb) -> stripOut.addVertex(stripPose, x, y, z).setColor(argb);
    private static final int GRID = (BlackHoleShape.SEGMENTS + 1) * (BlackHoleShape.RINGS + 1);
    private static final float[] DISK_X = new float[GRID], DISK_Y = new float[GRID], DISK_Z = new float[GRID];
    private static final int[] DISK_ARGB = new int[GRID];
    private static final float[] ARC_WEIGHT = new float[BlackHoleShape.SEGMENTS + 1];
    private static float pointX, pointY, pointZ;
    private static int pointArgb;
    private static int calls;

    private BlackHoleLook() {}

    /**
     * Draws one black hole: its middle {@code c} from the camera and its shadow's radius {@code r}, the camera's {@code left} and
     * {@code up}, at {@code time} seconds of game time, each point past two render distances pulled in toward {@code far}, the far plane
     * ({@link FarSize#depth}). Its detail goes by its disk's size on screen, {@code pixelShare} being one pixel's height as a share of
     * the distance ({@link BlackHoleShape#fullSegments}, {@link BlackHoleShape#rings}). Nothing of it writes depth: far pieces, then the
     * shadow, then the near pieces. Its own batches end here. Gives the quads drawn.
     */
    static int draw(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vector3f c, float r, BlackHoleDisk disk, Vector3f left, Vector3f up,
                    double time, float far, double pixelShare) {
        return draw(buffers, pose, c, r, disk, left, up, time, far, pixelShare, 1f, 1f);
    }

    /**
     * As {@link #draw(MultiBufferSource.BufferSource, Matrix4f, Vector3f, float, BlackHoleDisk, Vector3f, Vector3f, double, float, double)},
     * its light at {@code strength} (0 to 1, the far disc's cross-fade into this look) and its shadow at {@code shadowAlpha} (a sight's
     * fade), so the shadow is one and the same whichever look draws it.
     */
    static int draw(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vector3f c, float r, BlackHoleDisk disk, Vector3f left, Vector3f up,
                    double time, float far, double pixelShare, float strength, float shadowAlpha) {
        BlackHoleLook.far = far;
        double pixels = pixelShare > 0 ? r * DISK_OUTER / Math.max(1e-6, c.length()) / pixelShare : 0;
        BlackHoleQuality quality = BlackHoleQuality.current();
        detail(BlackHoleShape.fullSegments(pixels, quality.detail()), BlackHoleShape.rings(pixels, quality.detail()));
        ux = (float) disk.ux();
        uy = (float) disk.uy();
        uz = (float) disk.uz();
        vx = (float) disk.vx();
        vy = (float) disk.vy();
        vz = (float) disk.vz();
        float uView = BlackHoleShape.along(c.x, c.y, c.z, ux, uy, uz), vView = BlackHoleShape.along(c.x, c.y, c.z, vx, vy, vz);
        // The disk's normal, less its part along the line of sight: on screen it points to where the bent arcs are brightest (over and
        // under the shadow), and its length is how far the disk is from face-on.
        float length = c.length();
        float viewX = length < 1e-6f ? 0f : c.x / length, viewY = length < 1e-6f ? 0f : c.y / length, viewZ = length < 1e-6f ? 1f : c.z / length;
        nx = (float) disk.nx();
        ny = (float) disk.ny();
        nz = (float) disk.nz();
        float normalView = nx * viewX + ny * viewY + nz * viewZ;
        float snX = nx - normalView * viewX, snY = ny - normalView * viewY, snZ = nz - normalView * viewZ;
        float leftNormal = snX * left.x + snY * left.y + snZ * left.z, upNormal = snX * up.x + snY * up.y + snZ * up.z;
        BlackHoleShape.diskBrightness(GLOW, segments, rings, time, uView, vView);

        float light = Mth.clamp(strength, 0f, 1f);
        // Matter spiralling in, at the full look only and once a mote is big enough to see; as many as the Particles option allows, less
        // at a lower quality.
        motes = light >= 0.999f && InfallMotes.shows(pixels / DISK_OUTER)
                ? quality.motes(InfallMotes.count(Minecraft.getInstance().options.particles().get().getId())) : 0;
        moteSeed = Double.doubleToLongBits(disk.yaw()) * 31 + disk.spin();
        moteTime = time;
        motesPlaced = false;
        moteHalf = (float) (InfallMotes.SIZE * r / 2);
        motePixelShare = pixelShare;
        // The disk and the bent image dim as the disk fills the screen, so the glow never washes the view (and the HUD) to white.
        float exposed = light * (float) BlackHoleShape.exposure(pixels, Minecraft.getInstance().getWindow().getHeight());
        if (BlackHoleShape.insideRing(length, r)) {
            // From inside the photon ring (only a creative or spectating camera gets there), the disk alone: a camera-facing shadow
            // round a point the camera is inside of is no shape at all.
            scale = exposed;
            diskGrid(c, r);
            strip(buffers, BlackHoleRenderTypes.GLOW_STRIP, pose);
            disk(uView, vView, false);
            disk(uView, vView, true);
            buffers.endBatch(BlackHoleRenderTypes.GLOW_STRIP);
            calls = 1;
            moteBatch(buffers, pose, c, r, left, up, uView, vView, false, true);
            scale = 1f;
            return segments * rings + motes;
        }
        // Behind everything: the bent image of the far side, then the disk's far half. Each part is ribbons of quads in one triangle
        // strip (QuadStrip), its motes after them in a batch of quads; the glow adds light, so its order within a part is no matter.
        scale = exposed;
        diskGrid(c, r);
        strip(buffers, BlackHoleRenderTypes.GLOW_STRIP, pose);
        arcs(c, r, left, up, leftNormal, upNormal);
        disk(uView, vView, false);
        buffers.endBatch(BlackHoleRenderTypes.GLOW_STRIP);
        calls = 3;
        moteBatch(buffers, pose, c, r, left, up, uView, vView, false, false);
        // The shadow, which hides the far half.
        scale = 1f;
        strip(buffers, BlackHoleRenderTypes.SHADOW_STRIP, pose);
        billboardRing(c, left, up, 0f, r * RING_INNER, SHADOW, shadowAlpha);
        buffers.endBatch(BlackHoleRenderTypes.SHADOW_STRIP);
        // In front of it: the photon ring, never dimmed, and the disk's near half.
        strip(buffers, BlackHoleRenderTypes.GLOW_STRIP, pose);
        scale = light;
        billboardRing(c, left, up, r * RING_INNER, r * RING_OUTER, RING, 0.9f);
        scale = exposed;
        disk(uView, vView, true);
        buffers.endBatch(BlackHoleRenderTypes.GLOW_STRIP);
        moteBatch(buffers, pose, c, r, left, up, uView, vView, true, false);
        scale = 1f;
        return BlackHoleShape.quads(segments, rings, ARC_RINGS) + motes;
    }

    /** The draw calls of the look drawn last: one for each strip and each batch of motes. */
    static int calls() {
        return calls;
    }

    /** Opens {@code type}'s batch for the strip to write to, through {@code pose}. */
    private static void strip(MultiBufferSource.BufferSource buffers, net.minecraft.client.renderer.RenderType type, Matrix4f pose) {
        stripOut = buffers.getBuffer(type);
        stripPose = pose;
        STRIP.begin(TO_BUFFER);
    }

    /** The motes on one side (both, from inside the ring) in a batch of quads of their own, when there are any. */
    private static void moteBatch(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vector3f c, float r, Vector3f left, Vector3f up,
                                  float uView, float vView, boolean near, boolean both) {
        if (motes <= 0) {
            return;
        }
        VertexConsumer glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        motes(glow, pose, c, r, left, up, uView, vView, near);
        if (both) {
            motes(glow, pose, c, r, left, up, uView, vView, true);
        }
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
        calls++;
    }

    /** The pieces round and bands out of the look drawn last. */
    static int segments() {
        return segments;
    }

    static int rings() {
        return rings;
    }

    /** Takes up {@code n} pieces round and {@code m} bands out, building their tables the first time. */
    private static void detail(int n, int m) {
        segments = n;
        rings = m;
        if (COS_BY[n] == null) {
            float[] c = new float[n + 1], s = new float[n + 1];
            for (int k = 0; k <= n; k++) {
                double angle = 2 * Math.PI * k / n;
                c[k] = (float) Math.cos(angle);
                s[k] = (float) Math.sin(angle);
            }
            COS_BY[n] = c;
            SIN_BY[n] = s;
        }
        if (HEAT_BY[m] == null) {
            float[] h = new float[(m + 1) * 3];
            for (int j = 0; j <= m; j++) {
                for (int ch = 0; ch < 3; ch++) {
                    h[j * 3 + ch] = BlackHoleShape.heat((float) j / m, ch);
                }
            }
            HEAT_BY[m] = h;
        }
        cos = COS_BY[n];
        sin = SIN_BY[n];
        heat = HEAT_BY[m];
    }

    /**
     * Every point of the disk for this frame, once: at edge {@code k} round and band edge {@code j} out, where {@link #disk} draws it
     * (pulled in toward the far plane) and its colour at the look's {@link #scale}. Each is shared by up to four quads.
     */
    private static void diskGrid(Vector3f c, float r) {
        int across = rings + 1;
        for (int j = 0; j <= rings; j++) {
            float radius = r * Mth.lerp((float) j / rings, DISK_INNER, DISK_OUTER);
            float red = heat[j * 3], green = heat[j * 3 + 1], blue = heat[j * 3 + 2];
            for (int k = 0; k <= segments; k++) {
                float a = cos[k] * radius, b = sin[k] * radius;
                float x = c.x + ux * a + vx * b, y = c.y + uy * a + vy * b, z = c.z + uz * a + vz * b;
                float squeeze = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), far);
                int at = k * across + j;
                DISK_X[at] = x * squeeze;
                DISK_Y[at] = y * squeeze;
                DISK_Z[at] = z * squeeze;
                DISK_ARGB[at] = QuadStrip.argb(red, green, blue, Mth.clamp(GLOW[at], 0f, 1f) * scale);
            }
        }
    }

    /**
     * One half of the disk: the far half ({@code near} false) or the near one, by which side of the hole's middle each piece lies. Each
     * band is a ribbon for every run of pieces on that side, from {@link #diskGrid}.
     */
    private static void disk(float uView, float vView, boolean near) {
        int across = rings + 1;
        for (int j = 0; j < rings; j++) {
            boolean running = false;
            for (int i = 0; i < segments; i++) {
                float mid = (float) (Math.PI * (2 * i + 1) / segments);
                if (BlackHoleShape.nearSide(mid, uView, vView) != near) {
                    running = false;
                    continue;
                }
                if (!running) {
                    STRIP.ribbon();
                    diskEdge(i * across + j);
                    running = true;
                }
                diskEdge((i + 1) * across + j);
            }
        }
    }

    /** One edge of a disk ribbon: band edge {@code j + 1} first, then {@code j} ({@code at} is the inner point's index). */
    private static void diskEdge(int at) {
        STRIP.pair(DISK_X[at + 1], DISK_Y[at + 1], DISK_Z[at + 1], DISK_ARGB[at + 1], DISK_X[at], DISK_Y[at], DISK_Z[at], DISK_ARGB[at]);
    }

    /** The motes on one side of the hole's middle (as {@link #disk} splits its halves), each a small square facing the camera. */
    private static void motes(VertexConsumer out, Matrix4f pose, Vector3f c, float r, Vector3f left, Vector3f up, float uView, float vView,
                              boolean near) {
        if (!motesPlaced) {
            // Each mote's spot once a frame, for both sides.
            for (int i = 0; i < motes; i++) {
                InfallMotes.at(moteSeed, i, moteTime, MOTE);
                System.arraycopy(MOTE, 0, MOTE_SPOTS, i * 4, 4);
            }
            motesPlaced = true;
        }
        for (int i = 0; i < motes; i++) {
            System.arraycopy(MOTE_SPOTS, i * 4, MOTE, 0, 4);
            float angle = (float) MOTE[1];
            if (MOTE[3] <= 0 || BlackHoleShape.nearSide(angle, uView, vView) != near) {
                continue;
            }
            float a = (float) (Math.cos(angle) * MOTE[0] * r), b = (float) (Math.sin(angle) * MOTE[0] * r), h = (float) (MOTE[2] * r);
            float x = c.x + ux * a + vx * b + nx * h, y = c.y + uy * a + vy * b + ny * h, z = c.z + uz * a + vz * b + nz * h;
            // By its own size on screen: one nearing the camera fades out rather than filling the view.
            double across = motePixelShare > 0 ? 2 * moteHalf / Math.max(1e-6, Math.sqrt(x * x + y * y + z * z)) / motePixelShare : 0;
            float alpha = (float) (MOTE[3] * InfallMotes.nearFade(across));
            if (alpha <= 0) {
                continue;
            }
            for (int ch = 0; ch < 3; ch++) {
                MOTE_COLOUR[ch] = InfallMotes.colour(MOTE[0], ch);
            }
            float lx = left.x * moteHalf, ly = left.y * moteHalf, lz = left.z * moteHalf;
            float px = up.x * moteHalf, py = up.y * moteHalf, pz = up.z * moteHalf;
            vertex(out, pose, x - lx - px, y - ly - py, z - lz - pz, MOTE_COLOUR, 0, alpha);
            vertex(out, pose, x + lx - px, y + ly - py, z + lz - pz, MOTE_COLOUR, 0, alpha);
            vertex(out, pose, x + lx + px, y + ly + py, z + lz + pz, MOTE_COLOUR, 0, alpha);
            vertex(out, pose, x - lx + px, y - ly + py, z - lz + pz, MOTE_COLOUR, 0, alpha);
        }
    }

    /** The motes of the look drawn last: 0 when it showed none. */
    static int motes() {
        return motes;
    }

    /** The bent image of the disk's far side: a ring facing the camera, brightest along the disk's normal as seen on screen. */
    private static void arcs(Vector3f c, float r, Vector3f left, Vector3f up, float leftNormal, float upNormal) {
        for (int k = 0; k <= segments; k++) {
            ARC_WEIGHT[k] = BlackHoleShape.arcWeight((float) (2 * Math.PI * k / segments), leftNormal, upNormal);
        }
        for (int j = 0; j < ARC_RINGS; j++) {
            float s0 = (float) j / ARC_RINGS, s1 = (float) (j + 1) / ARC_RINGS;
            float rr0 = r * Mth.lerp(s0, ARC_INNER, ARC_OUTER), rr1 = r * Mth.lerp(s1, ARC_INNER, ARC_OUTER);
            float edge0 = (1f - s0) * (1f - s0) * 1.5f, edge1 = (1f - s1) * (1f - s1) * 1.5f;
            STRIP.ribbon();
            for (int k = 0; k <= segments; k++) {
                screenEdge(c, left, up, k, rr1, ARC_HEAT, j + 1, ARC_WEIGHT[k] * edge1, rr0, ARC_HEAT, j, ARC_WEIGHT[k] * edge0);
            }
        }
    }

    /** A flat ring (or a disc, from 0) facing the camera, in one colour: one ribbon. */
    private static void billboardRing(Vector3f c, Vector3f left, Vector3f up, float inner, float outer, float[] colour, float alpha) {
        STRIP.ribbon();
        for (int k = 0; k <= segments; k++) {
            screenEdge(c, left, up, k, outer, colour, 0, alpha, inner, colour, 0, alpha);
        }
    }

    /**
     * One edge of a ribbon facing the camera, at the edge {@code k} round: its point {@code outer} from the middle (coloured by entry
     * {@code outerBand} of {@code outerColours}) first, then its point {@code inner} out.
     */
    private static void screenEdge(Vector3f c, Vector3f left, Vector3f up, int k, float outer, float[] outerColours, int outerBand,
                                   float outerAlpha, float inner, float[] innerColours, int innerBand, float innerAlpha) {
        screenPoint(c, left, up, k, outer, outerColours, outerBand, outerAlpha);
        float x1 = pointX, y1 = pointY, z1 = pointZ;
        int argb1 = pointArgb;
        screenPoint(c, left, up, k, inner, innerColours, innerBand, innerAlpha);
        STRIP.pair(x1, y1, z1, argb1, pointX, pointY, pointZ, pointArgb);
    }

    /** A point facing the camera, at the edge {@code k} round and {@code distance} from the middle, as drawn: into {@link #pointX}... */
    private static void screenPoint(Vector3f c, Vector3f left, Vector3f up, int k, float distance, float[] colours, int band, float alpha) {
        float a = cos[k] * distance, b = sin[k] * distance;
        float x = c.x + left.x * a + up.x * b, y = c.y + left.y * a + up.y * b, z = c.z + left.z * a + up.z * b;
        float squeeze = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), far);
        pointX = x * squeeze;
        pointY = y * squeeze;
        pointZ = z * squeeze;
        pointArgb = QuadStrip.argb(colours[band * 3], colours[band * 3 + 1], colours[band * 3 + 2], Mth.clamp(alpha, 0f, 1f) * scale);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, float x, float y, float z, float[] colours, int band, float alpha) {
        float k = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), far);
        out.addVertex(pose, x * k, y * k, z * k)
                .setColor(colours[band * 3], colours[band * 3 + 1], colours[band * 3 + 2], Mth.clamp(alpha, 0f, 1f) * scale);
    }
}
