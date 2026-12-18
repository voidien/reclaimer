package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** {@code debug portal why} reads the pane through the blocks a body is inside as vanilla finds them, not every block its box touches. */
class PortalWhyBoxTest {

    @Test
    void aBoxFlushOnTheNextBlocksFaceIsNotInsideIt() {
        // the flyer-look case: a Mech's box (0.72 wide) whose face rests on the pane's plane at z 20000
        AABB box = new AABB(29735.64, 199.5, 19999.28, 29736.36, 200.15, 20000.0);
        BlockPos[] inside = ShipPortalTravel.blocksInside(box);
        assertEquals(new BlockPos(29735, 199, 19999), inside[0]);
        assertEquals(new BlockPos(29736, 200, 19999), inside[1], "a face flush on z 20000 only touches the pane's block, as vanilla's inset finds");
    }

    @Test
    void aBoxFlushOnItsOwnLowFaceStartsInThatBlock() {
        AABB box = new AABB(10.0, 64.0, -3.0, 10.5, 65.0, -2.5);
        BlockPos[] inside = ShipPortalTravel.blocksInside(box);
        assertEquals(new BlockPos(10, 64, -3), inside[0]);
        assertEquals(new BlockPos(10, 64, -3), inside[1], "a top face flush on y 65 leaves the block above out");
    }

    @Test
    void aBoxReachingIntoTheNextBlockIsInsideIt() {
        AABB box = new AABB(0.2, 0.2, 0.2, 1.01, 1.01, 1.01);
        BlockPos[] inside = ShipPortalTravel.blocksInside(box);
        assertEquals(new BlockPos(0, 0, 0), inside[0]);
        assertEquals(new BlockPos(1, 1, 1), inside[1]);
    }
}
