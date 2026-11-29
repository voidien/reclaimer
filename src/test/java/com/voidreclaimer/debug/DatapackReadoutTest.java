package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code debug datapack}'s lines: a count that agrees with what follows, each problem as the check words it, in its order. */
class DatapackReadoutTest {
    @Test
    void nothingDanglingSaysSoAndWhatWasRead() {
        assertEquals(List.of("Every id the loaded data names exists (the recipes and loot tables as of the last /reload, the other data"
                + " as the world loaded)"), DatapackReadout.lines(List.of()));
    }

    @Test
    void oneProblemIsCountedInTheSingular() {
        assertEquals(List.of("1 id in the loaded data names nothing (" + DatapackReadout.WHAT + "):",
                "  Chassis a:b names the size class a:c in \"size_class\", which does not exist"),
                DatapackReadout.lines(List.of("Chassis a:b names the size class a:c in \"size_class\", which does not exist")));
    }

    @Test
    void severalProblemsAreCountedAndKeepTheirOrder() {
        assertEquals(List.of("2 ids in the loaded data name nothing (" + DatapackReadout.WHAT + "):", "  second", "  first"),
                DatapackReadout.lines(List.of("second", "first")));
    }
}
