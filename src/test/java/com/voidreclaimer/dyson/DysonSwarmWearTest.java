package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Satellites wear out (the owner, 2026-12-06): launches dated by game time, the live count, the bounded list, and old saves. */
class DysonSwarmWearTest {
    private static final long LIFE = 720_000;
    private static final DysonSphereData EMPTY = new DysonSphereData(0, 0, 50, 2000);

    @Test
    void launchesWearOutAtTheirLife() {
        DysonSphereData data = EMPTY.withLaunch(30, 1_000).withLaunch(21, 1_000 + 5 * DysonSphereData.MERGE_TICKS);
        assertEquals(51, data.satellites());
        assertEquals(2, data.launches().size(), "launches a few minutes apart are kept apart");
        assertTrue(data.wornAt(1_000 + LIFE - 1, LIFE).isEmpty(), "worn a tick before its life ended");
        assertEquals(List.of(new DysonSphereData.Launch(1_000, 30)), data.wornAt(1_000 + LIFE, LIFE), "not worn at its life");
        DysonSphereData after = data.withoutWorn(1_000 + LIFE, LIFE);
        assertEquals(21, after.satellites());
        assertEquals(30, after.worn());
        assertEquals(51, after.launched(), "launched ever counts the worn ones too");
        assertSame(after, after.withoutWorn(1_000 + LIFE, LIFE), "a launch wore twice");
        DysonSphereData none = after.withoutWorn(10 * LIFE, LIFE);
        assertEquals(0, none.satellites());
        assertEquals(51, none.worn());
    }

    @Test
    void aLifeOfNoneNeverWears() {
        DysonSphereData data = EMPTY.withLaunch(51, 0);
        assertTrue(data.wornAt(Long.MAX_VALUE / 2, 0).isEmpty());
        assertSame(data, data.withoutWorn(Long.MAX_VALUE / 2, 0));
        assertEquals(51, data.withoutWorn(Long.MAX_VALUE / 2, 0).satellites());
    }

    @Test
    void aTierReachedStaysWhenTheLiveCountFalls() {
        DysonSphereData two = EMPTY.withLaunch(51, 0);
        assertEquals(2, two.tier());
        assertEquals(0, two.tierReached(), "not raised yet: Dyson.set raises it, and wear must not rely on that");
        DysonSphereData worn = two.withoutWorn(LIFE, LIFE);
        assertEquals(0, worn.satellites());
        assertEquals(2, worn.tierReached());
        assertEquals(2, worn.tier(), "wearing out dropped the tier reached");
        assertEquals(0, worn.countsTier());

        // Tier 3 by trusses stays too, and the trusses keep counting toward tier 4 with no satellites left.
        DysonSphereData three = EMPTY.withLaunch(51, 0).withTrusses(50).withTierRaised();
        DysonSphereData threeWorn = three.withoutWorn(LIFE, LIFE);
        assertEquals(3, threeWorn.tier());
        assertEquals(4, threeWorn.withTrusses(2000).tier(), "tier 4 needed live satellites once tier 2 was reached");
    }

    @Test
    void launchesInOneMinuteCountAsOne() {
        DysonSphereData data = EMPTY;
        for (long tick = 0; tick < DysonSphereData.MERGE_TICKS; tick += 20) {
            data = data.withLaunch(1, tick);
        }
        assertEquals(1, data.launches().size());
        assertEquals(new DysonSphereData.Launch(0, DysonSphereData.MERGE_TICKS / 20), data.launches().getFirst(), "dated by its first launch");
        assertEquals(2, data.withLaunch(1, DysonSphereData.MERGE_TICKS).launches().size(), "a launch a minute later joined the old one");
    }

