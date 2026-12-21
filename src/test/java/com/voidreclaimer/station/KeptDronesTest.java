package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class KeptDronesTest {
    private static final UUID SHIP = UUID.nameUUIDFromBytes("ship".getBytes()), OTHER = UUID.nameUUIDFromBytes("other".getBytes());
    private static final UUID A = UUID.nameUUIDFromBytes("a".getBytes()), B = UUID.nameUUIDFromBytes("b".getBytes()),
            C = UUID.nameUUIDFromBytes("c".getBytes());
    private static final long CORE = ChunkPos.asLong(2, 3);

    @Test
    void aDroneIsTheStationsWhenItsDestinationIsAboardTheCoresShipOrInTheWorldCoresChunk() {
        BlockPos inCoreChunk = new BlockPos(2 * 16 + 5, 64, 3 * 16 + 15);
        assertTrue(KeptDrones.atStation(inCoreChunk, null, null, CORE), "a world block in the world core's chunk");
        assertFalse(KeptDrones.atStation(inCoreChunk.east(16), null, null, CORE), "a world block a chunk away");
        assertFalse(KeptDrones.atStation(inCoreChunk, SHIP, null, CORE), "a ship's block where a world core is");
        assertTrue(KeptDrones.atStation(new BlockPos(9_000_000, 0, 9_000_000), SHIP, SHIP, CORE), "aboard the core's ship, anywhere in it");
        assertFalse(KeptDrones.atStation(inCoreChunk, OTHER, SHIP, CORE), "aboard another ship");
        assertFalse(KeptDrones.atStation(inCoreChunk, null, SHIP, CORE), "a world block, for a core on a ship");
        assertFalse(KeptDrones.atStation(null, null, null, CORE), "no destination");
    }

    @Test
    void aTankDroneOrAMinerCostsTwoChunksAFerryBetweenCoredStationsOneAndAnyOtherDroneNone() {
        assertEquals(KeptDrones.TANK_COST, KeptDrones.cost(true, true, false, false, false), "a tank drone");
        assertEquals(KeptDrones.FERRY_COST, KeptDrones.cost(true, false, false, true, true), "a ferry from a Cored station");
        assertEquals(0, KeptDrones.cost(true, false, false, true, false), "a ferry from a station with no core");
        assertEquals(KeptDrones.MINER_COST, KeptDrones.cost(true, false, true, false, false), "a miner");
        assertEquals(KeptDrones.MINER_COST, KeptDrones.cost(true, false, true, true, false), "a miner with a source at no core");
        assertEquals(0, KeptDrones.cost(false, false, true, false, false), "another station's miner");
        assertEquals(0, KeptDrones.cost(true, false, false, false, true), "no source: not a ferry");
        assertEquals(0, KeptDrones.cost(false, true, false, true, true), "another station's drone");
    }

    @Test
    void theNearestAreKeptWhileTheirChunksAndTheCoresFitTheCap() {
        KeptDrones.Drone farFerry = new KeptDrones.Drone(A, ChunkPos.asLong(9, 9), null, 900);
        KeptDrones.Drone nearTank = new KeptDrones.Drone(B, ChunkPos.asLong(2, 4), ChunkPos.asLong(5, 5), 100);
        KeptDrones.Drone midTank = new KeptDrones.Drone(C, ChunkPos.asLong(3, 3), ChunkPos.asLong(6, 6), 400);
        List<KeptDrones.Drone> all = List.of(farFerry, midTank, nearTank);
        assertEquals(List.of(), KeptDrones.choose(all, 1), "a cap of 1 is the core's chunk alone");
        assertEquals(List.of(nearTank), KeptDrones.choose(all, 3), "the nearest tank drone, two chunks, fills a cap of 3");
        assertEquals(List.of(nearTank, farFerry), KeptDrones.choose(all, 4), "the middle tank drone does not fit; the far ferry does");
        assertEquals(List.of(nearTank, midTank, farFerry), KeptDrones.choose(all, 9));
        assertEquals(List.of(), KeptDrones.choose(all, 0));
    }

    @Test
    void dronesAsFarAwayAsEachOtherGoByIdSoALookAlwaysPicksTheSame() {
        KeptDrones.Drone a = new KeptDrones.Drone(A, 1, null, 50), b = new KeptDrones.Drone(B, 2, null, 50);
        List<KeptDrones.Drone> first = A.compareTo(B) < 0 ? List.of(a) : List.of(b);
        assertEquals(first, KeptDrones.choose(List.of(a, b), 2));
        assertEquals(first, KeptDrones.choose(List.of(b, a), 2));
    }

    @Test
    void aDroneKeptAtTheLastLookStaysKeptWhenOneLeftOutDriftsCloser() {
        // Cap 5: the core and two tank drones. C was left out and has drifted nearer than either kept drone.
        KeptDrones.Drone working = new KeptDrones.Drone(A, ChunkPos.asLong(9, 9), ChunkPos.asLong(12, 12), 900);
        KeptDrones.Drone parked = new KeptDrones.Drone(B, ChunkPos.asLong(1, 0), ChunkPos.asLong(4, 4), 100);
        KeptDrones.Drone drifted = new KeptDrones.Drone(C, ChunkPos.asLong(0, 1), ChunkPos.asLong(6, 6), 16);
        List<KeptDrones.Drone> all = List.of(working, parked, drifted);
        assertEquals(List.of(drifted, parked), KeptDrones.choose(all, 5), "with no last look, the nearest");
        assertEquals(List.of(parked, working), KeptDrones.choose(all, 5, Set.of(A, B)), "the kept two stay; the drifted one waits");
        assertEquals(List.of(parked, drifted), KeptDrones.choose(all, 5, Set.of(B)), "room left goes to the nearest");
        assertEquals(List.of(parked), KeptDrones.choose(all, 3, Set.of(A, B)), "a smaller cap keeps the nearer of the kept");
    }

    @Test
    void theChunksAreTheCoresAndEachKeptDronesAndItsPoints() {
        LongSet chunks = KeptDrones.chunks(CORE, List.of(new KeptDrones.Drone(A, CORE, ChunkPos.asLong(5, 5), 0),
                new KeptDrones.Drone(B, ChunkPos.asLong(7, 7), null, 0)));
        assertEquals(LongSet.of(CORE, ChunkPos.asLong(5, 5), ChunkPos.asLong(7, 7)), chunks);
    }
}
