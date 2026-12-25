package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Something many blocks long grows out from a hull into chunks that are only made as a block comes near. */
class PlotRoomTest {
    /** Ten blocks in a row, the far end first, each settable only beside one that stands. */
    @Test
    void aRowGrowsFromTheHullWhicheverEndComesFirst() {
        Set<BlockPos> stands = new HashSet<>(Set.of(BlockPos.ZERO));
        Map<BlockPos, String> row = new LinkedHashMap<>();
        for (int x = 10; x > 0; x--) {
            row.put(new BlockPos(x, 0, 0), "block " + x);
        }
        assertEquals(Map.of(), PlotRoom.fill(row, (pos, what) -> stands.contains(pos.west()) && stands.add(pos)));
        assertEquals(11, stands.size());
        assertEquals(10, row.size(), "what was asked for is left as it was");
    }

    @Test
    void whatCanNeverBeSetIsGivenBackAndTheRestStands() {
        BlockPos never = new BlockPos(5, 0, 0);
        Set<BlockPos> stands = new HashSet<>();
        assertEquals(Map.of(never, "a"), PlotRoom.fill(Map.of(never, "a", BlockPos.ZERO, "b"), (pos, what) -> !pos.equals(never) && stands.add(pos)));
        assertEquals(Set.of(BlockPos.ZERO), stands);
    }
}
