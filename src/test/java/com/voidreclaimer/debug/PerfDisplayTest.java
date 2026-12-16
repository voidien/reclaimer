package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.marks.display.DisplayChange;
import com.voidreclaimer.marks.display.Displays;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The {@code perf_display} scene's load ({@link PerfDisplay}, perf-scene-display): the changes a program's {@code setLayer} and
 * {@code putAll} send, at the 2026-12-15 perf check's costliest case, just under the default triangle limit, in front of the view.
 */
class PerfDisplayTest {
    /** The config's defaults. */
    private static final ArLimits DEFAULTS = new ArLimits(256, 8_192, 64, 20, 512);

    @Test
    void theLoadIsALayerAtTheViewThenEveryShapeOnTheWorldDisplay() {
        Vec3 view = new Vec3(10.5, 204.5, -20.5);
        List<DisplayChange> changes = PerfDisplay.load(view, DEFAULTS);
        assertEquals(1 + PerfDisplay.SPHERES + PerfDisplay.BOXES, changes.size());
        DisplayChange.Layer layer = assertInstanceOf(DisplayChange.Layer.class, changes.get(0));
        assertEquals(Displays.WORLD_ID, layer.display());
        assertEquals(PerfDisplay.STAND_IN, layer.computer());
        assertEquals(ArGroup.Frame.WORLD, layer.place().frame());
        assertEquals(view, new Vec3(layer.place().x(), layer.place().y(), layer.place().z()));
        int triangles = 0;
        for (DisplayChange change : changes.subList(1, changes.size())) {
            DisplayChange.Put put = assertInstanceOf(DisplayChange.Put.class, change);
            assertEquals(PerfDisplay.STAND_IN, put.computer());
            assertEquals(PerfDisplay.LAYER, put.layer());
            triangles += put.object().kind().triangles();
            assertTrue(put.object().form() instanceof ArShape.Sphere sphere ? sphere.z() == PerfDisplay.AHEAD
                    : ((ArShape.Box) put.object().form()).z() > 0, "every shape stands south of the view, where it looks");
        }
        assertEquals(8_184, triangles, "the costliest case of 2026-12-15, just under the default limit");
        assertTrue(triangles <= DEFAULTS.triangles());
    }

    @Test
    void aLowerLimitRefusesTheLoadAndSaysWhy() {
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> PerfDisplay.load(Vec3.ZERO, new ArLimits(256, 4_096, 64, 20, 512)));
        assertTrue(refused.getMessage().startsWith("the shapes were refused"), refused.getMessage());
    }

    @Test
    void theClearTakesTheStandInOffTheWorldDisplay() {
        assertEquals(new DisplayChange.Clear(Displays.WORLD_ID, PerfDisplay.STAND_IN), PerfDisplay.clear());
    }
}
