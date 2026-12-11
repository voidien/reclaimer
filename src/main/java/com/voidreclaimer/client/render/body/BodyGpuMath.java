package com.voidreclaimer.client.render.body;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * The sums of drawing a body part from its mesh on the graphics card ({@link BodyGpuParts}), kept apart from the drawing so they can be
 * tested without a game.
 */
final class BodyGpuMath {
    private BodyGpuMath() {}

    /**
     * The frame's light direction {@code (x, y, z)} as the part's own coordinates see it: a mesh keeps its normals as the part's model
     * gives them, and the frame's buffer would have turned each by {@code normal} (the part's pose's normal matrix) before the shader
     * lit it. A normal {@code n} turned meets the light as {@code n} meets the light turned back, {@code normal}'s transpose times it, for
     * a pose that turns, mirrors and scales alike on every axis (a part's always does: the body's scale, a mirrored socket, a mount's
     * scale); its length is set to one again, as the shader takes it.
     */
    static Vector3f lightInPart(Matrix3f normal, float x, float y, float z) {
        Vector3f turned = normal.transformTranspose(new Vector3f(x, y, z));
        float length = turned.length();
        return length < 1e-6f ? turned : turned.div(length);
    }

    /** {@code argb} as the shader's colour, red, green, blue, alpha from 0 to 1. */
    static float[] colour(int argb) {
        return new float[] {(argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f};
    }
}
