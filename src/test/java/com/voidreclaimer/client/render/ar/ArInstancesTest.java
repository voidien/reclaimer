package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArShape;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.LinkedHashMap;
import java.util.Map;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * A kept AR layer as instances of the unit meshes ({@link ArInstances}, the {@code ar-instancing} PR): the unit table, each instance's
 * bytes, the layer's order kept, and the colour the shader makes the same bytes the kept vertices had, so the look is the same.
 */
class ArInstancesTest {
    @Test
    void theTableHoldsEveryKindsVerticesSideBySidePaddedPastEachEnd() {
        float[] table = ArInstances.unitTable();
        assertEquals(ArMeshes.triangles(ArMeshes.SPHERE) * 3, ArInstances.MOST, "the sphere is the biggest mesh");
        assertEquals(ArInstances.MOST * ArInstances.UNIT_STRIDE / Float.BYTES, table.length);
        for (int kind = 0; kind < ArInstances.MESHES.length; kind++) {
            float[] mesh = ArInstances.MESHES[kind];
            float[] shade = ArMeshes.shade(mesh);
            for (int v = 0; v < ArInstances.MOST; v++) {
                int at = (v * ArInstances.MESHES.length + kind) * ArInstances.UNIT_FLOATS;
                if (v < ArInstances.vertices(kind)) {
                    assertEquals(mesh[v * 3], table[at], "x of kind " + kind + " vertex " + v);
                    assertEquals(mesh[v * 3 + 1], table[at + 1], "y of kind " + kind + " vertex " + v);
                    assertEquals(mesh[v * 3 + 2], table[at + 2], "z of kind " + kind + " vertex " + v);
                    assertEquals(shade[v / 3], table[at + 3], "shade of kind " + kind + " vertex " + v);
                    assertTrue(table[at + 3] > 0, "a real vertex's shade is above 0");
                } else {
                    assertTrue(table[at + 3] < 0, "padding of kind " + kind + " vertex " + v);
                }
            }
        }
    }

    @Test
    void anInstanceIsItsRowsTintAndKind() {
        Matrix4f toLayer = new Matrix4f().translation(10, 20, 30).rotateXYZ(0.3f, 0.7f, 0.2f).scale(2, 3, 4);
        int at = 20;
        ByteBuffer out = ByteBuffer.allocate(at + ArInstances.STRIDE + 12).order(ByteOrder.nativeOrder());
        ArInstances.write(out, at, toLayer, 2, 0x3366CC, 0.7f);
        Vector3f place = new Vector3f();
        float[][] corners = {{0.5f, -0.5f, 0.25f}, {-1, 1, 0}, {0, 0, 1}};
        for (float[] c : corners) {
            toLayer.transformPosition(c[0], c[1], c[2], place);
            float[] row = new float[12];
            for (int i = 0; i < 12; i++) {
                row[i] = out.getFloat(at + ArInstances.ROWS + i * 4);
            }
            // What the shader does with the rows: a dot product of each with (x, y, z, 1).
            assertEquals(place.x, row[0] * c[0] + row[1] * c[1] + row[2] * c[2] + row[3], 1e-4f);
            assertEquals(place.y, row[4] * c[0] + row[5] * c[1] + row[6] * c[2] + row[7], 1e-4f);
            assertEquals(place.z, row[8] * c[0] + row[9] * c[1] + row[10] * c[2] + row[11], 1e-4f);
        }
        assertEquals(0x33 / 255f, out.getFloat(at + ArInstances.TINT));
        assertEquals(0x66 / 255f, out.getFloat(at + ArInstances.TINT + 4));
        assertEquals(0xCC / 255f, out.getFloat(at + ArInstances.TINT + 8));
        assertEquals((int) (0.7f * 255.0F) / 255f, out.getFloat(at + ArInstances.TINT + 12), "alpha cut to a byte");
        assertEquals(2f, out.getFloat(at + ArInstances.KIND));
        assertEquals(ArInstances.STRIDE, ArInstances.KIND + 4, "the kind is the last float");
        for (int i = 0; i < at; i++) {
            assertEquals(0, out.get(i), "nothing written before the start");
        }
        for (int i = at + ArInstances.STRIDE; i < out.capacity(); i++) {
            assertEquals(0, out.get(i), "nothing written past the end");
        }
    }

