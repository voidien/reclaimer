package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Which of a ship's plot chunks the Replicator looks in for dust stores: those with a part within range of the body, across. */
class NearbyDustTest {
    @Test
    void aChunkThePointIsInIsNear() {
        assertTrue(NearbyDust.nearChunk(new ChunkPos(2, 3), new Vec3(40, 70, 56), 0.5));
    }

    @Test
    void aChunkIsNearByItsNearestEdgeNotItsMiddle() {
        // The chunk (1, 0) spans x 16 to 32; a point at x 9 is 7 from its edge and 15 from its middle.
        assertTrue(NearbyDust.nearChunk(new ChunkPos(1, 0), new Vec3(9, 0, 8), 8));
        assertFalse(NearbyDust.nearChunk(new ChunkPos(1, 0), new Vec3(7.5, 0, 8), 8));
    }

    @Test
    void aCornerCountsByItsDistanceAcross() {
        // The corner (16, 16) is 7.07 from (11, 11) across: near at 8, not at 7.
        assertTrue(NearbyDust.nearChunk(new ChunkPos(1, 1), new Vec3(11, 100, 11), 8));
        assertFalse(NearbyDust.nearChunk(new ChunkPos(1, 1), new Vec3(11, 100, 11), 7));
    }
}
