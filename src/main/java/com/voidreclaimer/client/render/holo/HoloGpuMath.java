package com.voidreclaimer.client.render.holo;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The sums that let a ship hologram's mesh stay on the graphics card ({@link HoloMeshBuffer}) and draw as the frame's buffer drew it. Pure. */
final class HoloGpuMath {
    private HoloGpuMath() {}

    /**
     * Where the camera stands in the mesh's own coordinates, for {@code pose} taking them to the camera's (the camera at their origin):
     * for a pose that scales alike on every axis, the mesh's quads are as far apart from it, in order, as they are from the camera.
     */
    static Vector3f cameraInMesh(Matrix4f pose) {
        return new Matrix4f(pose).invert().transformPosition(new Vector3f());
    }

    /**
     * How far, as a share of the camera's distance from the mesh's middle, the camera may move in the mesh's own coordinates before its
     * quads are sorted again (perf-1212b): about 2 degrees of a picture's turn about its middle, so a spinning picture (1 degree a tick) is
     * sorted about once in 2 ticks rather than every frame, and its order is never more than that turn stale.
     */
    static final float RESORT_SHARE = 0.035f;

    /**
     * Whether a mesh last sorted from {@code sortedAt} (null: never) is sorted again with the camera at {@code camera}, both in the mesh's
     * own coordinates, its middle at {@code middle}: once the camera has moved more than {@link #RESORT_SHARE} of its distance from the
     * middle, so a turn, a step nearer or a step aside all count, and a camera at the middle always does.
     */
    static boolean resortDue(@javax.annotation.Nullable Vector3f sortedAt, Vector3f camera, Vector3f middle) {
        if (sortedAt == null) {
            return true;
        }
        float allowed = RESORT_SHARE * camera.distance(middle);
        return camera.distanceSquared(sortedAt) > allowed * allowed || allowed == 0f;
    }

    /**
     * How strongly a light from {@code light} meets the picture's {@code up}: a mesh lit as pointing straight up, by a light turned to
     * {@code (0, this, 0)}, takes the light the frame's buffer gave each vertex, whose normal was the picture's up.
     */
    static float lightMeets(float lightX, float lightY, float lightZ, Vector3f up) {
        return lightX * up.x + lightY * up.y + lightZ * up.z;
    }
}
