package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The formed Repair Bay's outline (crash plan PR 11, bay-look): just outside its frame's blocks, in the colour of what it does. */
class RepairBayOutlineTest {
    @Test
    void theOutlineRunsJustOutsideEveryFrameBlock() {
        BayShape.Box box = new BayShape.Box(new BlockPos(10, 200, -5), new BlockPos(14, 204, -1));
        AABB line = RepairBayOutline.outline(box, RepairBayOutline.LIFT);
        assertEquals(10 - RepairBayOutline.LIFT, line.minX, 1e-9);
        assertEquals(-5 - RepairBayOutline.LIFT, line.minZ, 1e-9);
        // The far corner block's far faces are at max + 1.
        assertEquals(15 + RepairBayOutline.LIFT, line.maxX, 1e-9);
        assertEquals(205 + RepairBayOutline.LIFT, line.maxY, 1e-9);
        assertEquals(0 + RepairBayOutline.LIFT, line.maxZ, 1e-9);
        AABB glow = RepairBayOutline.outline(box, RepairBayOutline.GLOW_LIFT);
        assertTrue(glow.minX < line.minX && glow.maxY > line.maxY, "the glow runs outside the line");
        assertTrue(RepairBayOutline.GLOW_LIFT > RepairBayOutline.LIFT && RepairBayOutline.LIFT > 0, "both lines stand off the blocks");
    }

    @Test
    void aFormedBayIsCyanHoldingGreenCrowdedAmberAndOneNotFormedDrawsNothing() {
        assertEquals(Kit.CYAN, RepairBayOutline.colour(Status.FORMED));
        assertEquals(Kit.OK, RepairBayOutline.colour(Status.HOLDING));
        assertEquals(Kit.CAUTION, RepairBayOutline.colour(Status.CROWDED));
        assertEquals(Kit.CYAN_DIM, RepairBayOutline.colour(Status.LET_GO));
        assertEquals(Kit.CYAN_DIM, RepairBayOutline.colour(Status.UNLOADED));
        // The work (bay-work): green while it works on what it holds, amber while it waits, dim once done and let go.
        assertEquals(Kit.OK, RepairBayOutline.colour(Status.WORKING));
        assertEquals(Kit.CAUTION, RepairBayOutline.colour(Status.SHORT));
        assertEquals(Kit.CYAN_DIM, RepairBayOutline.colour(Status.DONE));
        for (Status status : new Status[] {Status.OPEN, Status.TOO_SMALL, Status.TOO_BIG, Status.ON_SHIP}) {
            assertEquals(0, RepairBayOutline.colour(status), status + " draws an outline");
        }
        assertEquals(0, RepairBayOutline.colour(null));
        assertNotEquals(RepairBayOutline.colour(Status.FORMED), RepairBayOutline.colour(Status.HOLDING), "holding looks like empty");
    }

    @Test
    void theDistanceIsToTheNearestPointOfTheBox() {
        AABB box = new AABB(0, 0, 0, 10, 10, 10);
        assertEquals(0, RepairBayOutline.distanceSq(box, new Vec3(5, 5, 5)), 1e-9, "inside");
        assertEquals(9, RepairBayOutline.distanceSq(box, new Vec3(13, 5, 5)), 1e-9);
        assertEquals(4 + 9 + 16, RepairBayOutline.distanceSq(box, new Vec3(-2, 13, 14)), 1e-9);
        // A big bay's far side does not count: standing by its near face it is in range.
        AABB big = new AABB(0, 0, 0, 256, 256, 256);
        assertTrue(RepairBayOutline.distanceSq(big, new Vec3(-5, 128, 128)) < RepairBayOutline.RANGE * RepairBayOutline.RANGE);
    }
}
