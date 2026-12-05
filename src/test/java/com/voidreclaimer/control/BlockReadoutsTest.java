package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** A Control Panel row's lines: a kind's capitals title is dropped, as the row's name already shows it; nothing else is. */
class BlockReadoutsTest {
    @Test
    void theTitleLineIsDropped() {
        assertEquals(List.of("Cycle 50%", "In 3  Out 0"), BlockReadouts.withoutTitle(List.of("SPINNER", "Cycle 50%", "In 3  Out 0")));
        assertEquals(List.of("Day 2  06:00"), BlockReadouts.withoutTitle(List.of("MISSION CLOCK", "Day 2  06:00")));
    }

    @Test
    void aLineThatIsNoTitleStays() {
        // An addon's line, a device's block name, and a first line of numbers only are no titles.
        assertEquals(List.of("gauge 7"), BlockReadouts.withoutTitle(List.of("gauge 7")));
        assertEquals(List.of("Heater", "Energy 1 / 2 FE"), BlockReadouts.withoutTitle(List.of("Heater", "Energy 1 / 2 FE")));
        assertEquals(List.of("42 / 50"), BlockReadouts.withoutTitle(List.of("42 / 50")));
    }

    @Test
    void noneWhenNothingFits() {
        assertEquals(List.of(), BlockReadouts.withoutTitle(List.of()));
        assertEquals(List.of(), BlockReadouts.withoutTitle(List.of("HELM")));
    }
}
