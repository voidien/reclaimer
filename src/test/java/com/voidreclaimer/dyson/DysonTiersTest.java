package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class DysonTiersTest {
    private static final long LATTICE = 10;
    private static final long SHELL = 100;

    private static int tier(long satellites, long trusses) {
        return DysonTiers.tier(satellites, trusses, LATTICE, SHELL, 0);
    }

    @Test
    void satelliteTiersFollowTheDesignRanges() {
        assertEquals(0, tier(0, 0));
        assertEquals(1, tier(1, 0));
        assertEquals(1, tier(50, 0));
        assertEquals(2, tier(51, 0));
        assertEquals(2, tier(100_000, 0));
    }

    @Test
    void trussTiersTakeOverFromTheSwarm() {
        assertEquals(2, tier(500, 9));
        assertEquals(3, tier(500, 10));
        assertEquals(3, tier(51, 99));
        assertEquals(4, tier(51, 100));
        assertEquals(4, tier(500, 5000));
    }

    /** The owner, 2026-12-06: trusses count toward tiers 3 and 4 only once tier 2 (51 satellites) is reached. */
    @Test
    void trussesCountOnlyOnceTierTwoIsReached() {
        long start = DysonTiers.DEFAULT_LATTICE_START;
        long total = DysonTiers.DEFAULT_SHELL_TOTAL;
        assertEquals(0, DysonTiers.tier(0, 50, start, total, 0), "50 trusses and no satellites are tier 0");
        assertEquals(1, DysonTiers.tier(50, 2000, start, total, 0), "a whole shell with 50 satellites is still tier 1");
        assertEquals(3, DysonTiers.tier(0, 50, start, total, 2), "once tier 2 was reached, the trusses count whatever the satellites now");

        DysonSphereData swarm = new DysonSphereData(51, 0, start, total);
        assertEquals(2, swarm.tier());
        assertEquals(3, swarm.withTrusses(50).tier(), "51 satellites, then 50 trusses, are tier 3");

        DysonSphereData trussesFirst = new DysonSphereData(50, 50, start, total);
        assertEquals(1, trussesFirst.tier(), "trusses launched first wait for the swarm");
        assertEquals(3, trussesFirst.withSatellites(51).tier(), "the 51st satellite brings them into count");
        assertEquals(4, new DysonSphereData(50, 2000, start, total).withSatellites(51).tier());
    }

    @Test
    void aTierReachedNeverDrops() {
        DysonSphereData three = new DysonSphereData(51, 50, 50, 2000).withTierRaised();
        assertEquals(3, three.tierReached(), "raised to the tier the counts give, as Dyson.set saves it");
        assertEquals(3, three.withSatellites(0).withTrusses(0).tier(), "counts set lower keep the tier reached");
        assertEquals(3, three.withThresholds(500, 2000).tier(), "a higher lattice in the config keeps it too");
        assertEquals(3, three.withTierReached(1).tier(), "never below what the counts give");
        assertEquals(0, new DysonSphereData(0, 50, 50, 2000).withTierRaised().tierReached(), "trusses alone raise nothing");
        assertEquals(0, three.withSatellites(0).withTrusses(0).withTierReached(0).tier(), "lowered on purpose with the counts (commands, tests)");
        assertEquals(0, three.withSatellites(0).withTrusses(0).countsTier());
        assertEquals(4, DysonTiers.tier(0, 0, 50, 2000, 9), "a tier reached past the last is the last");
        assertEquals(0, new DysonSphereData(0, 0, 50, 2000, -3).tierReached());
    }

    @Test
    void anOldSaveLoadsAtTheTierItsCountsGiveNow() {
        com.google.gson.JsonObject old = new com.google.gson.JsonObject();
        old.addProperty("satellites", 0);
        old.addProperty("trusses", 60);
        old.addProperty("lattice_start", 50);
        old.addProperty("shell_total", 2000);
        DysonSphereData loaded = DysonSphereData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertEquals(0, loaded.tier(), "trusses with no satellites are tier 0 now, whatever an old save had (the owner, 2026-12-08)");
        assertEquals(0, loaded.tierReached());
        old.addProperty("satellites", 60);
        old.addProperty("trusses", 10);
        assertEquals(2, DysonSphereData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow().tier());
        old.addProperty("satellites", 0);
        old.addProperty("trusses", 0);
        assertEquals(0, DysonSphereData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow().tier(), "an empty old sphere is tier 0");
    }

    @Test
    void aTierAsksForSatellitesThenTrussesAndNeverCountsPastItsNeed() {
        assertEquals(new DysonTiers.Toward(0, 1, false), DysonTiers.toward(1, 0, 0, LATTICE, SHELL, 0), "tier 1: one satellite");
        assertEquals(new DysonTiers.Toward(1, 51, false), DysonTiers.toward(2, 1, 0, LATTICE, SHELL, 0), "tier 2: fifty-one");
        assertEquals(1f / 51f, DysonTiers.toward(2, 1, 7, LATTICE, SHELL, 0).share(), 1.0e-6f, "one launch of fifty-one, whatever the trusses");
        assertEquals(new DysonTiers.Toward(51, 51, false), DysonTiers.toward(2, 400, 0, LATTICE, SHELL, 0), "no more than it asks");
        assertEquals(new DysonTiers.Toward(3, 10, true), DysonTiers.toward(3, 400, 3, LATTICE, SHELL, 0), "tier 3: the lattice's trusses");
        assertEquals(new DysonTiers.Toward(60, 100, true), DysonTiers.toward(4, 51, 60, LATTICE, SHELL, 0), "tier 4: the whole shell");
        assertEquals(0.6f, DysonTiers.toward(4, 51, 60, LATTICE, SHELL, 0).share(), 1.0e-6f);
        assertEquals(new DysonTiers.Toward(0, 5, true), DysonTiers.toward(4, 51, 0, 5, 1, 0), "a shell smaller than the lattice asks for the lattice");
        assertEquals(1f, DysonTiers.toward(0, 0, 0, LATTICE, SHELL, 0).share(), 0f, "tier 0 asks for nothing");
        // Trusses count only from tier 2 on, so tiers 3 and 4 ask for its satellites first (the owner, 2026-12-06).
        assertEquals(new DysonTiers.Toward(10, 51, false), DysonTiers.toward(3, 10, 60, LATTICE, SHELL, 1), "tier 3 before tier 2: the satellites");
        assertEquals(new DysonTiers.Toward(10, 51, false), DysonTiers.toward(4, 10, 60, LATTICE, SHELL, 1), "tier 4 before tier 2: the satellites");
        assertEquals(new DysonTiers.Toward(60, 100, true), DysonTiers.toward(4, 10, 60, LATTICE, SHELL, 2), "tier 2 reached before: the trusses");
    }

    @Test
    void thresholdsAreClampedToBeSane() {
        // A shell total below the lattice start can never skip tier 3's start.
        assertEquals(4, DysonTiers.tier(51, 5, 5, 1, 0));
        assertEquals(0, DysonTiers.tier(0, 0, 0, 0, 0));
        assertEquals(4, DysonTiers.tier(51, 1, 0, 0, 0));
    }

    @Test
    void densityAndProgressStayInRange() {
        assertEquals(0f, DysonTiers.swarmDensity(0));
        assertEquals(0.5f, DysonTiers.swarmDensity(DysonTiers.SWARM_FULL / 2));
        assertEquals(1f, DysonTiers.swarmDensity(1_000_000));
        assertEquals(0.25f, DysonTiers.shellProgress(25, 100));
        assertEquals(1f, DysonTiers.shellProgress(500, 100));
        assertEquals(0f, DysonTiers.shellProgress(5, 0));
    }

    @Test
    void sunlightOnlyFalls() {
        float last = 1f;
        for (int t = 0; t <= 4; t++) {
            float light = DysonTiers.sunlight(t, 0f);
            assertTrue(light <= last, "tier " + t);
            last = light;
        }
        assertEquals(0.5f, DysonTiers.sunlight(3, 0f), 1.0E-6f);
        assertTrue(DysonTiers.sunlight(3, 0.9f) < DysonTiers.sunlight(3, 0.1f));
        assertEquals(0f, DysonTiers.sunlight(4, 1f));
    }

    @Test
    void defaultsAreTheOwnersTrussCounts() {
        assertEquals(50, DysonTiers.DEFAULT_LATTICE_START);
        assertEquals(2000, DysonTiers.DEFAULT_SHELL_TOTAL);
        assertEquals(50, com.voidreclaimer.Config.DYSON_LATTICE_START.getDefault());
        assertEquals(2000, com.voidreclaimer.Config.DYSON_SHELL_TOTAL.getDefault());
        long start = DysonTiers.DEFAULT_LATTICE_START;
        long total = DysonTiers.DEFAULT_SHELL_TOTAL;
        assertEquals(0, DysonTiers.tier(0, 49, start, total, 0), "49 trusses and no satellites are still tier 0");
        assertEquals(3, DysonTiers.tier(51, 50, start, total, 0));
        assertEquals(3, DysonTiers.tier(51, 1999, start, total, 0));
        assertEquals(4, DysonTiers.tier(51, 2000, start, total, 0));
        assertEquals(new DysonSphereData(0, 0, 50, 2000), DysonSphereData.createDefault());
    }

    @Test
    void dataCodecsRoundTripAndClamp() {
        DysonSphereData data = new DysonSphereData(77, 12, 10, 100);
        assertEquals(data, DysonSphereData.CODEC.parse(JsonOps.INSTANCE, DysonSphereData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow());
        ByteBuf buf = Unpooled.buffer();
        DysonSphereData.STREAM_CODEC.encode(buf, data);
        assertEquals(data, DysonSphereData.STREAM_CODEC.decode(buf));
        // A tier reached above the counts survives the save and the sync.
        DysonSphereData held = new DysonSphereData(0, 0, 10, 100, 3);
        assertEquals(3, DysonSphereData.CODEC.parse(JsonOps.INSTANCE, DysonSphereData.CODEC.encodeStart(JsonOps.INSTANCE, held).getOrThrow()).getOrThrow().tier());
        ByteBuf heldBuf = Unpooled.buffer();
        DysonSphereData.STREAM_CODEC.encode(heldBuf, held);
        assertEquals(held, DysonSphereData.STREAM_CODEC.decode(heldBuf));

        DysonSphereData clamped = new DysonSphereData(-5, -1, 0, -3);
        assertEquals(0, clamped.satellites());
        assertEquals(0, clamped.trusses());
        assertEquals(1, clamped.latticeStart());
        assertEquals(1, clamped.shellTotal());
        assertEquals(3, data.tier());
        assertEquals(2, data.withTrusses(9).tier());
    }
}
