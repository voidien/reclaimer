package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.BayShape;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class BayTestBoxTest {
    @Test
    void theBoxKeepsTheMarginClearOnEverySideWithTheFrameOutsideIt() {
        BlockPos[] corners = BayTestBox.corners(new AABB(10.2, 20.0, -3.5, 13.0, 22.4, -1.0), 2);
        assertEquals(new BlockPos(7, 17, -7), corners[0]);
        assertEquals(new BlockPos(15, 25, 1), corners[1]);
    }

    @Test
    void theEdgesAreExactlyTheBoxsEdgesEachOnce() {
        BlockPos min = new BlockPos(0, 0, 0);
        BlockPos max = new BlockPos(4, 3, 5);
        var edges = BayTestBox.edges(min, max);
        assertEquals(4 * (5 + 4 + 6) - 16, edges.size());
        BayShape.Box box = new BayShape.Box(min, max);
        assertTrue(edges.stream().allMatch(box::onEdge));
        int onEdge = 0;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            onEdge += box.onEdge(pos) ? 1 : 0;
        }
        assertEquals(onEdge, edges.size());
    }
}
