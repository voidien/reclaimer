package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * {@link QuadStrip}: a strip of ribbons draws exactly the triangles the same quads draw as {@code QUADS} ({@code (v0, v1, v2)} and
 * {@code (v2, v3, v0)}), in their order and with their colours, and the joins between ribbons draw nothing.
 */
class QuadStripTest {
    /** A vertex as written: its id (carried as x) and its colour. */
    private record Vertex(int id, int argb) {}

    private final List<Vertex> written = new ArrayList<>();
    private final QuadStrip strip = new QuadStrip();

    private void start() {
        strip.begin((x, y, z, argb) -> written.add(new Vertex((int) x, argb)));
    }

    /**
     * A ribbon of {@code quads} quads whose points have ids from {@code first}: edge {@code k}'s inner point ({@code v0} of quad
     * {@code k}, {@code v3} of quad {@code k - 1}) is {@code first + 2k}, its outer one ({@code v1}, {@code v2}) {@code first + 2k + 1};
     * each point's colour is its id times 7.
     */
    private void ribbon(int first, int quads) {
        strip.ribbon();
        for (int k = 0; k <= quads; k++) {
            int inner = first + 2 * k, outer = inner + 1;
            strip.pair(outer, 0, 0, outer * 7, inner, 0, 0, inner * 7);
        }
    }

    /** The triangles {@code QUADS} draws for the same ribbon, each as its set of ids. */
    private static List<Set<Integer>> quadTriangles(int first, int quads) {
        List<Set<Integer>> out = new ArrayList<>();
        for (int k = 0; k < quads; k++) {
            int v0 = first + 2 * k, v1 = v0 + 1, v2 = v0 + 3, v3 = v0 + 2;
            out.add(Set.of(v0, v1, v2));
            out.add(Set.of(v2, v3, v0));
        }
        return out;
    }

    /** The strip's triangles with any area: each three in a row, less those with a vertex twice. */
    private List<Set<Integer>> stripTriangles() {
        List<Set<Integer>> out = new ArrayList<>();
        for (int i = 0; i + 2 < written.size(); i++) {
            int a = written.get(i).id(), b = written.get(i + 1).id(), c = written.get(i + 2).id();
            if (a != b && b != c && a != c) {
                out.add(Set.of(a, b, c));
            }
        }
        return out;
    }

    @Test
    void aRibbonDrawsItsQuadsOwnTrianglesWithHalfTheVertices() {
        start();
        ribbon(0, 6);
        assertEquals(quadTriangles(0, 6), stripTriangles());
        assertEquals(14, written.size(), "2 (n + 1) vertices for n quads, where QUADS writes 4 n");
        assertEquals(14, strip.vertices());
    }

    @Test
    void ribbonsAreJoinedByTwoRepeatsThatDrawNothing() {
        start();
        ribbon(0, 3);
        ribbon(100, 2);
        ribbon(200, 1);
        List<Set<Integer>> expected = new ArrayList<>(quadTriangles(0, 3));
        expected.addAll(quadTriangles(100, 2));
        expected.addAll(quadTriangles(200, 1));
        assertEquals(expected, stripTriangles());
        assertEquals(8 + 6 + 4 + 2 * 2, written.size());
    }

    @Test
    void aNewStripStartsWithNoJoin() {
        start();
        ribbon(0, 2);
        written.clear();
        start();
        ribbon(50, 2);
        assertEquals(quadTriangles(50, 2), stripTriangles());
        assertEquals(6, written.size());
        assertEquals(51, written.get(0).id(), "the ribbon's first edge, outer point first");
    }

    @Test
    void eachPointKeepsItsOwnColour() {
        start();
        ribbon(0, 2);
        ribbon(30, 1);
        for (Vertex vertex : written) {
            assertEquals(vertex.id() * 7, vertex.argb(), "point " + vertex.id());
        }
    }

    @Test
    void coloursAreTruncatedFromFloatChannelsAsVanillaDoes() {
        // VertexConsumer.setColor(float...) takes (int) (channel * 255) of each, and the builder keeps each one's low byte.
        assertEquals(0xCC_FF_7F_3F, QuadStrip.argb(1f, 0.5f, 0.25f, 0.8f));
        assertEquals(0x00_00_00_00, QuadStrip.argb(0f, 0f, 0f, 0f));
        assertEquals(0x7F_7F_7F_7F, QuadStrip.argb(0.5f, 0.5f, 0.5f, 0.5f), "every channel truncates, none rounds");
        assertEquals((byte) (int) (1.2f * 255f) & 0xFF, (QuadStrip.argb(1.2f, 0f, 0f, 1f) >> 16) & 0xFF, "a channel over 1 wraps as a byte");
        assertEquals((byte) (int) (-0.1f * 255f) & 0xFF, QuadStrip.argb(0f, 0f, -0.1f, 1f) & 0xFF, "and one under 0");
        assertEquals((byte) (int) (1.5f * 255f) & 0xFF, QuadStrip.argb(0f, 0f, 0f, 1.5f) >>> 24, "alpha too");
    }
}
