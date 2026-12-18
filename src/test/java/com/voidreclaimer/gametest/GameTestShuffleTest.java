package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class GameTestShuffleTest {
    private static List<String> names() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            names.add("batch_" + i + ":0");
        }
        return names;
    }

    @Test
    void aSeedGivesTheSameOrderAgainWhateverOrderTheBatchesCameIn() {
        List<String> one = GameTestShuffle.order(names(), Function.identity(), 7L);
        List<String> turned = names();
        Collections.reverse(turned);
        assertEquals(one, GameTestShuffle.order(turned, Function.identity(), 7L), "the same seed gave another order for the same batches");
        assertEquals(new HashSet<>(names()), new HashSet<>(one), "a shuffle lost or added a batch");
        assertEquals(40, one.size());
    }

    @Test
    void anotherSeedGivesAnotherOrderAndNeitherIsTheSortedOne() {
        List<String> seven = GameTestShuffle.order(names(), Function.identity(), 7L);
        List<String> eight = GameTestShuffle.order(names(), Function.identity(), 8L);
        List<String> sorted = names();
        Collections.sort(sorted);
        assertNotEquals(seven, eight);
        assertNotEquals(sorted, seven);
        assertNotEquals(sorted, eight);
    }

    @Test
    void noPropertyIsNoShuffleAndAWordIsAnError() {
        assertTrue(GameTestShuffle.seed(null).isEmpty());
        assertTrue(GameTestShuffle.seed(" ").isEmpty());
        assertEquals(OptionalLong.of(42L), GameTestShuffle.seed("42"));
        assertEquals(OptionalLong.of(-3L), GameTestShuffle.seed(" -3 "));
        assertThrows(IllegalArgumentException.class, () -> GameTestShuffle.seed("new"));
    }

    @Test
    void aSeedMovesTheFirstAutosaveTheSameWayEachTimeAndNoSeedLeavesVanillas() {
        assertTrue(GameTestShuffle.firstAutosave(OptionalLong.empty()).isEmpty(), "no seed moved the autosave");
        Set<Integer> ticks = new HashSet<>();
        for (long seed = -500; seed < 500; seed++) {
            int tick = GameTestShuffle.firstAutosave(OptionalLong.of(seed)).getAsInt();
            assertTrue(tick >= 1 && tick <= GameTestShuffle.AUTOSAVE_INTERVAL, "seed " + seed + " put the first autosave at tick " + tick);
            assertEquals(tick, GameTestShuffle.firstAutosave(OptionalLong.of(seed)).getAsInt(), "seed " + seed + " gave two ticks");
            ticks.add(tick);
        }
        assertTrue(ticks.size() > 900, "a thousand seeds gave only " + ticks.size() + " first autosave ticks");
        assertTrue(ticks.stream().anyMatch(tick -> tick < 1000) && ticks.stream().anyMatch(tick -> tick > 5000),
                "the ticks do not spread over the whole gap: " + ticks.stream().sorted().limit(5).toList());
        assertEquals(6000, GameTestShuffle.AUTOSAVE_INTERVAL, "vanilla's autosave gap at 20 ticks a second is 6,000 ticks");
    }

    @Test
    void theFirstAutosaveComesFromTheFirstTickToVanillasAndNoLater() {
        int least = Integer.MAX_VALUE;
        int most = Integer.MIN_VALUE;
        for (long seed = 0; seed < 60_000; seed++) {
            int tick = GameTestShuffle.firstAutosave(OptionalLong.of(seed)).getAsInt();
            least = Math.min(least, tick);
            most = Math.max(most, tick);
        }
        assertEquals(1, least, "the earliest first autosave over 60,000 seeds");
        assertEquals(GameTestShuffle.AUTOSAVE_INTERVAL, most, "the latest first autosave over 60,000 seeds");
    }
}
