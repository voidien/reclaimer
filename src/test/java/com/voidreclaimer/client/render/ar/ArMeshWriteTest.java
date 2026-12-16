package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * A kept AR mesh's vertices written straight into memory ({@link ArMeshes#write}, the {@code ar-cache-rebuilds} PR): the same bytes a
 * {@code BufferBuilder} wrote for {@code addVertex(x, y, z).setColor(red * light, green * light, blue * light, alpha)}, so the look is the same.
 */
class ArMeshWriteTest {
    @Test
    void theLayoutIsPositionColour() {
        assertEquals(DefaultVertexFormat.POSITION_COLOR.getVertexSize(), ArMeshes.STRIDE);
        assertEquals(DefaultVertexFormat.POSITION_COLOR.getOffset(VertexFormatElement.COLOR), ArMeshes.COLOUR);
    }

    @Test
    void eachVertexIsItsPlaceAndItsTrianglesShadedColour() {
        int colour = 0x3366CC;
        float alpha = 0.7f;
        Matrix4f draw = new Matrix4f().translation(10, 20, 30).scale(2);
        float[] mesh = ArMeshes.SPHERE;
        int vertices = ArMeshes.triangles(mesh) * 3;
        int at = 32;
        ByteBuffer out = ByteBuffer.allocate(at + vertices * ArMeshes.STRIDE + 16).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(vertices, ArMeshes.write(out, at, mesh, draw, colour, alpha, new Vector3f()));
        float[] shade = ArMeshes.shade(mesh);
        Vector3f place = new Vector3f();
        for (int v = 0; v < vertices; v++) {
            int base = at + v * ArMeshes.STRIDE;
            draw.transformPosition(mesh[v * 3], mesh[v * 3 + 1], mesh[v * 3 + 2], place);
            assertEquals(place.x, out.getFloat(base), "x of vertex " + v);
            assertEquals(place.y, out.getFloat(base + 4), "y of vertex " + v);
            assertEquals(place.z, out.getFloat(base + 8), "z of vertex " + v);
            float light = shade[v / 3];
            // What VertexConsumer.setColor(float, float, float, float) gives: each channel times 255, cut, as a byte.
            assertEquals((byte) (int) (0x33 / 255f * light * 255.0F), out.get(base + 12), "red of vertex " + v);
            assertEquals((byte) (int) (0x66 / 255f * light * 255.0F), out.get(base + 13), "green of vertex " + v);
            assertEquals((byte) (int) (0xCC / 255f * light * 255.0F), out.get(base + 14), "blue of vertex " + v);
            assertEquals((byte) (int) (alpha * 255.0F), out.get(base + 15), "alpha of vertex " + v);
        }
        for (int i = 0; i < at; i++) {
            assertEquals(0, out.get(i), "nothing written before the start");
        }
        for (int i = at + vertices * ArMeshes.STRIDE; i < out.capacity(); i++) {
            assertEquals(0, out.get(i), "nothing written past the end");
        }
    }
}
