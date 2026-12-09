package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

/** The snapshot's refusals and its cube ({@link WorldSnapshot}). */
class WorldSnapshotTest {
    @Test
    void aReleasedGameRefusesEverySnapshot() {
        assertNotNull(WorldSnapshot.refusal(true, "spot", 4));
        assertNull(WorldSnapshot.refusal(false, "spot", 4));
    }

    @Test
    void aNameIsShortLowerCaseAndStaysInItsFolder() {
        assertNull(WorldSnapshot.refusal(false, "ring_test-2", 4));
        assertNotNull(WorldSnapshot.refusal(false, "", 4));
        assertNotNull(WorldSnapshot.refusal(false, "../level", 4));
        assertNotNull(WorldSnapshot.refusal(false, "Spot", 4));
        assertNotNull(WorldSnapshot.refusal(false, "a".repeat(41), 4));
    }

    @Test
    void theRadiusIsCapped() {
        assertNull(WorldSnapshot.refusal(false, "spot", WorldSnapshot.MOST_RADIUS));
        assertNotNull(WorldSnapshot.refusal(false, "spot", WorldSnapshot.MOST_RADIUS + 1));
        assertNotNull(WorldSnapshot.refusal(false, "spot", 0));
    }

    @Test
    void theCubeHoldsItsBlocksWhole() {
        BoundingBox box = WorldSnapshot.box(new BlockPos(10, 20, 30), 2);
        assertEquals(5, box.getXSpan());
        assertEquals(8, box.minX());
        assertEquals(32, box.maxZ());
        assertTrue(WorldSnapshot.inside(box, 8.0, 18.0, 28.0));
        assertTrue(WorldSnapshot.inside(box, 12.9, 22.9, 32.9));
        assertFalse(WorldSnapshot.inside(box, 7.9, 20, 30));
        assertFalse(WorldSnapshot.inside(box, 13.1, 20, 30));
    }
}
