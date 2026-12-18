package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArShape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** A program's {@code mesh} as the world display draws it ({@link ArMeshes#program}; the {@code ar-mesh} PR). */
class ArMeshesTest {
    /** One triangle flat in y = 2, wound to face up. */
    private static final List<Float> UP = List.of(0f, 2f, 0f, 0f, 2f, 1f, 1f, 2f, 0f);

    @AfterEach
    void forget() {
        ArMeshes.forget();
    }

    @Test
    void aMeshIsDrawnFromBothSidesShadedByItsNormal() {
        assertEquals(1, ArMeshes.normal(floats(UP), 0).y, 1e-6, "the test's triangle faces up");
        ArMeshes.Program drawn = ArMeshes.program(new ArShape.Mesh(UP));
        assertEquals(2, ArMeshes.triangles(drawn.triangles()), "each triangle twice: once each way round");
        assertArrayEquals(floats(UP), Arrays.copyOf(drawn.triangles(), 9), "its own triangle first, as the program wound it");
        assertArrayEquals(new float[] {0, 2, 0, 1, 2, 0, 0, 2, 1}, Arrays.copyOfRange(drawn.triangles(), 9, 18),
                "then the same corners the other way round");
        assertEquals(-1, ArMeshes.normal(drawn.triangles(), 1).y, 1e-6, "the copy faces down");
        assertArrayEquals(new float[] {1f, 0.6f}, drawn.shade(), 1e-6f, "lit 1 facing up and 0.6 facing down, as the unit meshes");
    }

    @Test
    void aTriangleOfNoAreaIsShadedAsStandingUp() {
        ArMeshes.Program drawn = ArMeshes.program(new ArShape.Mesh(List.of(0f, 0f, 0f, 1f, 1f, 1f, 2f, 2f, 2f)));
        assertArrayEquals(new float[] {0.8f, 0.8f}, drawn.shade(), 1e-6f, "no NaN colour from a line of three points");
    }

    @Test
    void aMeshIsMadeOnceUntilItChangesAndForgottenPastTheMost() {
        ArShape.Mesh mesh = new ArShape.Mesh(UP);
        ArMeshes.Program first = ArMeshes.program(mesh);
        assertSame(first, ArMeshes.program(mesh), "a frame makes nothing new for a mesh it drew before");
        assertNotSame(first, ArMeshes.program(new ArShape.Mesh(UP)), "a changed mesh is a new form, made again");
        assertEquals(2, ArMeshes.kept());
        List<Float> biggest = new ArrayList<>();
        for (int t = 0; t < ArLimits.MOST_TRIANGLES; t++) {
            biggest.addAll(UP);
        }
        for (int i = 0; i < 4; i++) {
            ArMeshes.program(new ArShape.Mesh(biggest));
        }
        assertEquals(1, ArMeshes.kept(), "four of the biggest meshes past two small ones forget the rest: the memory kept is bounded");
    }

    private static float[] floats(List<Float> list) {
        float[] out = new float[list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = list.get(i);
        }
        return out;
    }
}
