package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.IrisShape;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The Iris Hatch's blades made once for each openness draw what working each corner out every frame drew. */
class IrisBladeMeshTest {
    /** Each corner as the renderer worked it out every frame before the mesh: {x, y, radius, along, shade}. */
    private static List<double[]> eachFrame(float openness) {
        List<double[]> out = new ArrayList<>();
        List<List<double[]>> blades = IrisShape.blades(openness);
        double turn = Math.max(0f, Math.min(1f, openness)) * IrisShape.TWIST;
        double step = 2.0 * Math.PI / IrisShape.BLADES;
        for (int i = 0; i < blades.size(); i++) {
            List<double[]> polygon = blades.get(i);
            int blade = IrisShape.bladeOf(i);
            float shade = blade % 2 == 0 ? 1f : 0.82f;
            double start = blade * step + turn;
            for (int k = 1; k + 1 < polygon.size(); k++) {
                for (double[] p : new double[][] {polygon.get(0), polygon.get(k), polygon.get(k + 1), polygon.get(k + 1)}) {
                    double radius = Math.hypot(p[0], p[1]) / IrisShape.CORNER;
                    double angle = Math.atan2(p[1], p[0]) - start;
                    angle = angle - 2.0 * Math.PI * Math.floor(angle / (2.0 * Math.PI));
                    double along = Math.max(0.0, Math.min(1.0, angle > Math.PI ? 0.0 : angle / step));
                    out.add(new double[] {p[0], p[1], (float) radius, (float) along, shade});
                }
            }
        }
        return out;
    }

    @Test
    void theMeshHoldsEveryCornerAsEachFrameWorkedItOut() {
        for (float openness : new float[] {-0.5f, 0f, 0.1f, 0.25f, 0.5f, 0.73f, 0.999f, 1f, 1.5f}) {
            List<double[]> expected = eachFrame(openness);
            IrisBladeMesh mesh = IrisBladeMesh.of(openness);
            assertEquals(expected.size(), mesh.corners, "corners at " + openness);
            for (int i = 0; i < mesh.corners; i++) {
                double[] e = expected.get(i);
                double[] got = {mesh.x[i], mesh.y[i], mesh.radius[i], mesh.along[i], mesh.shade[i]};
                for (int j = 0; j < e.length; j++) {
                    assertEquals(e[j], got[j], 0.0, "corner " + i + ", value " + j + " at " + openness);
                }
            }
        }
        assertEquals(0, IrisBladeMesh.of(1f).corners, "fully open, nothing is drawn");
        assertTrue(IrisBladeMesh.of(0f).corners > 0, "shut, the blades are drawn");
    }

    @Test
    void oneOpennessIsMadeOnceAndSharedAnotherIsItsOwn() {
        IrisBladeMesh shut = IrisBladeMesh.at(0f);
        assertSame(shut, IrisBladeMesh.at(0f));
        IrisBladeMesh half = IrisBladeMesh.at(0.5f);
        assertNotSame(shut, half);
        assertEquals(IrisBladeMesh.of(0.5f).corners, half.corners);
        assertEquals(IrisBladeMesh.of(0.5f).along[5], half.along[5], 0.0);
    }

    @Test
    void hatchesMidSwingNeverGrowTheCacheOverItsMost() {
        for (int i = 0; i < IrisBladeMesh.MOST_KEPT * 3; i++) {
            IrisBladeMesh.at(i / (IrisBladeMesh.MOST_KEPT * 3f));
            assertTrue(IrisBladeMesh.kept() <= IrisBladeMesh.MOST_KEPT, "kept " + IrisBladeMesh.kept());
        }
    }
}
