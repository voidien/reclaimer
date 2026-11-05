package com.voidreclaimer.gametest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameTestFilterTest {
    @Test
    void matchesClassOrMethodIgnoringCase() {
        assertTrue(GameTestFilter.matches("zerogmining", "ZeroGMiningGameTests", "handMining"));
        assertTrue(GameTestFilter.matches("HANDMINING", "ZeroGMiningGameTests", "handMining"));
        assertFalse(GameTestFilter.matches("flight", "ZeroGMiningGameTests", "handMining"));
    }

    @Test
    void commaSeparatedTermsAreAlternatives() {
        assertTrue(GameTestFilter.matches("flight, zerog", "ZeroGMiningGameTests", "handMining"));
        assertFalse(GameTestFilter.matches(" , ", "ZeroGMiningGameTests", "handMining"));
    }

    @Test
    void chunkSavesAreSkippedOnlyWhenAskedAndNeverAcrossARestart() {
        assertTrue(GameTestFilter.skipsChunkSaves(true, null), "a full run");
        assertTrue(GameTestFilter.skipsChunkSaves(true, "zerogmining"), "a filtered run");
        assertFalse(GameTestFilter.skipsChunkSaves(false, null), "not asked");
        assertFalse(GameTestFilter.skipsChunkSaves(true, "aCrashKeepsOnlyWhatWasSavedBeforeRestart"), "first half of a restart test");
        assertFalse(GameTestFilter.skipsChunkSaves(true, "aLinkOutlivesACrashAfterRestart"), "second half");
    }

    @Test
    void aTickRateHoldsARunOnlyWhenAskedFor() {
        assertEquals(0L, GameTestFilter.tickNanos(null), "a normal run goes as fast as it can");
        assertEquals(0L, GameTestFilter.tickNanos(" "), "so does an empty rate");
        assertEquals(50_000_000L, GameTestFilter.tickNanos("20"), "a normal server's tick");
        assertEquals(200_000_000L, GameTestFilter.tickNanos("5"));
    }

    @Test
    void aTickRateNobodyMeantStopsTheRun() {
        assertThrows(IllegalArgumentException.class, () -> GameTestFilter.tickNanos("0"));
        assertThrows(IllegalArgumentException.class, () -> GameTestFilter.tickNanos("fast"));
    }

    @Test
    void chunkTasksWaitOnlyWhenAskedAndRunOnEveryNthTick() {
        assertEquals(0, GameTestFilter.chunkDelay(null), "a normal run has no delay");
        assertEquals(20, GameTestFilter.chunkDelay("20"));
        assertFalse(GameTestFilter.chunkTasksWait(0, 7), "no delay asked for");
        assertFalse(GameTestFilter.chunkTasksWait(1, 7), "a delay of one is every tick");
        assertTrue(GameTestFilter.chunkTasksWait(20, 7));
        assertFalse(GameTestFilter.chunkTasksWait(20, 40), "the Nth tick");
    }

    @Test
    void aChunkDelayNobodyMeantStopsTheRun() {
        assertThrows(IllegalArgumentException.class, () -> GameTestFilter.chunkDelay("0"));
        assertThrows(IllegalArgumentException.class, () -> GameTestFilter.chunkDelay("slow"));
    }

    @Test
    void chunksAreReleasedExceptAcrossARestart() {
        assertTrue(GameTestFilter.releasesChunks(null), "a full run");
        assertTrue(GameTestFilter.releasesChunks("LinkLedger"), "a filtered run");
        assertFalse(GameTestFilter.releasesChunks("aLinkOutlivesACrashBeforeRestart"), "first half of a restart test");
        assertFalse(GameTestFilter.releasesChunks("aLinkOutlivesACrashAfterRestart"), "second half");
    }

    @Test
    void aTestThatSpansARestartIsNeverInANormalRun() {
        assertFalse(GameTestFilter.registers(null, "RestartGameTests", "aCrashKeepsOnlyWhatWasSavedBeforeRestart"));
        assertFalse(GameTestFilter.registers("", "RestartGameTests", "aCrashKeepsOnlyWhatWasSavedAfterRestart"));
        assertFalse(GameTestFilter.registers("RestartGameTests", "RestartGameTests", "aCrashKeepsOnlyWhatWasSavedBeforeRestart"), "a filter on its class");
        assertFalse(GameTestFilter.registers("aCrash", "RestartGameTests", "aCrashKeepsOnlyWhatWasSavedBeforeRestart"), "part of its name");
    }

    @Test
    void aTestThatSpansARestartRunsWhenItsPhaseIsNamed() {
        assertTrue(GameTestFilter.registers("aCrashKeepsOnlyWhatWasSavedBeforeRestart", "RestartGameTests", "aCrashKeepsOnlyWhatWasSavedBeforeRestart"));
        assertFalse(GameTestFilter.registers("aCrashKeepsOnlyWhatWasSavedBeforeRestart", "RestartGameTests", "aCrashKeepsOnlyWhatWasSavedAfterRestart"), "not the other phase");
    }

    @Test
    void otherTestsAreFilteredAsBefore() {
        assertTrue(GameTestFilter.registers(null, "ThrusterGameTests", "thrustPushes"));
        assertTrue(GameTestFilter.registers("", "ThrusterGameTests", "thrustPushes"));
        assertTrue(GameTestFilter.registers("thruster", "ThrusterGameTests", "thrustPushes"));
        assertFalse(GameTestFilter.registers("dust", "ThrusterGameTests", "thrustPushes"));
    }

    @Test
    void aBenchmarkRunsOnlyWhenNamedOrAskedFor() {
        assertFalse(GameTestFilter.registers(null, "ShipCostBench", "aBigStationBench"), "a full run");
        assertFalse(GameTestFilter.registers("", "ShipCostBench", "aBigStationBench"), "a blank filter");
        assertFalse(GameTestFilter.registers("station", "ShipCostBench", "aBigStationBench"), "a term inside its name");
        assertFalse(GameTestFilter.registers("ShipCost", "ShipCostBench", "aBigStationBench"), "its class");
        assertTrue(GameTestFilter.registers("aBigStationBench", "ShipCostBench", "aBigStationBench"), "named");
        assertTrue(GameTestFilter.registers("relay, bench", "ShipCostBench", "aBigStationBench"), "every benchmark");
        assertTrue(GameTestFilter.registers("station", "StationGameTests", "aStationSetsDown"), "other tests are unchanged");
    }
}
