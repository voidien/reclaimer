package com.voidreclaimer.client.render.holo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class HoloMeshTest {
    private static void quad(HoloMesh mesh, float x) {
        for (int i = 0; i < 4; i++) {
            mesh.addVertex(x + i, i, -i).setUv(0.5f, 0.25f);
        }
    }

    @Test
    void itRecordsVerticesAndTheirBox() {
        HoloMesh mesh = new HoloMesh();
        quad(mesh, 10f);
        assertEquals(4, mesh.vertices());
        assertArrayEquals(new float[] {10f, 0f, -3f, 13f, 3f, 0f}, mesh.box());
    }

    @Test
    void aReplayGivesTheSameVerticesThroughThePose() {
        HoloMesh mesh = new HoloMesh();
        quad(mesh, 0f);
        PoseStack pose = new PoseStack();
        pose.translate(100f, 0f, 0f);
        HoloMesh out = new HoloMesh();
        mesh.replay(pose.last(), out, 0xFF112233);
        assertEquals(4, out.vertices());
        assertEquals(100f, out.box()[0]);
        assertEquals(103f, out.box()[3]);
    }

    /** One whole vertex as the one-call write gives it. */
    private record Vertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {}

    /** Keeps the vertices written whole, in one call each, and counts every other write: a replay should make none. */
    private static final class Recorder implements VertexConsumer {
        final List<Vertex> whole = new ArrayList<>();
        int piecemeal;

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            whole.add(new Vertex(x, y, z, color, u, v, overlay, light, nx, ny, nz));
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            piecemeal++;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            piecemeal++;
            return this;
        }
    }

    @Test
    void aReplayWritesEachVertexWholeWithTheOneNormalOfItsPose() {
        HoloMesh mesh = new HoloMesh();
        quad(mesh, 2f);
        PoseStack pose = new PoseStack();
        pose.translate(5f, 6f, 7f);
        // Tipped over on its side, as no projector draws it, so the shared normal is not the plain up a forgotten transform gives.
        pose.mulPose(new Quaternionf().rotationX((float) Math.PI / 2));
        pose.scale(0.5f, 0.5f, 0.5f);
        Recorder out = new Recorder();
        mesh.replay(pose.last(), out, 0xB3B0F0FF);
        assertEquals(0, out.piecemeal, "a replay writes each vertex in the one call that BufferBuilder writes straight into memory");
        assertEquals(4, out.whole.size());
        Vector3f normal = pose.last().transformNormal(0, 1, 0, new Vector3f());
        assertEquals(1f, normal.z, 1e-6f, "the pose tips up toward +z");
        for (int i = 0; i < 4; i++) {
            Vertex vertex = out.whole.get(i);
            Vector3f at = pose.last().pose().transformPosition(2f + i, i, -i, new Vector3f());
            assertEquals(at.x, vertex.x(), 1e-5f);
            assertEquals(at.y, vertex.y(), 1e-5f);
            assertEquals(at.z, vertex.z(), 1e-5f);
            assertEquals(0xB3B0F0FF, vertex.color());
            assertEquals(0.5f, vertex.u());
            assertEquals(0.25f, vertex.v());
            assertEquals(OverlayTexture.NO_OVERLAY, vertex.overlay());
            assertEquals(LightTexture.FULL_BRIGHT, vertex.light());
            assertArrayEquals(new float[] {normal.x, normal.y, normal.z}, new float[] {vertex.nx(), vertex.ny(), vertex.nz()}, 1e-6f);
        }
        // The next frame: the miniature has turned. Its replay works the new pose's normal out afresh, never the first frame's kept over.
        PoseStack turned = new PoseStack();
        turned.mulPose(new Quaternionf().rotationZ((float) Math.PI / 2));
        Recorder next = new Recorder();
        mesh.replay(turned.last(), next, 0xB3B0F0FF);
        Vector3f turnedNormal = turned.last().transformNormal(0, 1, 0, new Vector3f());
        assertEquals(-1f, turnedNormal.x, 1e-6f, "the second pose tips up toward -x, away from the first pose's +z");
        assertEquals(4, next.whole.size());
        for (Vertex vertex : next.whole) {
            assertArrayEquals(new float[] {turnedNormal.x, turnedNormal.y, turnedNormal.z}, new float[] {vertex.nx(), vertex.ny(), vertex.nz()}, 1e-6f,
                    "a second replay with a turned pose carries that pose's normal");
        }
    }

    @Test
    void aFullMeshStopsAtAWholeQuad() {
        HoloMesh mesh = new HoloMesh();
        for (int i = 0; i < HoloMesh.MAX_VERTICES / 4 + 50; i++) {
            quad(mesh, i);
        }
        assertEquals(HoloMesh.MAX_VERTICES, mesh.vertices());
        assertEquals(0, mesh.vertices() % 4);
    }
}
