package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.blackhole.BlackHoleDisk;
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
    /** The bent image of the far side, hugging the shadow. */
    private static final float ARC_INNER = 1.05f;
    private static final float ARC_OUTER = 2.3f;
    /** The thin ring of light that went round the hole. */
    private static final float RING_INNER = 1.0f;
    private static final float RING_OUTER = 1.05f;
    private static final int SEGMENTS = BlackHoleShape.SEGMENTS;
    private static final int RINGS = BlackHoleShape.RINGS;
    private static final int ARC_RINGS = BlackHoleShape.ARC_RINGS;
    /** Round the hole, at each piece's edge: built once. */
    private static final float[] COS = new float[SEGMENTS + 1], SIN = new float[SEGMENTS + 1];
    /** Colour by band, red, green and blue in turn: the disk's, and the bent image's (the hot inner part of the same scale). */
    private static final float[] DISK_HEAT = new float[(RINGS + 1) * 3], ARC_HEAT = new float[(ARC_RINGS + 1) * 3];
    private static final float[] SHADOW = {0f, 0f, 0f}, RING = {1.0f, 0.86f, 0.62f};

    static {
        for (int k = 0; k <= SEGMENTS; k++) {
            double angle = 2 * Math.PI * k / SEGMENTS;
            COS[k] = (float) Math.cos(angle);
            SIN[k] = (float) Math.sin(angle);
        }
        for (int j = 0; j <= RINGS; j++) {
            for (int ch = 0; ch < 3; ch++) {
                DISK_HEAT[j * 3 + ch] = BlackHoleShape.heat((float) j / RINGS, ch);
            }
        }
        for (int j = 0; j <= ARC_RINGS; j++) {
            for (int ch = 0; ch < 3; ch++) {
                ARC_HEAT[j * 3 + ch] = BlackHoleShape.heat(0.4f * j / ARC_RINGS, ch);
            }
        }
    }

    /**
     * What one frame works with, kept between frames so a look makes no garbage: the disk's brightness at each vertex and the frame's
     * far plane, for {@link FarSize#squeeze}. Render thread only.
     */
    private static final float[] GLOW = new float[(SEGMENTS + 1) * (RINGS + 1)];
    private static float far = Float.MAX_VALUE;
    /** This black hole's disk axes ({@link BlackHoleDisk}), for the frame being drawn. Render thread only. */
    private static float ux, uy, uz, vx, vy, vz;

    private BlackHoleLook() {}

    /**
     * Draws one black hole: its middle {@code c} from the camera and its shadow's radius {@code r}, the camera's {@code left} and
     * {@code up}, at {@code time} seconds of game time, each point past two render distances pulled in toward {@code far}, the far plane
     * ({@link FarSize#depth}). Nothing of it writes depth: far pieces, then the shadow, then the near pieces. Its own batches end here.
     */
    static void draw(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vector3f c, float r, BlackHoleDisk disk, Vector3f left, Vector3f up,
                     double time, float far) {
        BlackHoleLook.far = far;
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
        float nx = (float) disk.nx(), ny = (float) disk.ny(), nz = (float) disk.nz();
        float normalView = nx * viewX + ny * viewY + nz * viewZ;
        float snX = nx - normalView * viewX, snY = ny - normalView * viewY, snZ = nz - normalView * viewZ;
        float leftNormal = snX * left.x + snY * left.y + snZ * left.z, upNormal = snX * up.x + snY * up.y + snZ * up.z;
        BlackHoleShape.diskBrightness(GLOW, time, uView, vView);

        // Behind everything: the bent image of the far side, then the disk's far half.
        VertexConsumer glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        arcs(glow, pose, c, r, left, up, leftNormal, upNormal);
        disk(glow, pose, c, r, uView, vView, false);
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
        // The shadow, which hides the far half.
        VertexConsumer dark = buffers.getBuffer(BlackHoleRenderTypes.SHADOW);
        billboardRing(dark, pose, c, left, up, 0f, r * RING_INNER, SHADOW, 1f);
        buffers.endBatch(BlackHoleRenderTypes.SHADOW);
        // In front of it: the photon ring and the disk's near half.
        glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        billboardRing(glow, pose, c, left, up, r * RING_INNER, r * RING_OUTER, RING, 0.9f);
        disk(glow, pose, c, r, uView, vView, true);
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
    }

    /** One half of the disk: the far half ({@code near} false) or the near one, by which side of the hole's middle each piece lies. */
    private static void disk(VertexConsumer out, Matrix4f pose, Vector3f c, float r, float uView, float vView, boolean near) {
        for (int i = 0; i < SEGMENTS; i++) {
            float mid = (float) (Math.PI * (2 * i + 1) / SEGMENTS);
            if (BlackHoleShape.nearSide(mid, uView, vView) != near) {
                continue;
            }
            for (int j = 0; j < RINGS; j++) {
                float r0 = r * Mth.lerp((float) j / RINGS, DISK_INNER, DISK_OUTER), r1 = r * Mth.lerp((float) (j + 1) / RINGS, DISK_INNER, DISK_OUTER);
                diskVertex(out, pose, c, i, r0, j);
                diskVertex(out, pose, c, i, r1, j + 1);
                diskVertex(out, pose, c, i + 1, r1, j + 1);
                diskVertex(out, pose, c, i + 1, r0, j);
            }
        }
    }

    /** The disk at the edge {@code k} round and band edge {@code j} out, {@code radius} from the middle. */
    private static void diskVertex(VertexConsumer out, Matrix4f pose, Vector3f c, int k, float radius, int j) {
        float a = COS[k] * radius, b = SIN[k] * radius;
        float x = ux * a + vx * b, y = uy * a + vy * b, z = uz * a + vz * b;
        vertex(out, pose, c.x + x, c.y + y, c.z + z, DISK_HEAT, j, GLOW[k * (RINGS + 1) + j]);
    }

    /** The bent image of the disk's far side: a ring facing the camera, brightest along the disk's normal as seen on screen. */
    private static void arcs(VertexConsumer out, Matrix4f pose, Vector3f c, float r, Vector3f left, Vector3f up, float leftNormal, float upNormal) {
        for (int i = 0; i < SEGMENTS; i++) {
            float weight0 = BlackHoleShape.arcWeight((float) (2 * Math.PI * i / SEGMENTS), leftNormal, upNormal);
            float weight1 = BlackHoleShape.arcWeight((float) (2 * Math.PI * (i + 1) / SEGMENTS), leftNormal, upNormal);
            for (int j = 0; j < ARC_RINGS; j++) {
                float s0 = (float) j / ARC_RINGS, s1 = (float) (j + 1) / ARC_RINGS;
                float rr0 = r * Mth.lerp(s0, ARC_INNER, ARC_OUTER), rr1 = r * Mth.lerp(s1, ARC_INNER, ARC_OUTER);
                float edge0 = (1f - s0) * (1f - s0) * 1.5f, edge1 = (1f - s1) * (1f - s1) * 1.5f;
                screenVertex(out, pose, c, left, up, i, rr0, ARC_HEAT, j, weight0 * edge0);
                screenVertex(out, pose, c, left, up, i, rr1, ARC_HEAT, j + 1, weight0 * edge1);
                screenVertex(out, pose, c, left, up, i + 1, rr1, ARC_HEAT, j + 1, weight1 * edge1);
                screenVertex(out, pose, c, left, up, i + 1, rr0, ARC_HEAT, j, weight1 * edge0);
            }
        }
    }

    /** A flat ring (or a disc, from 0) facing the camera, in one colour. */
    private static void billboardRing(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float inner, float outer,
                                      float[] colour, float alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            screenVertex(out, pose, c, left, up, i, inner, colour, 0, alpha);
            screenVertex(out, pose, c, left, up, i, outer, colour, 0, alpha);
            screenVertex(out, pose, c, left, up, i + 1, outer, colour, 0, alpha);
            screenVertex(out, pose, c, left, up, i + 1, inner, colour, 0, alpha);
        }
    }

    /** A point facing the camera, at the edge {@code k} round and {@code distance} from the middle, coloured by entry {@code band} of {@code colours}. */
    private static void screenVertex(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, int k, float distance,
                                     float[] colours, int band, float alpha) {
        float a = COS[k] * distance, b = SIN[k] * distance;
        vertex(out, pose, c.x + left.x * a + up.x * b, c.y + left.y * a + up.y * b, c.z + left.z * a + up.z * b, colours, band, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, float x, float y, float z, float[] colours, int band, float alpha) {
        float k = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), far);
        out.addVertex(pose, x * k, y * k, z * k)
                .setColor(colours[band * 3], colours[band * 3 + 1], colours[band * 3 + 2], Mth.clamp(alpha, 0f, 1f));
    }
}
