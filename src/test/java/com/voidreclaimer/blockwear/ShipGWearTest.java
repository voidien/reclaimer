package com.voidreclaimer.blockwear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** G-force wear's plain rules (block wear PR 9b). */
class ShipGWearTest {
    @Test
    void aVesselWearsInStepWithHowFarOverItsLimitItIs() {
        assertEquals(0.0, ShipGWear.wearsPerSecond(3.0, 4.0, 4.0), 1e-12, "under the limit nothing wears");
        assertEquals(0.0, ShipGWear.wearsPerSecond(4.0, 4.0, 4.0), 1e-12, "at the limit nothing wears");
        assertEquals(0.4, ShipGWear.wearsPerSecond(4.4, 4.0, 4.0), 1e-12, "10% over wears a tenth of the rate");
        assertEquals(4.0, ShipGWear.wearsPerSecond(8.0, 4.0, 4.0), 1e-12, "twice the limit wears the rate");
        assertEquals(ShipGWear.MOST_PER_SECOND, ShipGWear.wearsPerSecond(400.0, 4.0, 4.0), 1e-12, "never more than one a tick");
        assertEquals(0.0, ShipGWear.wearsPerSecond(40.0, 0.0, 4.0), 1e-12, "a limit of 0 is off");
        assertEquals(0.0, ShipGWear.wearsPerSecond(40.0, 4.0, 0.0), 1e-12, "a rate of 0 is off");
        assertEquals(0.0, ShipGWear.wearsPerSecond(Double.NaN, 4.0, 4.0), 1e-12, "a load that is not a number wears nothing");
    }

    @Test
    void theFurthestBlocksWearFirstPastThoseResting() {
        List<BlockPos> line = new ArrayList<>();
        for (int x = 0; x <= 8; x++) {
            line.add(new BlockPos(x, 0, 0));
        }
        line.add(new BlockPos(0, 0, 1));
        // Its middle drawn west by the tenth block: the east end is the furthest, then the two west corners.
        Vec3 centre = new Vec3(4.1, 0.5, 0.6);
        assertEquals(List.of(new BlockPos(8, 0, 0)), ShipGWear.furthest(line, centre, Set.of(), 1));
        assertEquals(Set.of(new BlockPos(8, 0, 0), new BlockPos(0, 0, 0), new BlockPos(0, 0, 1)),
                Set.copyOf(ShipGWear.furthest(line, centre, Set.of(), 3)));
        assertEquals(new BlockPos(8, 0, 0), ShipGWear.furthest(line, centre, Set.of(), 3).get(0), "the furthest comes first");
        // One that wore lately rests, and the next furthest takes its place.
        assertEquals(List.of(new BlockPos(0, 0, 1)), ShipGWear.furthest(line, centre, Set.of(new BlockPos(8, 0, 0)), 1));
        assertEquals(10, ShipGWear.furthest(line, centre, Set.of(), 50).size(), "no more than there are");
        assertEquals(List.of(), ShipGWear.furthest(line, centre, Set.of(), 0));
    }
}
