package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

/** The swarm's mapping split (the owner's answers of 2026-12-06): a share of the live satellites maps instead of beaming light. */
class SwarmSplitTest {
    @Test
    void theLightAndMappingSatellitesAreEveryLiveOne() {
        for (long live : new long[] {0, 1, 2, 51, 199, 500}) {
            for (double share : new double[] {0.0, 0.1, 0.25, 0.5, 0.99, 1.0}) {
                DysonSphereData sphere = new DysonSphereData(live, 0, 1, 1).withMappingShare(share);
                assertEquals(live, sphere.lightSatellites() + sphere.mappingSatellites(), live + " at " + share);
            }
        }
        DysonSphereData half = new DysonSphereData(51, 0, 1, 1).withMappingShare(0.5);
        assertEquals(25, half.mappingSatellites(), "the mapping share rounds down");
        assertEquals(26, half.lightSatellites());
        assertEquals(51, new DysonSphereData(51, 0, 1, 1).lightSatellites(), "no share: all light");
        assertEquals(51, new DysonSphereData(51, 0, 1, 1).withMappingShare(1.0).mappingSatellites(), "a share of 1: all mapping");
    }

    @Test
    void theShareStaysBetweenNoneAndAll() {
        assertEquals(0.0, new DysonSphereData(1, 0, 1, 1).withMappingShare(-0.5).mappingShare());
        assertEquals(1.0, new DysonSphereData(1, 0, 1, 1).withMappingShare(3.0).mappingShare());
        assertEquals(0.0, new DysonSphereData(1, 0, 1, 1).withMappingShare(Double.NaN).mappingShare());
    }

    /** Every other change to the sphere keeps the split: a launch, the counts set outright, wear, the thresholds, the tier reached. */
    @Test
    void everyChangeKeepsTheShare() {
        DysonSphereData sphere = new DysonSphereData(51, 0, 1, 1).withMappingShare(0.25);
        assertEquals(0.25, sphere.withSatellites(10).mappingShare());
        assertEquals(0.25, sphere.withSatellites(100).mappingShare());
        assertEquals(0.25, sphere.withTrusses(5).mappingShare());
        assertEquals(0.25, sphere.withThresholds(10, 20).mappingShare());
        assertEquals(0.25, sphere.withTierRaised().mappingShare());
        assertEquals(0.25, sphere.withLaunch(3, 100).mappingShare());
        DysonSphereData dated = sphere.dated(1_000);
        assertEquals(0.25, dated.mappingShare());
        assertEquals(0.25, dated.withoutWorn(10_000_000, 100).mappingShare(), "wear keeps the split");
    }

    @Test
    void theSaveAndAClientKeepTheShareAndAnOldSaveIsAllLight() {
        DysonSphereData sphere = new DysonSphereData(51, 3, 10, 20).withMappingShare(0.4);
        DysonSphereData loaded = DysonSphereData.CODEC.parse(JsonOps.INSTANCE, DysonSphereData.CODEC.encodeStart(JsonOps.INSTANCE, sphere).getOrThrow()).getOrThrow();
        assertEquals(0.4, loaded.mappingShare());
        ByteBuf buf = Unpooled.buffer();
        DysonSphereData.STREAM_CODEC.encode(buf, sphere);
        DysonSphereData synced = DysonSphereData.STREAM_CODEC.decode(buf);
        assertEquals(0.4, synced.mappingShare());
        assertEquals(51, synced.satellites());
        assertEquals(3, synced.trusses());
        JsonObject old = new JsonObject();
        old.addProperty("satellites", 12);
        old.addProperty("trusses", 0);
        old.addProperty("lattice_start", 10);
        old.addProperty("shell_total", 20);
        assertEquals(0.0, DysonSphereData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow().mappingShare(), "a save from before the split is all light");
    }

    /** The light satellites alone give a Solar Core's share of the bonus past 51; the reach keeps every live one. */
    @Test
    void theSolarBonusCountsTheLightSatellitesAndTheReachEveryLiveOne() {
        DysonSphereData sphere = new DysonSphereData(500, 0, 1, 1).withMappingShare(0.5);
        assertEquals(DysonTiers.swarmBonus(250), sphere.lightBonus(), 1e-6f);
        assertEquals(DysonTiers.swarmBonus(500), sphere.swarmBonus(), 1e-6f);
    }
}
