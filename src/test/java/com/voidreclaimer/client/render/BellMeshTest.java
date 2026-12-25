package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.BellShape;
import com.voidreclaimer.hull.BellSquares;
import java.util.List;
import org.junit.jupiter.api.Test;

/** An Engine Bell's faces: none leaves its square or its rows, none stretches a texture, and each looks the way its corners go round. */
class BellMeshTest {
    @Test
    void everyFaceFitsAndIsDrawnTrue() {
        for (int size = 1; size <= BellSquares.MOST; size++) {
            for (int rows = 1; rows <= BellShape.rows(size); rows++) {
                for (List<RoundMesh.Face> faces : BellMesh.of(size, rows).faces) {
                    for (RoundMesh.Face face : faces) {
                        check(face, size, rows);
                    }
                }
            }
        }
    }

    private static void check(RoundMesh.Face face, int size, int rows) {
        String at = size + " in " + rows + " rows";
        float[] p = face.at(), t = face.uv(), n = face.way();
        for (int i = 0; i < 4; i++) {
            assertTrue(p[3 * i] >= 0 && p[3 * i] <= 16 * size && p[3 * i + 2] >= 0 && p[3 * i + 2] <= 16 * size, at + " leaves its square");
            assertTrue(p[3 * i + 1] >= BellShape.MOUNT && p[3 * i + 1] <= 16 * rows, at + " leaves its rows: " + p[3 * i + 1]);
            assertTrue(t[2 * i] >= 0 && t[2 * i] <= 16 && t[2 * i + 1] >= 0 && t[2 * i + 1] <= 16, at + " leaves its texture");
        }
        // Across the outer edge and along the side, a texel is a texel, but for the widest sides, a fifth more.
        double wide = Math.max(gap(p, 0, 3), gap(p, 1, 2)), texels = Math.max(Math.abs(t[0] - t[6]), Math.abs(t[2] - t[4]));
        assertTrue(wide <= texels * 1.3 && wide >= texels * 0.95, at + ": " + wide + " drawn with " + texels);
        double x = cross(p, 1, 2), y = cross(p, 2, 0), z = cross(p, 0, 1);
        double area = Math.sqrt(x * x + y * y + z * z);
        assertTrue(area < 1e-6 || (x * n[0] + y * n[1] + z * n[2]) / area > 0.97, at + " is drawn inside out");
    }

    private static double gap(float[] p, int a, int b) {
        return Math.sqrt(Math.pow(p[3 * a] - p[3 * b], 2) + Math.pow(p[3 * a + 1] - p[3 * b + 1], 2) + Math.pow(p[3 * a + 2] - p[3 * b + 2], 2));
    }

    /** One part of the cross product of the two diagonals, which goes the way the face looks. */
    private static double cross(float[] p, int i, int j) {
        return (p[6 + i] - p[i]) * (p[9 + j] - p[3 + j]) - (p[6 + j] - p[j]) * (p[9 + i] - p[3 + i]);
    }
}
