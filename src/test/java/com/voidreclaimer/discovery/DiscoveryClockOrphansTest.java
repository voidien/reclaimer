package com.voidreclaimer.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** The rocks an ended run could not find, kept in the saved discovery clock until they load (rock-orphans-saved). */
class DiscoveryClockOrphansTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void aKeptRockComesBackFromASaveWithItsKeepWithin() {
        DiscoveryClock clock = new DiscoveryClock();
        clock.orphan(FIRST, 128);
        clock.orphan(SECOND, 64);
        DiscoveryClock read = DiscoveryClock.load(clock.save(new CompoundTag(), null), null);
        assertEquals(List.of(new DiscoveryClock.Orphan(FIRST, 128), new DiscoveryClock.Orphan(SECOND, 64)), read.orphans());
    }

    @Test
    void aSaveFromBeforeTheListReadsWithNone() {
        CompoundTag old = new CompoundTag();
        CompoundTag inner = new CompoundTag();
        CompoundTag next = new CompoundTag();
        next.putLong("void_reclaimer:comet", 1234L);
        inner.put("next", next);
        old.put("clock", inner);
        DiscoveryClock read = DiscoveryClock.load(old, null);
        assertEquals(List.of(), read.orphans());
        assertEquals(Map.of(com.voidreclaimer.VoidReclaimer.id("comet"), 1234L), read.next());
    }

    @Test
    void aRowThatCannotBeReadIsLetGoAndTheRestKept() {
        DiscoveryClock clock = new DiscoveryClock();
        clock.orphan(FIRST, 128);
        CompoundTag saved = clock.save(new CompoundTag(), null);
        CompoundTag bad = new CompoundTag();
        bad.putString("ship", "not an id");
        bad.putDouble("keep_within", 10);
        ListTag rows = saved.getCompound("clock").getList("orphans", Tag.TAG_COMPOUND);
        rows.add(0, bad);
        DiscoveryClock read = DiscoveryClock.load(saved, null);
        assertEquals(List.of(new DiscoveryClock.Orphan(FIRST, 128)), read.orphans());
    }

    @Test
    void aRockIsKeptOnceTheFirstRowStanding() {
        DiscoveryClock clock = new DiscoveryClock();
        clock.orphan(FIRST, 128);
        clock.orphan(FIRST, 5);
        assertEquals(List.of(new DiscoveryClock.Orphan(FIRST, 128)), clock.orphans());
        assertTrue(clock.isDirty());
    }

    @Test
    void pastTheMostTheOldestIsLetGo() {
        DiscoveryClock clock = new DiscoveryClock();
        for (int i = 0; i <= DiscoveryClock.MOST_ORPHANS; i++) {
            clock.orphan(new UUID(0, i), 1);
        }
        List<DiscoveryClock.Orphan> kept = clock.orphans();
        assertEquals(DiscoveryClock.MOST_ORPHANS, kept.size());
        assertEquals(new UUID(0, 1), kept.get(0).ship());
        assertEquals(new UUID(0, DiscoveryClock.MOST_ORPHANS), kept.get(kept.size() - 1).ship());
    }

    @Test
    void aFinishedRockIsLetGo() {
        DiscoveryClock clock = new DiscoveryClock();
        clock.orphan(FIRST, 128);
        clock.orphan(SECOND, 64);
        clock.finished(new DiscoveryClock.Orphan(FIRST, 128));
        assertEquals(List.of(new DiscoveryClock.Orphan(SECOND, 64)), clock.orphans());
        assertEquals(Tag.TAG_LIST, DiscoveryClock.Saved.CODEC.encodeStart(NbtOps.INSTANCE, clock.saved()).getOrThrow() instanceof CompoundTag c
                ? c.get("orphans").getId() : -1);
    }
}
