package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A Control Panel row's lines: the first line of a kind that says it is titled is dropped, as the row's name already shows it; nothing
 * of a kind that does not is, however its lines look (the owner's answer n1205c-readout-for-block-q3).
 */
class BlockReadoutsTest {
    @Test
    void aTitledKindLosesItsFirstLine() {
        assertEquals(List.of("Cycle 50%", "In 3  Out 0"), BlockReadouts.withoutTitle(true, List.of("SPINNER", "Cycle 50%", "In 3  Out 0")));
        assertEquals(List.of("Day 2  06:00"), BlockReadouts.withoutTitle(true, List.of("MISSION CLOCK", "Day 2  06:00")));
        // The kind says it has a title, so its first line goes whatever it looks like.
        assertEquals(List.of("Energy 1 / 2 FE"), BlockReadouts.withoutTitle(true, List.of("Heater", "Energy 1 / 2 FE")));
    }

    @Test
    void aKindWithNoTitleKeepsEveryLine() {
        // An addon's status in capitals, a block name with no letter case, a line of numbers: none is hidden.
        assertEquals(List.of("ONLINE", "64 RPM"), BlockReadouts.withoutTitle(false, List.of("ONLINE", "64 RPM")));
        assertEquals(List.of("ONLINE"), BlockReadouts.withoutTitle(false, List.of("ONLINE")));
        assertEquals(List.of("\u52a0\u70ed\u5668", "Energy 1 / 2 FE"), BlockReadouts.withoutTitle(false, List.of("\u52a0\u70ed\u5668", "Energy 1 / 2 FE")));
        assertEquals(List.of("gauge 7"), BlockReadouts.withoutTitle(false, List.of("gauge 7")));
        assertEquals(List.of("42 / 50"), BlockReadouts.withoutTitle(false, List.of("42 / 50")));
    }

    @Test
    void noneWhenNothingFits() {
        assertEquals(List.of(), BlockReadouts.withoutTitle(true, List.of()));
        assertEquals(List.of(), BlockReadouts.withoutTitle(false, List.of()));
        assertEquals(List.of(), BlockReadouts.withoutTitle(true, List.of("HELM")));
    }
}
