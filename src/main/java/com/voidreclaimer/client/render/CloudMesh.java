package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.dust.CloudShape;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * One cloud's scanner outline as it is drawn ({@link CloudScannerRenderer}): the grid points of its {@link CloudShape} where they are
 * seen (after the bend toward a black hole) and each wire's way, worked out once and {@link Kept} while the bend stays. A frame only takes
 * the camera off each point and sends the vertices. Before, every frame worked out each of a cloud's 3,520 vertices from the shape again
 * (four sines and cosines, the bend and the wire's way for each).
 *
 * <p>It sends exactly what the per-vertex way sent, the same floats in the same order, so the outline looks the same: {@code CloudMeshTest}
 * holds the two against each other.
 */
final class CloudMesh {
    static final float LINE_ALPHA = 0.55f;
    static final float SHELL_ALPHA = 0.07f;
    private static final int ROWS = CloudShape.LAT_BANDS + 1;
    private static final int COLUMNS = CloudShape.LON_SEGMENTS;
    /** The shell's quads, four grid points each, row by row from the top pole. */
    private static final int[] QUADS = quads();
    /** The wires, two grid points each: each ring between the poles and every other meridian, in the order the grid is walked. */
    private static final int[] WIRES = wires();

    /** x, y and z of each grid point where it is seen, row by row from the top pole. */
    private final double[] points;
    /** Each wire's unit way, x, y and z, in the order of {@link #WIRES}. */
    private final float[] ways;
    /** Each point less the camera, refilled for each draw. */
    private final float[] fromCamera;

    private CloudMesh(double[] points, float[] ways) {
        this.points = points;
        this.ways = ways;
        this.fromCamera = new float[points.length];
    }

    /** The outline of {@code shape} with each grid point drawn where {@code shown} puts it. */
    static CloudMesh of(CloudShape shape, UnaryOperator<Vec3> shown) {
        double[] points = new double[ROWS * COLUMNS * 3];
        for (int lat = 0; lat < ROWS; lat++) {
            for (int lon = 0; lon < COLUMNS; lon++) {
                Vec3 point = shown.apply(shape.vertex(lat, lon));
                int i = 3 * index(lat, lon);
                points[i] = point.x;
                points[i + 1] = point.y;
                points[i + 2] = point.z;
            }
        }
        float[] ways = new float[WIRES.length / 2 * 3];
        for (int wire = 0; wire < WIRES.length / 2; wire++) {
            Vec3 way = point(points, WIRES[2 * wire + 1]).subtract(point(points, WIRES[2 * wire])).normalize();
            ways[3 * wire] = (float) way.x;
            ways[3 * wire + 1] = (float) way.y;
            ways[3 * wire + 2] = (float) way.z;
        }
        return new CloudMesh(points, ways);
    }

    /** The faint shell: a quad between each pair of rings and columns, in {@code rgb} at {@link #SHELL_ALPHA}. */
    void drawShell(VertexConsumer quads, Matrix4f pose, Vec3 cam, int rgb) {
        float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
        float[] at = fromCamera(cam);
        for (int point : QUADS) {
            int i = 3 * point;
            quads.addVertex(pose, at[i], at[i + 1], at[i + 2]).setColor(r, g, b, SHELL_ALPHA);
        }
    }

    /** The wire mesh: the rings between the poles and every other meridian, in {@code rgb} at {@link #LINE_ALPHA}. */
    void drawWires(VertexConsumer lines, PoseStack.Pose pose, Vec3 cam, int rgb) {
        float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
        float[] at = fromCamera(cam);
        for (int wire = 0; wire < WIRES.length / 2; wire++) {
            float wx = ways[3 * wire], wy = ways[3 * wire + 1], wz = ways[3 * wire + 2];
            for (int end = 0; end < 2; end++) {
                int i = 3 * WIRES[2 * wire + end];
                lines.addVertex(pose, at[i], at[i + 1], at[i + 2]).setColor(r, g, b, LINE_ALPHA).setNormal(pose, wx, wy, wz);
            }
        }
    }

    private float[] fromCamera(Vec3 cam) {
        for (int i = 0; i < points.length; i += 3) {
            fromCamera[i] = (float) (points[i] - cam.x);
            fromCamera[i + 1] = (float) (points[i + 1] - cam.y);
            fromCamera[i + 2] = (float) (points[i + 2] - cam.z);
        }
        return fromCamera;
    }

    private static Vec3 point(double[] points, int index) {
        return new Vec3(points[3 * index], points[3 * index + 1], points[3 * index + 2]);
    }

    /** The grid point at {@code lat}, {@code lon}: the column after the last is the first, as in {@link CloudShape#vertex}. */
    private static int index(int lat, int lon) {
        return lat * COLUMNS + Math.floorMod(lon, COLUMNS);
    }

    private static int[] quads() {
        int[] quads = new int[CloudShape.LAT_BANDS * COLUMNS * 4];
        int n = 0;
        for (int lat = 0; lat < CloudShape.LAT_BANDS; lat++) {
            for (int lon = 0; lon < COLUMNS; lon++) {
                quads[n++] = index(lat, lon);
                quads[n++] = index(lat + 1, lon);
                quads[n++] = index(lat + 1, lon + 1);
                quads[n++] = index(lat, lon + 1);
            }
        }
        return quads;
    }

    private static int[] wires() {
        int[] wires = new int[((CloudShape.LAT_BANDS - 1) * COLUMNS + CloudShape.LAT_BANDS * (COLUMNS / 2)) * 2];
        int n = 0;
        for (int lat = 0; lat <= CloudShape.LAT_BANDS; lat++) {
            for (int lon = 0; lon < COLUMNS; lon++) {
                if (lat > 0 && lat < CloudShape.LAT_BANDS) {
                    wires[n++] = index(lat, lon);
                    wires[n++] = index(lat, lon + 1);
                }
                if (lat < CloudShape.LAT_BANDS && lon % 2 == 0) {
                    wires[n++] = index(lat, lon);
                    wires[n++] = index(lat + 1, lon);
                }
            }
        }
        return wires;
    }

    /** A cloud's mesh kept between frames: made again only when the bend it was made under changes ({@code DustField.bendState}). */
    static final class Kept {
        @Nullable
        private CloudMesh mesh;
        @Nullable
        private CloudShape shape;
        @Nullable
        private Object bend;
        private int made;

        /** The mesh of {@code shape} as {@code shown} bends it, made again only when the shape or {@code bend} differs from the last. */
        CloudMesh get(CloudShape shape, Object bend, UnaryOperator<Vec3> shown) {
            if (mesh == null || this.shape != shape || !this.bend.equals(bend)) {
                mesh = of(shape, shown);
                this.shape = shape;
                this.bend = bend;
                made++;
            }
            return mesh;
        }

        /** How many times the mesh was made: once, and once more each time the bend changed. */
        int made() {
            return made;
        }
    }
}
