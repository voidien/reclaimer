package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
    private static final int SEGMENTS = 128;
    private static final int RINGS = 10;
    /** The disk's tilt from the hole's level plane, so a viewer level with the hole still sees its face a little. */
    private static final float TILT = (float) Math.toRadians(4);

    /** The far plane of the frame being drawn, for {@link FarSize#squeeze}. Render thread only. */
    private static float far = Float.MAX_VALUE;

    private BlackHoleLook() {}

    /**
     * Draws one black hole: its middle {@code c} from the camera and its shadow's radius {@code r}, the camera's {@code left} and
     * {@code up}, at {@code time} seconds of game time, each point past two render distances pulled in toward {@code far}, the far plane
     * ({@link FarSize#depth}). Nothing of it writes depth: far pieces, then the shadow, then the near pieces. Its own batches end here.
     */
    static void draw(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vector3f c, float r, Vector3f left, Vector3f up, double time, float far) {
        BlackHoleLook.far = far;
        Vector3f view = new Vector3f(c).normalize();
        // The disk's plane: level, tilted a little about x.
        Vector3f diskU = new Vector3f(1, 0, 0);
        Vector3f diskV = new Vector3f(0, Mth.sin(TILT), Mth.cos(TILT));
        Vector3f normal = new Vector3f(diskU).cross(diskV).normalize();
        // On screen, the disk's normal points to where the bent arcs are brightest (over and under the shadow).
        Vector3f screenNormal = new Vector3f(normal).sub(new Vector3f(view).mul(normal.dot(view)));
        if (screenNormal.lengthSquared() < 1e-6f) {
            screenNormal.set(up);
        }
        screenNormal.normalize();

        // Behind everything: the bent image of the far side, then the disk's far half.
        VertexConsumer glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        arcs(glow, pose, c, r, left, up, screenNormal, time);
        disk(glow, pose, c, r, diskU, diskV, view, time, false);
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
        // The shadow, which hides the far half.
        VertexConsumer dark = buffers.getBuffer(BlackHoleRenderTypes.SHADOW);
        billboardRing(dark, pose, c, left, up, 0f, r * RING_INNER, 0f, 0f, 0f, 1f);
        buffers.endBatch(BlackHoleRenderTypes.SHADOW);
        // In front of it: the photon ring and the disk's near half.
        glow = buffers.getBuffer(BlackHoleRenderTypes.GLOW);
        billboardRing(glow, pose, c, left, up, r * RING_INNER, r * RING_OUTER, 1.0f, 0.86f, 0.62f, 0.9f);
        disk(glow, pose, c, r, diskU, diskV, view, time, true);
        buffers.endBatch(BlackHoleRenderTypes.GLOW);
    }

    /** The disk's colour by radius: white-gold at its hot inner edge to a dim red at its outer edge. */
    private static float[] heat(float share) {
        float t = Mth.clamp(share, 0f, 1f);
        return new float[] {Mth.lerp(t, 1.0f, 0.55f), Mth.lerp(t, 0.82f, 0.16f), Mth.lerp(t, 0.55f, 0.04f)};
    }

    /** How bright a piece of the disk at {@code angle} and {@code share} of the way out is: streaks that swirl inward, and the approaching side brighter. */
    private static float brightness(float angle, float share, double time, float approach) {
        float swirl = BlackHoleShape.swirl(angle, share, time);
        float fade = (1f - share) * (1f - share) * 0.85f + 0.15f * (1f - share);
        float doppler = 0.55f + 0.45f * approach;
        return swirl * fade * doppler;
    }

    /** One half of the disk: the far half ({@code near} false) or the near one, by which side of the hole's centre each piece lies. */
    private static void disk(VertexConsumer out, Matrix4f pose, Vector3f c, float r, Vector3f u, Vector3f v, Vector3f view, double time, boolean near) {
        Vector3f spin = new Vector3f(u).cross(v).normalize();
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS, mid = (a0 + a1) / 2;
            Vector3f middle = point(new Vector3f(), u, v, mid, 1f);
            boolean isNear = middle.dot(view) < 0;
            if (isNear != near) {
                continue;
            }
            // Moving with the disk's spin, toward the viewer or away.
            Vector3f motion = new Vector3f(spin).cross(middle).normalize();
            float approach = -motion.dot(view);
            for (int j = 0; j < RINGS; j++) {
                float s0 = (float) j / RINGS, s1 = (float) (j + 1) / RINGS;
                float r0 = r * Mth.lerp(s0, DISK_INNER, DISK_OUTER), r1 = r * Mth.lerp(s1, DISK_INNER, DISK_OUTER);
                float b0 = 1.9f * brightness(mid, s0, time, approach), b1 = 1.9f * brightness(mid, s1, time, approach);
                float[] h0 = heat(s0), h1 = heat(s1);
                vertex(out, pose, c, point(new Vector3f(), u, v, a0, r0), h0, b0);
                vertex(out, pose, c, point(new Vector3f(), u, v, a0, r1), h1, b1);
                vertex(out, pose, c, point(new Vector3f(), u, v, a1, r1), h1, b1);
                vertex(out, pose, c, point(new Vector3f(), u, v, a1, r0), h0, b0);
            }
        }
    }

    /** The bent image of the disk's far side: a ring facing the camera, brightest along the disk's normal as seen on screen. */
    private static void arcs(VertexConsumer out, Matrix4f pose, Vector3f c, float r, Vector3f left, Vector3f up, Vector3f screenNormal, double time) {
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS, mid = (a0 + a1) / 2;
            Vector3f dir = new Vector3f(left).mul(Mth.cos(mid)).add(new Vector3f(up).mul(Mth.sin(mid)));
            float over = Math.abs(dir.dot(screenNormal));
            float weight = 0.12f + 0.88f * over * over * over * over;
            for (int j = 0; j < 4; j++) {
                float s0 = j / 4f, s1 = (j + 1) / 4f;
                float rr0 = r * Mth.lerp(s0, ARC_INNER, ARC_OUTER), rr1 = r * Mth.lerp(s1, ARC_INNER, ARC_OUTER);
                float edge0 = (1f - s0) * (1f - s0), edge1 = (1f - s1) * (1f - s1);
                float b0 = weight * edge0 * 1.5f, b1 = weight * edge1 * 1.5f;
                float[] h0 = heat(s0 * 0.4f), h1 = heat(s1 * 0.4f);
                vertex(out, pose, c, screenPoint(left, up, a0, rr0), h0, b0);
                vertex(out, pose, c, screenPoint(left, up, a0, rr1), h1, b1);
                vertex(out, pose, c, screenPoint(left, up, a1, rr1), h1, b1);
                vertex(out, pose, c, screenPoint(left, up, a1, rr0), h0, b0);
            }
        }
    }

    /** A flat ring (or a disc, from 0) facing the camera, in one colour. */
    private static void billboardRing(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f left, Vector3f up, float inner, float outer,
                                      float red, float green, float blue, float alpha) {
        float[] colour = {red, green, blue};
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS;
            vertex(out, pose, c, screenPoint(left, up, a0, inner), colour, alpha);
            vertex(out, pose, c, screenPoint(left, up, a0, outer), colour, alpha);
            vertex(out, pose, c, screenPoint(left, up, a1, outer), colour, alpha);
            vertex(out, pose, c, screenPoint(left, up, a1, inner), colour, alpha);
        }
    }

    private static Vector3f point(Vector3f into, Vector3f u, Vector3f v, float angle, float distance) {
        return into.set(u).mul(Mth.cos(angle) * distance).add(new Vector3f(v).mul(Mth.sin(angle) * distance));
    }

    private static Vector3f screenPoint(Vector3f left, Vector3f up, float angle, float distance) {
        return new Vector3f(left).mul(Mth.cos(angle) * distance).add(new Vector3f(up).mul(Mth.sin(angle) * distance));
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vector3f c, Vector3f offset, float[] colour, float alpha) {
        float x = c.x + offset.x, y = c.y + offset.y, z = c.z + offset.z;
        float k = (float) FarSize.squeeze(Math.sqrt(x * x + y * y + z * z), far);
        out.addVertex(pose, x * k, y * k, z * k).setColor(colour[0], colour[1], colour[2], Mth.clamp(alpha, 0f, 1f));
    }
}
