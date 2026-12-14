package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class StationSharesTest {
    private static final UUID A = UUID.nameUUIDFromBytes("a".getBytes()), B = UUID.nameUUIDFromBytes("b".getBytes());

    @Test
    void aPlayerIsAddedOnceAndTakenOffOnce() {
        StationShares shares = new StationShares();
        assertTrue(shares.set(A, true));
        assertFalse(shares.set(A, true), "a second add changes nothing");
        assertTrue(shares.set(B, true));
        assertEquals(List.of(A, B), shares.players(), "kept in the order they were added");
        assertTrue(shares.set(A, false));
        assertFalse(shares.set(A, false), "taking off one not on it changes nothing");
        assertEquals(List.of(B), shares.players());
    }

    @Test
    void theListRoundTripsAndAnEmptyOneSavesNothing() {
        StationShares shares = new StationShares();
        CompoundTag empty = new CompoundTag();
        shares.save(empty);
        assertFalse(empty.contains(StationShares.TAG), "an empty list writes nothing, so old saves look as before");
        shares.set(B, true);
        shares.set(A, true);
        CompoundTag tag = new CompoundTag();
        shares.save(tag);
        StationShares read = new StationShares();
        read.set(A, true);
        read.load(tag);
        assertEquals(List.of(B, A), read.players(), "read back whole, in order, over what was there");
        read.load(new CompoundTag());
        assertEquals(List.of(), read.players(), "a save with no list reads as an empty one");
        net.minecraft.nbt.ListTag bad = tag.getList(StationShares.TAG, net.minecraft.nbt.Tag.TAG_INT_ARRAY).copy();
        bad.add(1, new net.minecraft.nbt.IntArrayTag(new int[] {1, 2, 3}));
        tag.put(StationShares.TAG, bad);
        read.load(tag);
        assertEquals(List.of(B, A), read.players(), "an entry that is no player id is skipped alone");
    }
}
