package com.voidreclaimer.debug.showcase.factory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Wing;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The factory's labels fit a Holo Projector unwrapped, and its exhibits keep to their own slots. */
class FactoryLabelsTest {
    private static final int LINES = 8;
    private static final int CHARS = 48;

    @Test
    void everyLabelFitsAProjector() {
        List<String> problems = new ArrayList<>();
        for (Exhibit exhibit : FactoryWing.exhibits()) {
            if (exhibit.label().isEmpty() || exhibit.label().size() > LINES) {
                problems.add(exhibit.id() + " has " + exhibit.label().size() + " lines");
            }
            exhibit.label().stream().filter(line -> line.length() > CHARS).forEach(line -> problems.add(exhibit.id() + ": " + line.length() + " chars: " + line));
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void slotsDoNotOverlap() {
        Set<Integer> taken = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (Exhibit exhibit : FactoryWing.exhibits()) {
            if (exhibit.wing() != Wing.FACTORY) {
                problems.add(exhibit.id() + " is in " + exhibit.wing());
            }
            for (int slot = exhibit.slot(); slot < exhibit.slot() + exhibit.span(); slot++) {
                if (!taken.add(slot)) {
                    problems.add(exhibit.id() + " takes slot " + slot + " twice");
                }
            }
            if (exhibit.bounds().maxX() - exhibit.bounds().minX() + 1 > 64 * exhibit.span() - 8) {
                problems.add(exhibit.id() + " is wider than its slots");
            }
        }
        assertEquals(List.of(), problems);
    }
}
