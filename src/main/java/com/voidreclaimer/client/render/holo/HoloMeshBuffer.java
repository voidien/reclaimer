package com.voidreclaimer.client.render.holo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A ship hologram's mesh kept on the graphics card ({@link HoloMesh#gpu}): its vertices go up once, white and lit from straight above in the
 * mesh's own coordinates, and each draw only sends the order its quads are drawn in, far to near from where the camera stands, as the
 * frame's buffer sorts a see-through render type's quads. The tint goes in as the shader's colour, and the light as the two light
 * directions turned so that straight up meets them as the picture's up does: the same colour, light and order the frame's buffer gave
 * each vertex, without writing every vertex every frame.
 */
final class HoloMeshBuffer implements AutoCloseable {
    private final VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
    @Nullable
    private final MeshData.SortState sort;
    private final ByteBufferBuilder indices;
    /** The mesh's middle, in its own coordinates. */
    private final Vector3f middle;
    /** Where the camera stood, in the mesh's coordinates, when its quads were last sorted; null before the first. */
    @Nullable
    private Vector3f sortedAt;

    private HoloMeshBuffer(HoloMesh mesh) {
        float[] values = mesh.values();
        int vertices = mesh.vertices();
        float[] box = mesh.box();
        this.middle = new Vector3f((box[0] + box[3]) / 2f, (box[1] + box[4]) / 2f, (box[2] + box[5]) / 2f);
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(vertices * DefaultVertexFormat.NEW_ENTITY.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            for (int i = 0; i < vertices * HoloMesh.STRIDE; i += HoloMesh.STRIDE) {
                builder.addVertex(values[i], values[i + 1], values[i + 2], 0xFFFFFFFF, values[i + 3], values[i + 4], OverlayTexture.NO_OVERLAY,
                        LightTexture.FULL_BRIGHT, 0f, 1f, 0f);
            }
            MeshData data = builder.buildOrThrow();
            this.indices = new ByteBufferBuilder(vertices / 4 * 6 * 4);
            this.sort = data.sortQuads(indices, VertexSorting.DISTANCE_TO_ORIGIN);
            buffer.bind();
            buffer.upload(data);
            VertexBuffer.unbind();
        }
    }

    /** The mesh's buffer, made on the render thread. */
    static HoloMeshBuffer of(HoloMesh mesh) {
        RenderSystem.assertOnRenderThread();
        return new HoloMeshBuffer(mesh);
    }

    /**
     * Draws it as {@code type} draws a see-through quad: {@code modelView} takes the mesh's coordinates to the camera's, {@code up} is the
     * picture's up as the frame's buffer turned it for the light, {@code argb} the tint.
     */
    void draw(RenderType type, Matrix4f modelView, Matrix4f pose, Vector3f up, int argb) {
        type.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader == null) {
            type.clearRenderState();
            return;
        }
        buffer.bind();
        if (sort != null) {
            // Far to near from the camera, found in the mesh's own coordinates: the same order the distances in the camera's give, for a
            // pose that scales alike on every axis. Sorted again only once the camera has moved a little in those coordinates
            // (HoloGpuMath.resortDue): a sort of every quad each frame was most of a frame with a few big pictures (perf-1212b).
            Vector3f camera = HoloGpuMath.cameraInMesh(pose);
            if (HoloGpuMath.resortDue(sortedAt, camera, middle)) {
                ByteBufferBuilder.Result order = sort.buildSortedIndexBuffer(indices, VertexSorting.byDistance(camera));
                if (order != null) {
                    buffer.uploadIndexBuffer(order);
                }
                sortedAt = camera;
            }
        }
        shader.setDefaultUniforms(VertexFormat.Mode.QUADS, modelView, RenderSystem.getProjectionMatrix(), Minecraft.getInstance().getWindow());
        if (shader.COLOR_MODULATOR != null) {
            shader.COLOR_MODULATOR.set((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f);
        }
        turnLight(shader.LIGHT0_DIRECTION, up);
        turnLight(shader.LIGHT1_DIRECTION, up);
        shader.apply();
        buffer.draw();
        shader.clear();
        VertexBuffer.unbind();
        type.clearRenderState();
    }

    /** A light the mesh's straight-up normal meets as the picture's {@code up} meets the light given. */
    private static void turnLight(@Nullable com.mojang.blaze3d.shaders.Uniform light, Vector3f up) {
        if (light == null) {
            return;
        }
        java.nio.FloatBuffer given = light.getFloatBuffer();
        light.set(0f, HoloGpuMath.lightMeets(given.get(0), given.get(1), given.get(2), up), 0f);
    }

    @Override
    public void close() {
        buffer.close();
        indices.close();
    }
}
