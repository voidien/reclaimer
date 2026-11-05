package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class ShipShapeTest {
    private static double volume(List<AABB> boxes) {
        return boxes.stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
    }

    private static boolean covers(List<AABB> boxes, BlockPos pos) {
        return boxes.stream().anyMatch(box -> box.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
    }

    @Test
    void aDeckIsOneBox() {
        Set<BlockPos> deck = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(-2, 0, -2, 2, 0, 2)) {
            deck.add(pos.immutable());
        }
        List<AABB> boxes = ShipShape.boxes(deck, List.of());
        assertEquals(List.of(new AABB(-2, 0, -2, 3, 1, 3)), boxes);
    }

    @Test
    void aHollowHullIsFilledExactlyByAFewBoxes() {
        Set<BlockPos> hull = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 4, 4, 4)) {
            if (pos.getX() == 0 || pos.getX() == 4 || pos.getY() == 0 || pos.getY() == 4 || pos.getZ() == 0 || pos.getZ() == 4) {
                hull.add(pos.immutable());
            }
        }
        List<AABB> boxes = ShipShape.boxes(hull, List.of());
        // Exactly the 98 blocks of the shell: as much volume as blocks, and every block inside a box, so no box overlaps another or the hollow.
        assertEquals(98.0, volume(boxes), 1e-9);
        hull.forEach(pos -> assertTrue(covers(boxes, pos), "not covered: " + pos));
        assertTrue(!covers(boxes, new BlockPos(2, 2, 2)), "the hollow is filled");
        assertTrue(boxes.size() <= 10, "too many boxes: " + boxes.size());
    }

    @Test
    void anLIsTwoBoxesAndPartsStayAsTheyAre() {
        Set<BlockPos> l = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(2, 0, 0), new BlockPos(0, 0, 1), new BlockPos(0, 0, 2));
        AABB slab = new AABB(5, 0, 5, 6, 0.5, 6);
        List<AABB> boxes = ShipShape.boxes(l, List.of(slab));
        assertEquals(3, boxes.size());
        assertEquals(5.5, volume(boxes), 1e-9);
        assertTrue(boxes.contains(slab));
    }
}
