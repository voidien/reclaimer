package com.voidreclaimer.space;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnSpreadTest {
    private static final Vec3 SPAWN = new Vec3(0.5, 64, 0.5);

    @Test
    void theFirstArrivalTakesTheSpawnItself() {
        assertEquals(SPAWN, SpawnSpread.place(SPAWN, 4.0, List.of()));
        assertEquals(SPAWN, SpawnSpread.place(SPAWN, 4.0, List.of(new Vec3(40.5, 64, 0.5))), "a player far off leaves the spawn free");
    }

    @Test
    void theNextStandsOneSpreadAwayOnTheSameHeight() {
        Vec3 at = SpawnSpread.place(SPAWN, 4.0, List.of(SPAWN));
        assertEquals(64.0, at.y, 1e-9);
        double off = Math.max(Math.abs(at.x - SPAWN.x), Math.abs(at.z - SPAWN.z));
        assertEquals(4.0, off, 1e-9, "the next arrival stands on the first ring, " + at);
    }

    @Test
    void manyArrivalsAllStandTheSpreadApart() {
        List<Vec3> standing = new java.util.ArrayList<>();
        for (int i = 0; i < 30; i++) {
            Vec3 at = SpawnSpread.place(SPAWN, 4.0, standing);
            for (Vec3 other : standing) {
                assertTrue(other.distanceTo(at) >= 4.0 - 1e-9, "arrival " + i + " at " + at + " stands within 4 of " + other);
            }
            standing.add(at);
        }
    }

    @Test
    void theRingsHoldEveryPlaceOnce() {
        Set<Vec3> seen = new HashSet<>();
        int places = (2 * SpawnSpread.RINGS + 1) * (2 * SpawnSpread.RINGS + 1);
        for (int i = 0; i < places; i++) {
            Vec3 at = SpawnSpread.slot(SPAWN, 1.0, i);
            assertTrue(seen.add(at), "place " + i + " repeats " + at);
            assertTrue(Math.abs(at.x - SPAWN.x) <= 8 && Math.abs(at.z - SPAWN.z) <= 8, "place " + i + " is past 8 rings: " + at);
        }
        assertEquals(289, seen.size());
        assertEquals(1.0, Math.max(Math.abs(SpawnSpread.slot(SPAWN, 1.0, 8).x - SPAWN.x), Math.abs(SpawnSpread.slot(SPAWN, 1.0, 8).z - SPAWN.z)), 1e-9,
                "place 8 is the last of ring 1");
        assertEquals(2.0, Math.max(Math.abs(SpawnSpread.slot(SPAWN, 1.0, 9).x - SPAWN.x), Math.abs(SpawnSpread.slot(SPAWN, 1.0, 9).z - SPAWN.z)), 1e-9,
                "place 9 is the first of ring 2");
    }

    @Test
    void aSpreadOfNothingPutsEveryoneOnTheSpawn() {
        assertEquals(SPAWN, SpawnSpread.place(SPAWN, 0.0, List.of(SPAWN)));
    }
}
