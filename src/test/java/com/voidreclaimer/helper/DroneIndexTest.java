package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DroneIndexTest {
    private static final UUID DRONE = new UUID(1L, 2L);
    private static final UUID OWNER = new UUID(3L, 4L);
    private static final HelperLinks LINKS = HelperLinks.EMPTY.withSource(new BlockPos(1, 2, 3)).withDestination(new BlockPos(4, 5, 6)).madeIn(Level.NETHER);

    private static DroneIndex.Row row(long epoch, Vec3 place) {
        return new DroneIndex.Row(DRONE, Optional.of(OWNER), Level.NETHER, place, LINKS, epoch);
    }

    @Test
    void anIndexComesBackAsSaved() {
        DroneIndex.Row owned = row(3L, new Vec3(1.5, 2.0, -7.25));
        DroneIndex.Row nobodys = new DroneIndex.Row(new UUID(5L, 6L), Optional.empty(), Level.OVERWORLD, Vec3.ZERO, HelperLinks.EMPTY, 0L);
        CompoundTag saved = withRows(List.of(owned, nobodys), List.of());
        DroneIndex read = DroneIndex.load(saved);
        assertEquals(List.of(owned, nobodys), read.rows());
        assertEquals(List.of(owned), read.ownedBy(OWNER), "the owner's drones are not found by owner");
        assertEquals(saved, read.save(new CompoundTag(), null), "the index is not written back as it was read");
        assertTrue(DroneIndex.load(new CompoundTag()).rows().isEmpty(), "an index with nothing saved has rows");
    }

    @Test
    void aRowThatCannotBeReadIsKeptAndWrittenBackUntouched() {
        CompoundTag broken = new CompoundTag();
        broken.putString("drone", "not a uuid");
        broken.putString("dimension", "some_gone_mod:far_place");
        CompoundTag saved = withRows(List.of(row(0L, Vec3.ZERO)), List.of(broken, StringTag.valueOf("a hand edit")));
        DroneIndex read = DroneIndex.load(saved);
        assertEquals(1, read.rows().size(), "the row that reads was not read");
        assertEquals(List.of(broken, StringTag.valueOf("a hand edit")), read.unread(), "a row that cannot be read was dropped");
        CompoundTag again = read.save(new CompoundTag(), null);
        assertEquals(saved, again, "a row that cannot be read was not written back as it was saved");
        assertEquals(saved, DroneIndex.load(again).save(new CompoundTag(), null), "a second round lost something");
    }

    @Test
    void aRowWithADimensionNoLongerThereIsKeptAsRead() {
        DroneIndex.Row gone = new DroneIndex.Row(DRONE, Optional.empty(),
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("some_gone_mod", "far_place")), Vec3.ZERO, HelperLinks.EMPTY, 0L);
        DroneIndex read = DroneIndex.load(withRows(List.of(gone), List.of()));
        assertEquals(List.of(gone), read.rows());
    }

    @Test
    void anOldCopyNeitherWritesOverANewerRowNorTakesItOff() {
        Map<UUID, DroneIndex.Row> rows = new LinkedHashMap<>();
        assertTrue(DroneIndex.put(rows, row(2L, Vec3.ZERO)));
        assertFalse(DroneIndex.put(rows, row(2L, Vec3.ZERO)), "the same row again counts as a change");
        assertFalse(DroneIndex.put(rows, row(1L, new Vec3(9.0, 9.0, 9.0))), "an old copy wrote over a newer row");
        assertEquals(Vec3.ZERO, rows.get(DRONE).place());
        assertTrue(DroneIndex.put(rows, row(2L, new Vec3(1.0, 0.0, 0.0))), "the same copy moving did not write");
        assertTrue(DroneIndex.put(rows, row(3L, new Vec3(2.0, 0.0, 0.0))), "a newer copy did not write");
        assertFalse(DroneIndex.remove(rows, DRONE, 2L), "an old copy's end took the newer row off");
        assertTrue(rows.containsKey(DRONE));
        assertTrue(DroneIndex.remove(rows, DRONE, 3L));
        assertFalse(rows.containsKey(DRONE));
        assertFalse(DroneIndex.remove(rows, DRONE, 3L), "a row that is not there was taken off");
    }

    @Test
    void aDroneLeavesItsRowOnlyByLeavingItsChunkOrDimension() {
        DroneIndex.Row at = row(0L, new Vec3(1.0, 64.0, 1.0));
        assertFalse(DroneIndex.left(at, Level.NETHER, new Vec3(15.5, 0.0, 15.5)), "a move within the chunk counts");
        assertTrue(DroneIndex.left(at, Level.NETHER, new Vec3(16.5, 64.0, 1.0)), "a move to the next chunk does not count");
        assertTrue(DroneIndex.left(at, Level.NETHER, new Vec3(1.0, 64.0, -0.5)), "a move to the chunk behind does not count");
        assertTrue(DroneIndex.left(at, Level.OVERWORLD, new Vec3(1.0, 64.0, 1.0)), "a change of dimension does not count");
    }

    private static CompoundTag withRows(List<DroneIndex.Row> rows, List<Tag> unread) {
        CompoundTag tag = new CompoundTag();
        Map<UUID, DroneIndex.Row> map = new LinkedHashMap<>();
        rows.forEach(row -> DroneIndex.put(map, row));
        DroneIndex.ROWS.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, new com.voidreclaimer.registry.ModCodecs.Kept<>(List.copyOf(map.values()), unread))
                .result().ifPresent(encoded -> tag.put("drones", encoded));
        return tag;
    }
}