    @Test
    void theListStaysSmallHoweverLongALineRuns() {
        DysonSphereData data = EMPTY;
        long launches = DysonSphereData.MAX_LAUNCHES + 300L;
        for (long i = 0; i < launches; i++) {
            data = data.withLaunch(1, i * DysonSphereData.MERGE_TICKS);
        }
        assertEquals(DysonSphereData.MAX_LAUNCHES, data.launches().size());
        assertEquals(launches, data.satellites(), "merging lost satellites");
        // The oldest merge with the next, dated as the newer: none wears sooner than it would have.
        assertEquals(301 * DysonSphereData.MERGE_TICKS - DysonSphereData.MERGE_TICKS, data.launches().getFirst().tick());
        assertEquals(301, data.launches().getFirst().count());
    }

    @Test
    void countsSetOutrightAreDatedWhenWrittenAndTakenFromTheOldest() {
        DysonSphereData set = EMPTY.withSatellites(40);
        assertEquals(List.of(new DysonSphereData.Launch(DysonSphereData.UNDATED, 40)), set.launches());
        assertTrue(set.wornAt(Long.MAX_VALUE, 1).isEmpty(), "a launch not yet dated wore out");
        DysonSphereData dated = set.dated(5_000);
        assertEquals(List.of(new DysonSphereData.Launch(5_000, 40)), dated.launches());

        DysonSphereData two = dated.withLaunch(20, 5_000 + 10 * DysonSphereData.MERGE_TICKS);
        DysonSphereData fewer = two.withSatellites(25);
        assertEquals(25, fewer.satellites());
        assertEquals(List.of(new DysonSphereData.Launch(5_000, 5), new DysonSphereData.Launch(5_000 + 10 * DysonSphereData.MERGE_TICKS, 20)),
                fewer.launches(), "the oldest were not taken first");
        assertEquals(0, fewer.worn(), "a count set lower is not worn");
        DysonSphereData more = fewer.withSatellites(30);
        assertEquals(DysonSphereData.UNDATED, more.launches().getLast().tick());
        assertEquals(5, more.launches().getLast().count());
    }

    @Test
    void theSaveKeepsEveryLaunchAndAClientTheCounts() {
        DysonSphereData data = EMPTY.withLaunch(30, 100).withLaunch(21, 100 + 3 * DysonSphereData.MERGE_TICKS).withoutWorn(100 + LIFE, LIFE).withLaunch(9, 100 + LIFE);
        DysonSphereData loaded = DysonSphereData.CODEC.parse(JsonOps.INSTANCE, DysonSphereData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow();
        assertEquals(data, loaded);
        assertEquals(30, loaded.worn());
        ByteBuf buf = Unpooled.buffer();
        DysonSphereData.STREAM_CODEC.encode(buf, data);
        DysonSphereData synced = DysonSphereData.STREAM_CODEC.decode(buf);
        assertEquals(data.satellites(), synced.satellites());
        assertEquals(data.launched(), synced.launched());
        assertEquals(data.tier(), synced.tier());
    }

    @Test
    void aSaveFromBeforeWearLoadsItsSatellitesLiveAndUndated() {
        JsonObject old = new JsonObject();
        old.addProperty("satellites", 60);
        old.addProperty("trusses", 3);
        old.addProperty("lattice_start", 50);
        old.addProperty("shell_total", 2000);
        old.addProperty("tier_reached", 2);
        DysonSphereData loaded = DysonSphereData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertEquals(60, loaded.satellites());
        assertEquals(0, loaded.worn());
        assertEquals(List.of(new DysonSphereData.Launch(DysonSphereData.UNDATED, 60)), loaded.launches());
        DysonSphereData atLoad = loaded.dated(9_000_000);
        assertTrue(atLoad.wornAt(9_000_000 + LIFE - 1, LIFE).isEmpty(), "an old save's satellites wore before a whole life from the load");
        assertEquals(60, atLoad.wornAt(9_000_000 + LIFE, LIFE).getFirst().count());
        // The live count is still written as "satellites", for an older version to read.
        assertEquals(60, DysonSphereData.CODEC.encodeStart(JsonOps.INSTANCE, atLoad).getOrThrow().getAsJsonObject().get("satellites").getAsLong());
    }
}
