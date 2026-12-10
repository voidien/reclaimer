package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** Derelict satellites (swarm-derelicts): how many a worn launch comes down as, where, and the bounded saved list. */
class SwarmDerelictsTest {
    @Test
    void aShareOfTheWornComesDownCappedPerWear() {
        assertEquals(0, SwarmDerelicts.howMany(10, 0.02, 1, 0.21), "a 20% chance came down at a roll of 0.21");
        assertEquals(1, SwarmDerelicts.howMany(10, 0.02, 1, 0.19), "a 20% chance did not come down at a roll of 0.19");
        assertEquals(2, SwarmDerelicts.howMany(100, 0.025, 5, 0.6), "100 at 2.5% is 2 and a half: 2 at a roll of 0.6");
        assertEquals(3, SwarmDerelicts.howMany(100, 0.025, 5, 0.4), "100 at 2.5% is 2 and a half: 3 at a roll of 0.4");
        assertEquals(1, SwarmDerelicts.howMany(5_000, 0.02, 1, 0.0), "more than the most for one wear");
        assertEquals(0, SwarmDerelicts.howMany(5_000, 0.0, 1, 0.0), "a share of 0 still let one down");
        assertEquals(0, SwarmDerelicts.howMany(5_000, 0.5, 0, 0.0), "a most of 0 still let one down");
        assertEquals(0, SwarmDerelicts.howMany(0, 1.0, 1, 0.0), "nothing worn and one came down");
        assertEquals(1, SwarmDerelicts.howMany(1, 1.0, 4, 0.99), "a share of 1 is every worn satellite");
    }

    @Test
    void aDerelictComesDownWithinItsRingAndTheLevel() {
        BlockPos anchor = new BlockPos(1_000, 100, -2_000);
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 2_000; i++) {
            BlockPos at = SwarmDerelicts.spot(anchor, random, 80, 110);
            double across = Math.hypot(at.getX() - anchor.getX(), at.getZ() - anchor.getZ());
            assertTrue(across >= SwarmDerelicts.NEAREST - 2 && across <= SwarmDerelicts.FARTHEST + 2, "came down " + across + " across");
            assertTrue(at.getY() >= 80 && at.getY() <= 110, "came down at height " + at.getY());
        }
        assertEquals(SwarmDerelicts.spot(anchor, RandomSource.create(42), 0, 300), SwarmDerelicts.spot(anchor, RandomSource.create(42), 0, 300),
                "the same seed came down in two places");
    }

    @Test
    void theWaitingListIsBoundedAndSaved() {
        DerelictsWaiting list = DerelictsWaiting.NONE;
        for (int i = 0; i < DerelictsWaiting.MOST + 5; i++) {
            list = list.with(new DerelictsWaiting.Waiting(new BlockPos(i, 64, -i), i));
        }
        assertEquals(DerelictsWaiting.MOST, list.waiting().size(), "more than the most wait");
        DerelictsWaiting full = list;
        assertSame(full, full.with(new DerelictsWaiting.Waiting(BlockPos.ZERO, 99)), "a full list took one more");
        DerelictsWaiting less = list.without(List.of(list.waiting().getFirst()));
        assertEquals(DerelictsWaiting.MOST - 1, less.waiting().size());
        assertTrue(less.hasRoom());
        var saved = DerelictsWaiting.CODEC.encodeStart(JsonOps.INSTANCE, less).getOrThrow();
        assertEquals(less, DerelictsWaiting.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow(), "the list did not come back as saved");
    }
}
