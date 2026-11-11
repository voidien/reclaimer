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
    void aTestsOwnResetRunsAsEachWarmRunBegins() {
        int[] runs = {0};
        int before = WarmRuns.resetTests();
        WarmRuns.onBegin(() -> runs[0]++);
        WarmRuns.onBegin(() -> {
            throw new IllegalStateException("a reset that fails");
        });
        assertEquals(before + 1, WarmRuns.resetTests(), "the failing one is not counted, and does not stop the rest");
        WarmRuns.resetTests();
        assertEquals(2, runs[0], "once for every run");
    }

    @Test
    void aRunWaitsForASteadyWorldButNotForEver() {
        assertFalse(WarmRuns.settled(0, 1));
        assertFalse(WarmRuns.settled(9, 150));
        assertTrue(WarmRuns.settled(10, 11), "the chunk count held");
        assertTrue(WarmRuns.settled(0, 200), "a world that never rests still runs");
    }

    /** A class that clears its state when the server stops must be in the list a warm server resets between runs. */
    @Test
    void everyListenerOfTheServersStopIsResetBetweenWarmRuns() throws java.io.IOException {
        // The game's tests run from another directory than the fast ones: find the repository from wherever this is.
        java.nio.file.Path top = java.nio.file.Path.of("").toAbsolutePath();
        while (!java.nio.file.Files.exists(top.resolve("CLAUDE.md"))) {
            top = top.getParent();
        }
        java.nio.file.Path root = top.resolve("src/main/java");
        java.util.regex.Pattern listener = java.util.regex.Pattern.compile("\\(Server(Stopped|Stopping)Event \\w+\\)");
        List<String> found;
        try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(root)) {
            found = files.filter(file -> file.toString().endsWith(".java")).filter(file -> {
                try {
                    return listener.matcher(java.nio.file.Files.readString(file)).find();
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).map(file -> root.relativize(file).toString().replace(".java", "").replace(java.io.File.separatorChar, '.')).sorted().toList();
        }
        assertFalse(found.isEmpty(), "no listener found: the pattern is wrong");
        assertEquals(found, WarmRuns.SESSION_STATE.stream().sorted().toList(),
                "WarmRuns.SESSION_STATE must name every class with a listener of the server's stop, and no other");
    }
}
