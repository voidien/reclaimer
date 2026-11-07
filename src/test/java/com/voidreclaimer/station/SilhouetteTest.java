package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SilhouetteTest {
    private static List<BlockPos> box(int sx, int sy, int sz) {
        List<BlockPos> cells = new ArrayList<>();
        for (int x = 0; x < sx; x++) {
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    cells.add(new BlockPos(x, y, z));
                }
            }
        }
        return cells;
    }

    @Test
    void aCubeHasTwelveEdges() {
        List<Silhouette.Edge> edges = Silhouette.edges(List.of(BlockPos.ZERO));
        assertEquals(12, edges.size());
        assertEquals(12, new HashSet<>(edges).size(), "each once");
        for (Silhouette.Edge edge : edges) {
            assertEquals(1, edge.from().distManhattan(edge.to()), "one block long, along one axis");
        }
    }

    @Test
    void twoCellsSideBySideShowNoSeam() {
        // A 2 x 1 x 1 box: four long edges of two blocks each and two ends of four, 8 + 8 = 16 one-block edges, none across the middle.
        List<Silhouette.Edge> edges = Silhouette.edges(box(2, 1, 1));
        assertEquals(16, edges.size());
        for (Silhouette.Edge edge : edges) {
            boolean acrossTheMiddle = edge.from().getX() == 1 && edge.to().getX() == 1;
            assertTrue(!acrossTheMiddle, "no seam at x = 1: " + edge);
        }
    }

    @Test
    void aWallIsOnePanel() {
        // A 4 x 4 x 1 wall: only its rim, 4 sides of 4 units on each of two faces, plus the 4 corners' depth edges.
        assertEquals(4 * 4 * 2 + 4, Silhouette.edges(box(4, 4, 1)).size());
    }

    @Test
    void aBoxOutlineIsTwelveLines() {
        assertEquals(12, Silhouette.outline(List.of(BlockPos.ZERO)).size());
        assertEquals(12, Silhouette.outline(box(2, 1, 1)).size(), "the long edges joined");
        assertEquals(12, Silhouette.outline(box(5, 3, 7)).size());
        assertTrue(Silhouette.outline(box(2, 1, 1)).contains(new Silhouette.Edge(BlockPos.ZERO, new BlockPos(2, 0, 0))));
    }

    @Test
    void aGapKeepsTwoLines() {
        // Two cubes with a gap of one: their edges on the same lines stay apart.
        assertEquals(24, Silhouette.outline(List.of(BlockPos.ZERO, new BlockPos(2, 0, 0))).size());
    }

    @Test
    void anInsideCornerIsDrawn() {
        // An L of three cells: the crease where the two arms meet is an edge of the outline.
        List<Silhouette.Edge> edges = Silhouette.edges(List.of(BlockPos.ZERO, new BlockPos(1, 0, 0), new BlockPos(0, 1, 0)));
        Silhouette.Edge crease = new Silhouette.Edge(new BlockPos(1, 1, 0), new BlockPos(1, 1, 1));
        assertTrue(edges.contains(crease), "the inner corner's crease");
    }

    @Test
    void cellsTouchingOnlyAtAnEdgeDrawItOnce() {
        List<Silhouette.Edge> edges = Silhouette.edges(List.of(BlockPos.ZERO, new BlockPos(1, 1, 0)));
        assertEquals(24 - 1, edges.size(), "two cubes, their shared edge once");
    }
}