    @Test
    void theShadersColourIsTheKeptVerticesBytes() {
        for (int colour : new int[] {0x3366CC, 0xFF8800, 0x33CCFF, 0xFFFFFF, 0x010203, 0x66FF66}) {
            for (float[] mesh : ArInstances.MESHES) {
                for (float light : ArMeshes.shade(mesh)) {
                    for (int shift : new int[] {16, 8, 0}) {
                        float channel = (colour >> shift & 0xFF) / 255f;
                        // What VertexConsumer.setColor(float, float, float, float) wrote for the kept mesh: times 255, cut.
                        assertEquals((int) (channel * light * 255.0F), ArInstances.shaded(ArInstances.channel(colour, shift), light));
                    }
                }
            }
        }
    }

    @Test
    void aLayerKeepsItsOrderSplitByTypeWithAnArrowsHeadAfterItsShaft() {
        Map<String, ArShape> shapes = new LinkedHashMap<>();
        shapes.put("b", new ArShape(new ArShape.Box(1, 2, 3, 1, 1, 1), 0xFF0000, 1f, false, false));
        shapes.put("t", new ArShape(new ArShape.Text(0, 0, 0, "hi", 1), 0xFFFFFF, 1f, false, false));
        shapes.put("s", new ArShape(new ArShape.Sphere(0, 1, 0, 2), 0x00FF00, 0.5f, true, false));
        shapes.put("a", new ArShape(new ArShape.Line(0, 0, 0, 0, 0, 10, 0.5, true), 0x0000FF, 1f, false, false));
        shapes.put("gone", new ArShape(new ArShape.Box(0, 0, 0, 1, 1, 1), 0xFFFFFF, 0f, false, false));
        shapes.put("dot", new ArShape(new ArShape.Line(4, 4, 4, 4, 4, 4, 0.5, false), 0xFFFFFF, 1f, false, false));
        shapes.put("c", new ArShape(new ArShape.Cylinder(5, 5, 5, 1, 2), 0x888888, 1f, true, false));
        int room = ArInstances.most(shapes) * ArInstances.STRIDE;
        ByteBuffer behind = ByteBuffer.allocate(room).order(ByteOrder.nativeOrder());
        ByteBuffer over = ByteBuffer.allocate(room).order(ByteOrder.nativeOrder());
        int[] counts = new int[2];
        int[] vertices = new int[2];
        ArInstances.fill(shapes, behind, over, counts, vertices);
        assertArrayEquals(new int[] {3, 2}, counts, "behind: the box, the arrow's shaft and head; over: the sphere, the cylinder");
        int box = ArInstances.kind(ArMeshes.BOX), cone = ArInstances.kind(ArMeshes.CONE);
        assertEquals(Math.max(ArInstances.vertices(box), ArInstances.vertices(cone)), vertices[0], "behind needs the box's and the cone's most");
        assertEquals(ArInstances.vertices(ArInstances.kind(ArMeshes.SPHERE)), vertices[1], "over needs the sphere's");
        assertEquals(box, kindAt(behind, 0));
        assertEquals(box, kindAt(behind, 1), "the arrow's shaft");
        assertEquals(cone, kindAt(behind, 2), "the arrow's head after its shaft");
        assertEquals(ArInstances.kind(ArMeshes.SPHERE), kindAt(over, 0));
        assertEquals(ArInstances.kind(ArMeshes.CYLINDER), kindAt(over, 1));
        assertEquals(1f, behind.getFloat(ArInstances.TINT), "the box is red");
        assertEquals(1f, behind.getFloat(2 * ArInstances.STRIDE + ArInstances.TINT + 8), "the head is the arrow's blue");
        Matrix4d head = new Matrix4d();
        ArMeshes.headToLayer((ArShape.Line) shapes.get("a").form(), head);
        assertEquals((float) head.m32(), behind.getFloat(2 * ArInstances.STRIDE + ArInstances.ROWS + 44), "the head's place along the arrow");
    }

    private static int kindAt(ByteBuffer out, int instance) {
        return (int) out.getFloat(instance * ArInstances.STRIDE + ArInstances.KIND);
    }
}
