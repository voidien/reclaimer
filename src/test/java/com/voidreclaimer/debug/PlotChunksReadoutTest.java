package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class PlotChunksReadoutTest {
    @Test
    void anLShapedVesselsEmptyCornerHasNoHolderAndIsMappedAsSuch() {
        // Chunks (0,0), (1,0) and (0,1) hold blocks; the corner (1,1) holds none. (1,0) is held but not loaded.
        Set<Long> holders = Set.of(ChunkPos.asLong(0, 0), ChunkPos.asLong(1, 0), ChunkPos.asLong(0, 1));
        List<String> lines = PlotChunksReadout.lines("vessel", 0, 1, 0, 1, holders, at -> at != ChunkPos.asLong(1, 0));
        assertTrue(lines.get(0).contains("spans 2 x 2 chunks (0..1, 0..1): 3 with a Sable holder (2 of them loaded), 1 with none"), lines.get(0));
        assertEquals("  #h  z 0", lines.get(2));
        assertEquals("  #.  z 1", lines.get(3));
        assertEquals(4, lines.size());
    }

    @Test
    void aHolderOutsideTheBoxIsCounted() {
        Set<Long> holders = Set.of(ChunkPos.asLong(0, 0), ChunkPos.asLong(5, 5));
        List<String> lines = PlotChunksReadout.lines("vessel", 0, 0, 0, 0, holders, at -> true);
        assertTrue(lines.get(0).endsWith("and 1 holder outside the box"), lines.get(0));
    }

    @Test
    void aBoxTooWideForAMapIsCountedOnly() {
        List<String> lines = PlotChunksReadout.lines("vessel", 0, PlotChunksReadout.MAX_MAP, 0, 0, Set.of(), at -> true);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).contains("0 with a Sable holder (0 of them loaded), " + (PlotChunksReadout.MAX_MAP + 1) + " with none"), lines.get(0));
        assertTrue(lines.get(1).contains("no map"));
    }
}
