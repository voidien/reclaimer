package com.voidreclaimer.client.render.holo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** A ship hologram kept on the graphics card draws its quads in the order, and with the light, the frame's buffer gave them. */
class HoloGpuMathTest {
    /** A pose as the projector makes one: from the camera to the projector, up over it, spun, scaled alike on every axis, centred. */
    private static Matrix4f pose(float spin, float scale) {
        return new Matrix4f().translate(-3.2f, -1.5f, 7.9f).translate(0.5f, 2.75f, 0.5f).rotateY((float) Math.toRadians(spin))
                .scale(scale).translate(-12f, -8f, -20f);
    }

    @Test
    void quadsSortFarToNearFromTheCameraInTheMeshAsInTheCamerasOwnCoordinates() {
        Random random = new Random(7);
        Vector3f[] centroids = new Vector3f[400];
        for (int i = 0; i < centroids.length; i++) {
            centroids[i] = new Vector3f(random.nextFloat() * 24f, random.nextFloat() * 16f, random.nextFloat() * 40f);
        }
        for (float spin : new float[] {0f, 37f, 200f}) {
            for (float scale : new float[] {0.04f, 0.1f, 1f}) {
                Matrix4f pose = pose(spin, scale);
                Vector3f[] seen = new Vector3f[centroids.length];
                for (int i = 0; i < centroids.length; i++) {
                    seen[i] = pose.transformPosition(centroids[i], new Vector3f());
                }
                int[] byFrame = VertexSorting.DISTANCE_TO_ORIGIN.sort(seen);
                int[] byMesh = VertexSorting.byDistance(HoloGpuMath.cameraInMesh(pose)).sort(centroids);
                assertArrayEquals(byFrame, byMesh, "spun " + spin + ", scaled " + scale);
            }
        }
    }

    @Test
    void theCameraInTheMeshIsWhereThePoseTakesTheCamerasOrigin() {
        Matrix4f pose = pose(90f, 0.5f);
        Vector3f camera = HoloGpuMath.cameraInMesh(pose);
        Vector3f back = pose.transformPosition(camera, new Vector3f());
        assertEquals(0f, back.length(), 1e-4f, "the camera's own place: " + back);
    }

    @Test
    void aLightMeetsTheMeshsUpAsItMetThePicturesUp() {
        float[][] lights = {{0.2f, 1f, -0.7f}, {-0.2f, 1f, 0.7f}, {0.9f, -0.1f, 0.4f}};
        Vector3f[] ups = {new Vector3f(0f, 1f, 0f), new Vector3f(0.3f, 0.9f, -0.2f).normalize(), new Vector3f(1f, 0f, 0f)};
        for (float[] light : lights) {
            for (Vector3f up : ups) {
                float met = light[0] * up.x + light[1] * up.y + light[2] * up.z;
                float meets = HoloGpuMath.lightMeets(light[0], light[1], light[2], up);
                // The mesh's normal is straight up, so the turned light (0, meets, 0) meets it by meets.
                assertEquals(met, new Vector3f(0f, meets, 0f).dot(new Vector3f(0f, 1f, 0f)), 1e-6f, "light " + light[0] + " " + light[1] + " " + light[2] + ", up " + up);
            }
        }
    }

    /** Where a level camera 30 blocks from a picture's middle stands in its mesh once the picture has spun {@code degrees}. */
    private static Vector3f spunCamera(Vector3f middle, float degrees) {
        double turn = Math.toRadians(degrees);
        return new Vector3f((float) (30.0 * Math.sin(turn)), 0f, (float) (30.0 * Math.cos(turn))).add(middle);
    }

    @Test
    void aSpinningPictureIsSortedAgainOnlyOnceItHasTurnedAboutTwoDegrees() {
        Vector3f middle = new Vector3f(12f, 8f, 20f);
        Vector3f sortedAt = spunCamera(middle, 0f);
        assertTrue(HoloGpuMath.resortDue(null, sortedAt, middle), "a mesh never sorted is sorted");
        for (float degrees : new float[] {0f, 0.17f, 1f, 1.9f}) {
            assertFalse(HoloGpuMath.resortDue(sortedAt, spunCamera(middle, degrees), middle), "sorted again after a turn of " + degrees + " degrees");
        }
        for (float degrees : new float[] {2.2f, 10f, 180f}) {
            assertTrue(HoloGpuMath.resortDue(sortedAt, spunCamera(middle, degrees), middle), "not sorted again after a turn of " + degrees + " degrees");
        }
        Vector3f nearer = new Vector3f(sortedAt).sub(middle).mul(0.95f).add(middle);
        assertTrue(HoloGpuMath.resortDue(sortedAt, nearer, middle), "not sorted again after a step a twentieth nearer");
        assertTrue(HoloGpuMath.resortDue(sortedAt, new Vector3f(middle), middle), "not sorted again with the camera at the middle");
    }
}
