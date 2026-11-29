package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link SpinFields#within}: a spinning ship throws what is within its own blocks' bounds, both corner blocks in, in its frame. */
class SpinBoundsTest {
    @Test
    void aPointAmongTheBlocksIsWithin() {
        assertTrue(SpinFields.within(new Vec3(2.5, 1.5, -3.5), -4, 0, -4, 4, 5, 4));
    }

    @Test
    void theFarFacesOfTheLastBlocksAreStillWithin() {
        assertTrue(SpinFields.within(new Vec3(5.0, 6.0, 5.0), -4, 0, -4, 4, 5, 4), "the far corner of the last block");
        assertTrue(SpinFields.within(new Vec3(-4.0, 0.0, -4.0), -4, 0, -4, 4, 5, 4), "the near corner of the first block");
    }

    @Test
    void aPointPastAnyFaceIsNot() {
        assertFalse(SpinFields.within(new Vec3(5.01, 1.0, 0.0), -4, 0, -4, 4, 5, 4), "past +x");
        assertFalse(SpinFields.within(new Vec3(0.0, -0.01, 0.0), -4, 0, -4, 4, 5, 4), "under the bottom");
        assertFalse(SpinFields.within(new Vec3(0.0, 1.0, -4.01), -4, 0, -4, 4, 5, 4), "past -z");
        assertFalse(SpinFields.within(new Vec3(0.0, 6.01, 0.0), -4, 0, -4, 4, 5, 4), "over the top");
    }
}
