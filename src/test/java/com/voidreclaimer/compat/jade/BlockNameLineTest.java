package com.voidreclaimer.compat.jade;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlockNameLineTest {
    @Test
    void aNamedBellShowsItsNameUnderTheTitle() {
        assertTrue(BlockNameLine.shows("Dinner", "Bell"), "Jade's title of a named bell is still Bell");
        assertTrue(BlockNameLine.shows("North pump", "Gravity Generator"), "nor does our own named block's title say it");
        assertTrue(BlockNameLine.shows("Dinner", ""), "with Jade's title turned off the name still shows");
        assertTrue(BlockNameLine.shows("Dinner", null), "nor with no title at all");
    }

    @Test
    void aNamedChestWhoseTitleSaysItGetsNoSecondLine() {
        assertFalse(BlockNameLine.shows("Ores", "Ores"), "the chest's title is its name already");
        assertFalse(BlockNameLine.shows(null, "Bell"), "an unnamed block gets no line");
        assertFalse(BlockNameLine.shows(" ", "Bell"), "nor does a blank name");
    }
}
