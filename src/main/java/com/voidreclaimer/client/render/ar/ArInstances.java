package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArShape;
import java.nio.ByteBuffer;
import java.util.Map;
import javax.annotation.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * How a kept AR layer is laid out for the graphics card to draw with instancing (the {@code ar-instancing} PR): no vertices of its own, only
 * one small record an instance (a shape, or an arrow's head), its matrix from the unit mesh to the layer's space, its colour and which unit
 * mesh it is. The unit meshes ({@link ArMeshes}) sit once in {@link #unitTable}, where vertex {@code v} holds every kind's vertex {@code v}
 * side by side, so one draw of every instance in the layer's order picks each instance's mesh in the shader ({@code ar_instanced.vsh}): the
 * triangles come out in the order the kept mesh drew them, see-through ones blended the same. A kind with fewer vertices than the draw's
 * count is padded with vertices the shader puts outside the view. A changed layer sends the card {@link #STRIDE} bytes a shape, not its
 * triangles. Pure.
 */
public final class ArInstances {
    /** The unit meshes in the table, by the index an instance names: a box (a line's and an arrow's shaft too), a sphere, a cylinder, a cone. */
    static final float[][] MESHES = {ArMeshes.BOX, ArMeshes.SPHERE, ArMeshes.CYLINDER, ArMeshes.CONE};
    /** The most vertices a unit mesh has: the table's length in vertices. */
    public static final int MOST = most();
    /** Floats of one kind's vertex in the table: its place, then its triangle's shade ({@link ArMeshes#shade}), below 0 for padding. */
    public static final int UNIT_FLOATS = 4;
    /** Bytes of one table vertex: every kind's, side by side. */
    public static final int UNIT_STRIDE = MESHES.length * UNIT_FLOATS * Float.BYTES;

    /**
     * An instance's bytes, floats in the machine's order: three rows of the unit mesh's affine matrix to the layer ({@code m00 m10 m20 m30},
     * then the second and third rows), the tint (red, green and blue as the colour's bytes over 255, and alpha cut to a byte over 255, as
     * {@code setColor} cut it), and the unit mesh's index in {@link #MESHES}.
     */
    public static final int ROWS = 0;
    public static final int TINT = 12 * Float.BYTES;
    public static final int KIND = 16 * Float.BYTES;
    public static final int STRIDE = 17 * Float.BYTES;

    /** Scratch on the render thread, so a rebuild makes nothing new a shape. */
    private static final Matrix4d SHAPE = new Matrix4d();
    private static final Matrix4f DRAW = new Matrix4f();

    private ArInstances() {}

    /** {@code mesh}'s index in {@link #MESHES}, or -1 for one not there. */
    public static int kind(@Nullable float[] mesh) {
        for (int i = 0; i < MESHES.length; i++) {
            if (MESHES[i] == mesh) {
                return i;
            }
        }
        return -1;
    }

    /** The vertices of the unit mesh with index {@code kind}. */
    public static int vertices(int kind) {
        return ArMeshes.triangles(MESHES[kind]) * 3;
    }

    /** The table every instance's vertices come from: {@link #MOST} vertices of {@link #UNIT_STRIDE} bytes, as floats. */
    public static float[] unitTable() {
        float[] table = new float[MOST * MESHES.length * UNIT_FLOATS];
        for (int kind = 0; kind < MESHES.length; kind++) {
            float[] mesh = MESHES[kind];
            float[] shade = ArMeshes.shade(mesh);
            for (int v = 0; v < MOST; v++) {
                int at = (v * MESHES.length + kind) * UNIT_FLOATS;
                if (v * 3 < mesh.length) {
                    table[at] = mesh[v * 3];
                    table[at + 1] = mesh[v * 3 + 1];
                    table[at + 2] = mesh[v * 3 + 2];
                    table[at + 3] = shade[v / 3];
                } else {
                    table[at + 3] = -1f;
                }
            }
        }
        return table;
    }

    /** The most instances {@code shapes} can make: one a shape, two an arrow. */
    public static int most(Map<String, ArShape> shapes) {
        return shapes.size() * 2;
    }

    /**
     * Writes an instance of {@code shapes} for each shape drawn from a unit mesh and each arrow's head, in the layer's order, into
     * {@code behind} (shapes behind blocks) or {@code over} ({@code through} ones), each from byte 0 with room for {@link #most} instances;
     * text, a shape with no alpha and a line of no length make none. Fills {@code counts} with the instances written into each and
     * {@code vertices} with the vertices each one's draw needs: its biggest mesh's.
     */
    public static void fill(Map<String, ArShape> shapes, ByteBuffer behind, ByteBuffer over, int[] counts, int[] vertices) {
        counts[0] = counts[1] = 0;
        vertices[0] = vertices[1] = 0;
        for (ArShape shape : shapes.values()) {
            float[] mesh = ArMeshes.mesh(shape.kind());
            if (shape.alpha() <= 0f || mesh == null || !ArMeshes.shapeToLayer(shape.form(), SHAPE)) {
                continue;
            }
            int pass = shape.through() ? 1 : 0;
            ByteBuffer out = pass == 1 ? over : behind;
            put(out, counts, vertices, pass, kind(mesh), shape);
            if (shape.form() instanceof ArShape.Line line && ArMeshes.headToLayer(line, SHAPE)) {
                put(out, counts, vertices, pass, kind(ArMeshes.CONE), shape);
            }
        }
    }

    private static void put(ByteBuffer out, int[] counts, int[] vertices, int pass, int kind, ArShape shape) {
        write(out, counts[pass]++ * STRIDE, DRAW.set(SHAPE), kind, shape.colour(), shape.alpha());
        vertices[pass] = Math.max(vertices[pass], vertices(kind));
    }

    /** Writes one instance at byte {@code at}: {@code toLayer}'s rows, the tint of {@code colour} (RGB) and {@code alpha}, and {@code kind}. */
    public static void write(ByteBuffer out, int at, Matrix4fc toLayer, int kind, int colour, float alpha) {
        out.putFloat(at, toLayer.m00()).putFloat(at + 4, toLayer.m10()).putFloat(at + 8, toLayer.m20()).putFloat(at + 12, toLayer.m30());
        out.putFloat(at + 16, toLayer.m01()).putFloat(at + 20, toLayer.m11()).putFloat(at + 24, toLayer.m21()).putFloat(at + 28, toLayer.m31());
        out.putFloat(at + 32, toLayer.m02()).putFloat(at + 36, toLayer.m12()).putFloat(at + 40, toLayer.m22()).putFloat(at + 44, toLayer.m32());
        out.putFloat(at + TINT, channel(colour, 16)).putFloat(at + TINT + 4, channel(colour, 8)).putFloat(at + TINT + 8, channel(colour, 0))
                .putFloat(at + TINT + 12, alpha(alpha));
        out.putFloat(at + KIND, kind);
    }

    /** A colour's byte at {@code shift} over 255: the {@code red}, {@code green} or {@code blue} the kept mesh shaded. */
    public static float channel(int colour, int shift) {
        return (colour >> shift & 0xFF) / 255f;
    }

    /** {@code alpha} as the kept mesh's byte gave it: times 255, cut, over 255. */
    public static float alpha(float alpha) {
        return ((int) (alpha * 255.0F) & 0xFF) / 255f;
    }

    /**
     * The byte the shader draws for a tint channel {@code channel} on a triangle of shade {@code light}, {@code floor(channel * light * 255)}:
     * the kept mesh's {@code (int) (channel * light * 255)}, for a test.
     */
    public static int shaded(float channel, float light) {
        return (int) Math.floor(channel * light * 255.0F);
    }

    private static int most() {
        int most = 0;
        for (float[] mesh : MESHES) {
            most = Math.max(most, ArMeshes.triangles(mesh) * 3);
        }
        return most;
    }
}
