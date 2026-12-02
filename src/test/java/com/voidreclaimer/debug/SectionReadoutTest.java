package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The words of {@code debug section}. */
class SectionReadoutTest {
    @Test
    void aSectionReadsAsItsPlaceItsBlocksItsCountsAndItsObject() {
        List<String> lines = SectionReadout.lines(new SectionReadout.Read(12, 3, -5, "in the world", 7, false, 412, 412, 0x1a2b3c));
        assertEquals(List.of(
                "Section 12 3 -5 (blocks 192 48 -80 to 207 63 -65), in the world",
                "  changes: 7 (blocks set to another state since this section was made, loaded or read from the server)",
                "  only air: no, 412 blocks not air",
                "  object 001a2b3c (a section loaded or made anew is another object, counted from 0)"), lines);
    }

    @Test
    void anEmptySectionSaysOnlyAirAndOneBlockIsOne() {
        assertEquals("  only air: yes, 0 blocks not air",
                SectionReadout.lines(new SectionReadout.Read(0, 0, 0, "in the world", 0, true, 0, 0, 1)).get(2));
        assertEquals("  only air: no, 1 block not air",
                SectionReadout.lines(new SectionReadout.Read(0, 0, 0, "in the world", 1, false, 1, 1, 1)).get(2));
    }

    @Test
    void aKeptCountThatDisagreesWithTheBlocksShowsBoth() {
        assertEquals("  only air: no, 3 blocks not air (counted anew from its blocks: 2)",
                SectionReadout.lines(new SectionReadout.Read(0, 0, 0, "in the world", 1, false, 3, 2, 1)).get(2));
    }

    @Test
    void aSectionBelowNoughtCoversItsOwnSixteenBlocks() {
        assertEquals("Section -1 -4 0 (blocks -16 -64 0 to -1 -49 15)", SectionReadout.head(-1, -4, 0));
    }
}
