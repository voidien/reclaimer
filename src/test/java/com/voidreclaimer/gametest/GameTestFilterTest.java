package com.voidreclaimer.gametest;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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
    void aTermThatPicksNoTestOfThisSuiteIsNamed() {
        // n1130l-filter-term-matches-nothing: the Aeronautics suite's test named in a main run was skipped without a word.
        List<Map.Entry<String, String>> main = List.of(
                Map.entry("ZeroGMiningGameTests", "handmining"),
                Map.entry("RestartGameTests", "alinkoutlivesacrashafterrestart"),
                Map.entry("ShipCostGameTests", "yawbench"));
        assertEquals(List.of(), GameTestFilter.unmatched(null, main), "a full run");
        assertEquals(List.of(), GameTestFilter.unmatched(" , ", main), "empty terms");
        assertEquals(List.of(), GameTestFilter.unmatched("zerog, HANDMINING", main), "by class and by method, ignoring case");
        assertEquals(List.of("everyBlockThatHoldsItemsKeepsThemOnceAboardAStation"),
                GameTestFilter.unmatched("handMining, everyBlockThatHoldsItemsKeepsThemOnceAboardAStation", main), "the other suite's test");
        assertEquals(List.of(), GameTestFilter.unmatched("aLinkOutlivesACrashAfterRestart,bench", main), "a restart phase and a bench, by name");
        assertEquals(List.of("AfterRestart", "yaw"), GameTestFilter.unmatched("AfterRestart,yaw", main),
                "a restart phase or a bench only runs named whole, so a part of its name picks nothing");
    }

    /**
     * A generator's tests are named by it ({@code showcase_<id>}), not by a method, so its class is noted from the tests it added to the
     * registry: a term naming the generator's class picks them and is not reported as matching nothing (n1218h-idea-gametest-generated-match),
     * and the tests registered before it keep their own classes.
     */
    @Test
    void aTermNamingAGeneratorsClassPicksItsTests() {
        java.util.function.Function<String, net.minecraft.gametest.framework.TestFunction> test =
                name -> new net.minecraft.gametest.framework.TestFunction(name, name, "void_reclaimer:empty", 100, 0L, true, helper -> { });
        WarmRuns.note("EarlierGameTests", "anearliertest");
        List<net.minecraft.gametest.framework.TestFunction> registry = List.of(test.apply("anearliertest"),
                test.apply("showcase_gen_one"), test.apply("showcase_gen_two"));
        WarmRuns.noteGenerated("ShowcaseGenGameTests", registry, 1);
        List<Map.Entry<String, String>> named = registry.stream()
                .map(each -> Map.entry(WarmRuns.classOf(each.testName()), each.testName())).toList();
        assertEquals(List.of(), GameTestFilter.unmatched("ShowcaseGen", named), "the generator's class names its tests");
        assertEquals("ShowcaseGenGameTests", WarmRuns.classOf("showcase_gen_two"));
        assertEquals("EarlierGameTests", WarmRuns.classOf("anearliertest"), "a test registered before the generator keeps its class");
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
    void aChunkIsLeftUnsavedOnlyOnATestRun() {
        // GameTestChunkSaveMixin's whole condition, every case (n1201a-r-tests-in-jar): the save skip and the test run, a whole chunk or not.
        for (boolean whole : new boolean[] {true, false}) {
            assertFalse(GameTestFilter.skipsChunkSave(false, false, whole, false), "a player's game saves every chunk, whole: " + whole);
            assertTrue(GameTestFilter.skipsChunkSave(true, true, whole, false), "a run that skips saves writes none, whole: " + whole);
        }
        assertFalse(GameTestFilter.skipsChunkSave(false, true, true, false), "a run with real saves writes a whole chunk");
        assertTrue(GameTestFilter.skipsChunkSave(false, true, false, false), "but no chunk still being generated");
        // A chunk a test reloads in process (keepSaving) is written even when the run skips saves, but only whole (gametest-reload-world-chunk).
        assertFalse(GameTestFilter.skipsChunkSave(true, true, true, true), "a kept whole chunk is written on a run that skips saves");
        assertTrue(GameTestFilter.skipsChunkSave(true, true, false, true), "a kept chunk still being generated is not");
        assertFalse(GameTestFilter.skipsChunkSave(false, true, true, true), "a run with real saves writes a kept chunk as any other");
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

    @Test
    void noLaneIsTheWholeSuite() {
        assertTrue(GameTestFilter.inLane(null, "mag_boots", "MagBootsGameTests"));
        assertTrue(GameTestFilter.inLane("", "mag_boots", "MagBootsGameTests"));
        assertTrue(GameTestFilter.inLane(" ", GameTestFilter.DEFAULT_BATCH, "ZeroGMiningGameTests"));
    }

    @Test
    void everyTestFallsToExactlyOneLane() {
        for (int lanes = 1; lanes <= 4; lanes++) {
            for (String key : sampleKeys(300)) {
                int in = 0;
                for (int lane = 1; lane <= lanes; lane++) {
                    if (GameTestFilter.inLane(lane + "/" + lanes, key, "SomeGameTests")) {
                        in++;
                    }
                }
                assertEquals(1, in, key + " in " + lanes + " lanes");
            }
        }
    }

    @Test
    void aBatchStaysWholeInOneLaneWhateverItsClasses() {
        for (String batch : sampleKeys(200)) {
            boolean first = GameTestFilter.inLane("1/2", batch, "AGameTests");
            assertEquals(first, GameTestFilter.inLane("1/2", batch, "BGameTests"), batch);
            assertEquals(first, GameTestFilter.inLane("1/2", batch, "ZGameTests"), batch);
        }
    }

    @Test
    void theDefaultBatchSplitsByClassSoTheLanesAreEven() {
        int one = 0;
        int classes = 300;
        for (String cls : sampleKeys(classes)) {
            if (GameTestFilter.inLane("1/2", GameTestFilter.DEFAULT_BATCH, cls)) {
                one++;
            }
            assertEquals(GameTestFilter.inLane("1/2", GameTestFilter.DEFAULT_BATCH, cls), GameTestFilter.inLane("1/2", null, cls),
                    "no batch is the default batch");
        }
        assertTrue(one > classes * 0.4 && one < classes * 0.6, "lane 1 of 2 held " + one + " of " + classes + " classes");
    }

    @Test
    void namedBatchesSplitEvenlyToo() {
        int one = 0;
        int batches = 400;
        int three = 0;
        for (String batch : sampleKeys(batches)) {
            if (GameTestFilter.inLane("1/2", batch, "AGameTests")) {
                one++;
            }
            if (GameTestFilter.inLane("1/3", batch, "AGameTests")) {
                three++;
            }
        }
        assertTrue(one > batches * 0.4 && one < batches * 0.6, "lane 1 of 2 held " + one + " of " + batches);
        assertTrue(three > batches * 0.26 && three < batches * 0.4, "lane 1 of 3 held " + three + " of " + batches);
    }

    @Test
    void aLaneIsTheSameOnEveryRun() {
        // A fixed answer: two checkouts, or a CI and a later local run, must cut the suite in the same places.
        assertEquals(GameTestFilter.laneOf("mag_boots", 2), GameTestFilter.laneOf(new String("mag_boots"), 2));
        assertEquals(1, GameTestFilter.laneOf("anything", 1));
    }

    @Test
    void aLaneNobodyMeantStopsTheRun() {
        assertEquals(2, GameTestFilter.parseLane(" 2 / 3 ")[0]);
        assertEquals(3, GameTestFilter.parseLane("2/3")[1]);
        for (String bad : new String[] {"0/2", "3/2", "1/0", "1", "a/b", "1/2/3", "-1/2"}) {
            assertThrows(IllegalArgumentException.class, () -> GameTestFilter.inLane(bad, "x", "Y"), bad);
        }
    }

    /** Names like the suite's: snake_case batches and CamelCase classes, many that differ only in a last word or digit. */
    private static java.util.List<String> sampleKeys(int count) {
        String[] words = {"ship", "mag", "black_hole", "asteroid", "fabricator", "debug", "relay", "drone", "clamp", "tug", "dock", "crash"};
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            keys.add(words[i % words.length] + "_" + (i / words.length) + (i % 2 == 0 ? "_a" : "_b"));
        }
        return keys;
    }
}
