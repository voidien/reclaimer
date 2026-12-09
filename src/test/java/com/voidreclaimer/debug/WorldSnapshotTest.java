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

    /** A vessel's id goes through the file (snapshot-keep-ids), and a file of version 1, with none, reads as a vessel with no id. */
    @Test
    void aVesselsIdIsSavedAndAnOldFileHasNone() {
        java.util.UUID id = new java.util.UUID(7, 9);
        WorldSnapshot.Vessel vessel = new WorldSnapshot.Vessel(id, "deck", new net.minecraft.nbt.CompoundTag(), new org.joml.Vector3d(1, 2, 3),
                new org.joml.Quaterniond(), new org.joml.Vector3d(0.5, 0, 0), new org.joml.Vector3d());
        WorldSnapshot.Snapshot snapshot = new WorldSnapshot.Snapshot(net.minecraft.world.level.Level.OVERWORLD, new BlockPos(1, 2, 3), 4,
                new net.minecraft.nbt.CompoundTag(), java.util.List.of(vessel), java.util.List.of());
        net.minecraft.nbt.CompoundTag tag = WorldSnapshot.save(snapshot);
        assertEquals(2, tag.getInt("version"));
        WorldSnapshot.Vessel back = WorldSnapshot.load(tag).vessels().getFirst();
        assertEquals(id, back.id());
        assertEquals("deck", back.name());
        assertEquals(0.5, back.linear().x, 1e-12);
        ((net.minecraft.nbt.CompoundTag) tag.getList("vessels", net.minecraft.nbt.Tag.TAG_COMPOUND).get(0)).remove("id");
        tag.putInt("version", 1);
        assertNull(WorldSnapshot.load(tag).vessels().getFirst().id(), "a version 1 vessel has no id");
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
