package com.voidreclaimer.gametest;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WarmRunsTest {
    private static List<String> pick(String filter) {
        return WarmRuns.pick(filter, List.of("warmpullsavessel", "warmscreensetsmass", "warmdrillbreaksrock"), Function.identity(),
                (cls, name) -> GameTestFilter.matches(filter, cls, name));
    }

    @Test
    void aRequestPicksTestsByClassOrByName() {
        WarmRuns.note("WarmMassGameTests", "warmPullsAVessel");
        WarmRuns.note("WarmMassGameTests", "warmScreenSetsMass");
        WarmRuns.note("WarmDrillGameTests", "warmDrillBreaksRock");
        assertEquals(List.of("warmpullsavessel", "warmscreensetsmass"), pick("WarmMassGameTests"), "by class, which a test function does not carry");
        assertEquals(List.of("warmdrillbreaksrock"), pick("breaksrock"), "by name");
        assertEquals(List.of("warmpullsavessel", "warmdrillbreaksrock"), pick("pullsAVessel, warmdrill"), "terms are alternatives");
        assertEquals(List.of(), pick("nosuchtest"));
    }

    @Test
    void aBlankRequestPicksEveryTest() {
        assertEquals(3, pick("").size());
        assertEquals(3, pick(null).size());
    }

    @Test
    void anEntityOfAnEarlierRunIsStale() {
        assertTrue(WarmRuns.stale(1, 2), "left on disk by the run before");
        assertTrue(WarmRuns.stale(0, 1), "never marked: from before the server started");
        assertFalse(WarmRuns.stale(2, 2), "unloaded and loaded again within one run");
    }

    @Test
    void aRunWaitsForASteadyWorldButNotForEver() {
        assertFalse(WarmRuns.settled(0, 1));
        assertFalse(WarmRuns.settled(9, 150));
        assertTrue(WarmRuns.settled(10, 11), "the chunk count held");
        assertTrue(WarmRuns.settled(0, 200), "a world that never rests still runs");
    }
}
