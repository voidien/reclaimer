package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArShape;
import java.nio.ByteBuffer;
import javax.annotation.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4fc;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The triangles each kind of AR shape is drawn with (the {@code ar-render} PR): unit shapes made once, each a flat list of nine numbers a
 * triangle, wound counter-clockwise seen from outside so the back faces are culled, and a shade a triangle (lighter facing up), so a
 * solid shape reads as round or square without lighting. Each draws exactly the triangles its kind counts toward {@code cc.arTriangles}
 * ({@link ArShape.Kind#triangles}), so the limit means what it says. A shape is drawn as its unit mesh through {@link #shapeToLayer}.
 * Pure.
 */
public final class ArMeshes {
    /** A sphere's slices around and stacks from pole to pole: 2 x 16 x (7 - 1) = 192 triangles. */
    static final int SPHERE_SLICES = 16;
    static final int SPHERE_STACKS = 7;
    /** A cylinder's sides: 16 x 2 on the side and 16 in each cap = 64 triangles. */
    static final int CYLINDER_SIDES = 16;
    /** An arrow head's sides: 6 on the cone and 6 in its base, beside the shaft's 12 = 24 triangles. */
    static final int HEAD_SIDES = 6;
    /** An arrow head's length and radius as times the arrow's width, and the most of the arrow's length the head takes. */
    static final double HEAD_LENGTH = 4;
    static final double HEAD_RADIUS = 2;
    static final double HEAD_SHARE = 0.5;

    /** A cube of side 1 about its middle. */
    public static final float[] BOX = box();
    /** A sphere of radius 1 about its middle. */
    public static final float[] SPHERE = sphere();
    /** An upright cylinder of radius 1 and height 1 about its middle. */
    public static final float[] CYLINDER = cylinder();
    /** A cone of base radius 1 at z 0 and its tip at z 1: an arrow's head. */
    public static final float[] CONE = cone();

    private static final float[] BOX_SHADE = shades(BOX);
    private static final float[] SPHERE_SHADE = shades(SPHERE);
    private static final float[] CYLINDER_SHADE = shades(CYLINDER);
    private static final float[] CONE_SHADE = shades(CONE);

    /** Scratch for {@link #along}: on one thread (the render thread), so a frame's lines make nothing new. */
    private static final Vector3d DIR = new Vector3d();
    private static final Vector3d SIDE = new Vector3d();
    private static final Vector3d UP = new Vector3d();

    private ArMeshes() {}

    /** Triangles in a mesh made here. */
    public static int triangles(float[] mesh) {
        return mesh.length / 9;
    }

    /** The unit mesh a kind is drawn with (an arrow's shaft is {@link #BOX}, its head {@link #CONE}); null for one drawn otherwise. */
    public static @Nullable float[] mesh(ArShape.Kind kind) {
        return switch (kind) {
            case BOX, LINE, ARROW -> BOX;
            case SPHERE -> SPHERE;
            case CYLINDER -> CYLINDER;
            default -> null;
        };
    }

    /** A {@code POSITION_COLOR} vertex's bytes (three floats, then red, green, blue and alpha bytes) and where its colour starts in them. */
    public static final int STRIDE = 16;
    public static final int COLOUR = 12;

    /**
     * Writes {@code mesh} through {@code draw} into {@code out} from byte {@code at} as {@code POSITION_COLOR} vertices, each triangle in
     * {@code colour} (RGB) shaded by {@link #shade}, with {@code alpha}: the same bytes a {@code BufferBuilder} writes for
     * {@code addVertex(x, y, z).setColor(red * light, green * light, blue * light, alpha)}, without its checks for each vertex (the
     * {@code ar-cache-rebuilds} PR). {@code out} is in the machine's byte order; {@code corner} is scratch. Returns the vertices written.
     */
    public static int write(ByteBuffer out, int at, float[] mesh, Matrix4fc draw, int colour, float alpha, Vector3f corner) {
        float[] shade = shade(mesh);
        float red = (colour >> 16 & 0xFF) / 255f;
        float green = (colour >> 8 & 0xFF) / 255f;
        float blue = (colour & 0xFF) / 255f;
        byte a = (byte) (int) (alpha * 255.0F);
        for (int t = 0, i = 0; t < shade.length; t++) {
            float light = shade[t];
            byte r = (byte) (int) (red * light * 255.0F);
            byte g = (byte) (int) (green * light * 255.0F);
            byte b = (byte) (int) (blue * light * 255.0F);
            for (int c = 0; c < 3; c++, i += 3, at += STRIDE) {
                draw.transformPosition(mesh[i], mesh[i + 1], mesh[i + 2], corner);
                out.putFloat(at, corner.x).putFloat(at + 4, corner.y).putFloat(at + 8, corner.z);
                out.put(at + COLOUR, r).put(at + COLOUR + 1, g).put(at + COLOUR + 2, b).put(at + COLOUR + 3, a);
            }
        }
        return shade.length * 3;
    }

    /** Each triangle's shade of {@code mesh}, from 0.6 facing down to 1 facing up. */
    public static float[] shade(float[] mesh) {
        if (mesh == BOX) {
            return BOX_SHADE;
        }
        if (mesh == SPHERE) {
            return SPHERE_SHADE;
        }
        if (mesh == CYLINDER) {
            return CYLINDER_SHADE;
        }
        return mesh == CONE ? CONE_SHADE : shades(mesh);
    }

    /** The triangles a shape of {@code kind} is drawn with: what this class draws for it (text by the font, two a letter; none for the rest). */
    public static int drawn(ArShape.Kind kind) {
        return switch (kind) {
            case BOX, LINE -> triangles(BOX);
            case SPHERE -> triangles(SPHERE);
            case CYLINDER -> triangles(CYLINDER);
            case ARROW -> triangles(BOX) + triangles(CONE);
            default -> 0;
        };
    }

    /**
     * Fills {@code out} with the unit mesh's space to the shape's layer for {@code form}'s first part (its only one, or an arrow's shaft);
     * false for a shape drawn as nothing: a line of no length, or a kind not drawn from a mesh.
     */
    public static boolean shapeToLayer(ArShape.Form form, Matrix4d out) {
        switch (form) {
            case ArShape.Box box -> out.translation(box.x(), box.y(), box.z()).scale(box.w(), box.h(), box.d());
            case ArShape.Sphere sphere -> out.translation(sphere.x(), sphere.y(), sphere.z()).scale(sphere.r());
            case ArShape.Cylinder cylinder -> out.translation(cylinder.x(), cylinder.y(), cylinder.z()).scale(cylinder.r(), cylinder.h(), cylinder.r());
            case ArShape.Line line -> {
                double length = length(line);
                if (length <= 0) {
                    return false;
                }
                double shaft = line.arrow() ? length - head(line, length) : length;
                along(line, out).translate(0, 0, shaft / 2).scale(line.width(), line.width(), shaft);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Fills {@code out} with {@link #CONE}'s space to the layer for an arrow's head; false for a line or an arrow of no length. */
    public static boolean headToLayer(ArShape.Line line, Matrix4d out) {
        double length = length(line);
        if (!line.arrow() || length <= 0) {
            return false;
        }
        double head = head(line, length);
        double radius = line.width() * HEAD_RADIUS;
        along(line, out).translate(0, 0, length - head).scale(radius, radius, head);
        return true;
    }

    /** An arrow head's length: four times the width, but at most half the arrow. */
    static double head(ArShape.Line line, double length) {
        return Math.min(line.width() * HEAD_LENGTH, length * HEAD_SHARE);
    }

    private static double length(ArShape.Line line) {
        return Math.sqrt(sq(line.x2() - line.x()) + sq(line.y2() - line.y()) + sq(line.z2() - line.z()));
    }

    /** The line's start, with +z turned to point along it. */
    private static Matrix4d along(ArShape.Line line, Matrix4d out) {
        Vector3d dir = DIR.set(line.x2() - line.x(), line.y2() - line.y(), line.z2() - line.z()).normalize();
        // Any up not along the line: the world's, or +x for a line straight up or down.
        Vector3d x = (Math.abs(dir.y) > 0.99 ? SIDE.set(1, 0, 0) : SIDE.set(0, 1, 0)).cross(dir).normalize();
        Vector3d y = dir.cross(x, UP);
        return out.set(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, dir.x, dir.y, dir.z, 0, line.x(), line.y(), line.z(), 1);
    }

    private static double sq(double value) {
        return value * value;
    }

    private static float[] box() {
        Builder mesh = new Builder(12, 0, 0, 0);
        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                double[] corner = new double[4 * 3];
                int u = (axis + 1) % 3;
                int v = (axis + 2) % 3;
                double[][] steps = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                for (int i = 0; i < 4; i++) {
                    corner[i * 3 + axis] = 0.5 * sign;
                    corner[i * 3 + u] = 0.5 * steps[i][0];
                    corner[i * 3 + v] = 0.5 * steps[i][1];
                }
                mesh.quad(corner);
            }
        }
        return mesh.done();
    }

    private static float[] sphere() {
        Builder mesh = new Builder(2 * SPHERE_SLICES * (SPHERE_STACKS - 1), 0, 0, 0);
        for (int stack = 0; stack < SPHERE_STACKS; stack++) {
            for (int slice = 0; slice < SPHERE_SLICES; slice++) {
                double[] a = spherePoint(stack, slice);
                double[] b = spherePoint(stack, slice + 1);
                double[] c = spherePoint(stack + 1, slice + 1);
                double[] d = spherePoint(stack + 1, slice);
                if (stack > 0) {
                    mesh.triangle(a, b, c);
                }
                if (stack < SPHERE_STACKS - 1) {
                    mesh.triangle(a, c, d);
                }
            }
        }
        return mesh.done();
    }

    private static double[] spherePoint(int stack, int slice) {
        double polar = Math.PI * stack / SPHERE_STACKS;
        double around = 2 * Math.PI * slice / SPHERE_SLICES;
        return new double[] {Math.sin(polar) * Math.cos(around), Math.cos(polar), Math.sin(polar) * Math.sin(around)};
    }

    private static float[] cylinder() {
        Builder mesh = new Builder(4 * CYLINDER_SIDES, 0, 0, 0);
        double[] top = {0, 0.5, 0};
        double[] bottom = {0, -0.5, 0};
        for (int side = 0; side < CYLINDER_SIDES; side++) {
            double[] a = rim(side, CYLINDER_SIDES, -0.5);
            double[] b = rim(side + 1, CYLINDER_SIDES, -0.5);
            double[] c = rim(side + 1, CYLINDER_SIDES, 0.5);
            double[] d = rim(side, CYLINDER_SIDES, 0.5);
            mesh.quad(concat(a, b, c, d));
            mesh.triangle(top, d, c);
            mesh.triangle(bottom, a, b);
        }
        return mesh.done();
    }

    private static double[] rim(int side, int sides, double y) {
        double around = 2 * Math.PI * side / sides;
        return new double[] {Math.cos(around), y, Math.sin(around)};
    }

    private static float[] cone() {
        // Its middle for winding: inside, a quarter of the way up.
        Builder mesh = new Builder(2 * HEAD_SIDES, 0, 0, 0.25);
        double[] tip = {0, 0, 1};
        double[] base = {0, 0, 0};
        for (int side = 0; side < HEAD_SIDES; side++) {
            double around = 2 * Math.PI * side / HEAD_SIDES;
            double next = 2 * Math.PI * (side + 1) / HEAD_SIDES;
            double[] a = {Math.cos(around), Math.sin(around), 0};
            double[] b = {Math.cos(next), Math.sin(next), 0};
            mesh.triangle(a, b, tip);
            mesh.triangle(base, a, b);
        }
        return mesh.done();
    }

    private static double[] concat(double[]... points) {
        double[] out = new double[points.length * 3];
        for (int i = 0; i < points.length; i++) {
            System.arraycopy(points[i], 0, out, i * 3, 3);
        }
        return out;
    }

    private static float[] shades(float[] mesh) {
        float[] shade = new float[triangles(mesh)];
        for (int t = 0; t < shade.length; t++) {
            double ny = normal(mesh, t).y;
            shade[t] = (float) (0.8 + 0.2 * ny);
        }
        return shade;
    }

    /** Triangle {@code t}'s unit normal by its winding (the cross product of its first two edges). */
    public static Vector3d normal(float[] mesh, int t) {
        int i = t * 9;
        Vector3d ab = new Vector3d(mesh[i + 3] - mesh[i], mesh[i + 4] - mesh[i + 1], mesh[i + 5] - mesh[i + 2]);
        Vector3d ac = new Vector3d(mesh[i + 6] - mesh[i], mesh[i + 7] - mesh[i + 1], mesh[i + 8] - mesh[i + 2]);
        return ab.cross(ac).normalize();
    }

    /** Collects triangles, each wound to face away from a point inside the shape. */
    private static final class Builder {
        private final float[] out;
        private final double[] inside;
        private int at;

        Builder(int triangles, double x, double y, double z) {
            out = new float[triangles * 9];
            inside = new double[] {x, y, z};
        }

        void quad(double[] corners) {
            double[] a = {corners[0], corners[1], corners[2]};
            double[] b = {corners[3], corners[4], corners[5]};
            double[] c = {corners[6], corners[7], corners[8]};
            double[] d = {corners[9], corners[10], corners[11]};
            triangle(a, b, c);
            triangle(a, c, d);
        }

        void triangle(double[] a, double[] b, double[] c) {
            Vector3d ab = new Vector3d(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
            Vector3d ac = new Vector3d(c[0] - a[0], c[1] - a[1], c[2] - a[2]);
            Vector3d away = new Vector3d((a[0] + b[0] + c[0]) / 3 - inside[0], (a[1] + b[1] + c[1]) / 3 - inside[1],
                    (a[2] + b[2] + c[2]) / 3 - inside[2]);
            boolean outward = ab.cross(ac).dot(away) > 0;
            put(a);
            put(outward ? b : c);
            put(outward ? c : b);
        }

        private void put(double[] point) {
            out[at++] = (float) point[0];
            out[at++] = (float) point[1];
            out[at++] = (float) point[2];
        }

        float[] done() {
            if (at != out.length) {
                throw new IllegalStateException("a mesh of " + at / 9 + " triangles, " + out.length / 9 + " made room for");
            }
            return out;
        }
    }
}
