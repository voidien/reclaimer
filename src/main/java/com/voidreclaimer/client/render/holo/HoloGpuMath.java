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
     * How strongly a light from {@code light} meets the picture's {@code up}: a mesh lit as pointing straight up, by a light turned to
     * {@code (0, this, 0)}, takes the light the frame's buffer gave each vertex, whose normal was the picture's up.
     */
    static float lightMeets(float lightX, float lightY, float lightZ, Vector3f up) {
        return lightX * up.x + lightY * up.y + lightZ * up.z;
    }
}
