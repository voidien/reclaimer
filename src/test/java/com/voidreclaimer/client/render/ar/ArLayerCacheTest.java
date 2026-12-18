package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** When a layer's kept mesh is built again or freed, and the distance cut of a whole layer (the {@code ar-render-cache} PR). */
class ArLayerCacheTest {
    private final List<String> freed = new ArrayList<>();
    private final ArLayerCache<String> cache = new ArLayerCache<>((shapes, previous) -> "mesh of " + shapes.keySet(), freed::add);

    private static Map<String, ArShape> shapes(double sphereX) {
        Map<String, ArShape> shapes = new LinkedHashMap<>();
        shapes.put("s", ArShape.of(new ArShape.Sphere(sphereX, 0, 0, 1)));
        shapes.put("b", ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1)));
        return shapes;
    }

    @Test
    void sameOrEqualShapesKeepTheMesh() {
        Map<String, ArShape> shapes = shapes(1);
        String first = cache.get(1, "a", shapes);
        assertSame(first, cache.get(1, "a", shapes), "the same map keeps it");
        // The mirror copies a layer's shapes when the layer only moves: an equal map keeps it too.
        assertSame(first, cache.get(1, "a", new LinkedHashMap<>(shapes)), "an equal map keeps it");
        assertEquals(1, cache.builds());
        assertEquals(List.of(), freed);
    }

    @Test
    void changedShapesBuildAgainHandingOverTheOld() {
        List<String> handed = new ArrayList<>();
        ArLayerCache<String> refilling = new ArLayerCache<>((shapes, previous) -> {
            handed.add(previous);
            return "mesh " + handed.size();
        }, freed::add);
        String first = refilling.get(1, "a", shapes(1));
        String second = refilling.get(1, "a", shapes(2));
        refilling.get(1, "a", shapes(3));
        assertEquals(Arrays.asList(null, first, second), handed, "a first build gets nothing, a change its layer's old mesh");
        assertEquals(List.of(), freed, "the build took the old mesh over: the cache frees none");
        assertEquals(3, refilling.builds());
        assertEquals(2, refilling.refills());
        assertEquals(1, refilling.size());
    }

    @Test
    void aLayerFreedBySweepStartsAgainWithNothingHanded() {
        List<String> handed = new ArrayList<>();
        ArLayerCache<String> refilling = new ArLayerCache<>((shapes, previous) -> {
            handed.add(previous);
            return "mesh " + handed.size();
        }, freed::add);
        refilling.get(1, "a", shapes(1));
        refilling.sweep();
        refilling.sweep();
        refilling.get(1, "a", shapes(1));
        assertEquals(Arrays.asList(null, null), handed, "a mesh freed by a sweep is not handed to a later build");
        assertEquals(List.of("mesh 1"), freed);
        assertEquals(0, refilling.refills());
    }

    @Test
    void layersAndComputersAreKeptApart() {
        cache.get(1, "a", shapes(1));
        cache.get(1, "b", shapes(1));
        cache.get(2, "a", shapes(1));
        assertEquals(3, cache.builds());
        assertEquals(3, cache.size());
    }

    @Test
    void aSweepFreesOnlyMeshesNotAskedFor() {
        cache.get(1, "a", shapes(1));
        String gone = cache.get(1, "b", shapes(2));
        cache.sweep();
        assertEquals(List.of(), freed, "both were asked for since the last sweep");
        cache.get(1, "a", shapes(1));
        cache.sweep();
        assertEquals(List.of(gone), freed, "the layer no frame asked for is freed");
        assertEquals(1, cache.size());
        assertEquals(2, cache.builds(), "the kept one was not built again");
    }

    @Test
    void clearFreesEverything() {
        cache.get(1, "a", shapes(1));
        cache.get(2, "a", shapes(1));
        cache.clear();
        assertEquals(2, freed.size());
        assertEquals(0, cache.size());
    }

    @Test
    void theBoundHoldsEveryPlaceButText() {
        Map<String, ArShape> shapes = new LinkedHashMap<>();
        shapes.put("s", ArShape.of(new ArShape.Sphere(-2, 0, 0, 5)));
        shapes.put("b", ArShape.of(new ArShape.Box(4, 0, 0, 1, 1, 1)));
        shapes.put("l", ArShape.of(new ArShape.Line(1, 4, 0, 50, 50, 50, 0.1, false)));
        shapes.put("t", ArShape.of(new ArShape.Text(100, 100, 100, "far", 1)));
        assertArrayEquals(new double[] {1, 2, 0, Math.sqrt(13)}, ArLayerCache.bound(shapes), 1e-9);
        assertNull(ArLayerCache.bound(Map.of("t", ArShape.of(new ArShape.Text(0, 0, 0, "x", 1)))), "text alone has no bound");
    }

    @Test
    void reachSaysAllNoneOrSome() {
        assertEquals(ArLayerCache.ALL, ArLayerCache.reach(10, 5, 15), "the far edge on the distance is in");
        assertEquals(ArLayerCache.ALL, ArLayerCache.reach(0, 0, 0));
        assertEquals(ArLayerCache.NONE, ArLayerCache.reach(30, 5, 24.9));
        assertEquals(ArLayerCache.SOME, ArLayerCache.reach(30, 5, 25), "the near edge on the distance is in");
        assertEquals(ArLayerCache.SOME, ArLayerCache.reach(10, 5, 14.9));
    }

    @Test
    void textGhostsAndMeshesAreDrawnEachFrameAndTheRestKept() {
        ResourceLocation stone = ResourceLocation.parse("minecraft:stone");
        assertTrue(ArGhosts.perFrame(new ArShape.Block(0, 0, 0, stone, Map.of())));
        assertTrue(ArGhosts.perFrame(new ArShape.Item(0, 0, 0, stone, 0.5)));
        assertTrue(ArGhosts.perFrame(new ArShape.Text(0, 0, 0, "hi", 1)));
        assertTrue(ArGhosts.perFrame(new ArShape.Mesh(List.of(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f))), "a mesh is not a unit mesh");
        assertTrue(ArGhosts.perFrame(new ArShape.Feed(0, 0, 0, 1, 1.6)), "a feed has no instance mesh: kept, it would be neither drawn nor watched");
        for (ArShape.Form kept : List.<ArShape.Form>of(new ArShape.Box(0, 0, 0, 1, 1, 1), new ArShape.Sphere(0, 0, 0, 1))) {
            assertFalse(ArGhosts.perFrame(kept));
        }
    }
}
