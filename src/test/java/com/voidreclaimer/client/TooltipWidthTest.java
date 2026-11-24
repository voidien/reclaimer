package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Which tooltip lines are wrapped at our fixed width, and that the others stay (row n1123n-tooltip-width). */
class TooltipWidthTest {
    @Test
    void onlyOurDescriptionLinesAreOurs() {
        assertTrue(TooltipWidth.ours("block.void_reclaimer.dust_tank.tooltip"), "a block's line was not ours");
        assertTrue(TooltipWidth.ours("item.void_reclaimer.dust_sensor.tooltip"), "an item's line was not ours");
        assertFalse(TooltipWidth.ours("block.void_reclaimer.dust_tank"), "a block's name was taken for its line");
        assertFalse(TooltipWidth.ours("block.create.spout.tooltip"), "another mod's line was taken for ours");
        assertFalse(TooltipWidth.ours("item.minecraft.smithing_template.tooltip"), "a vanilla line was taken for ours");
    }

    @Test
    void aLineOfOursIsSplitWhereItStoodAndTheRestStay() {
        List<String> lines = new ArrayList<>(List.of("Name", "ours: one two three", "Create's line", "ours: four"));
        TooltipWidth.wrap(lines, line -> line.startsWith("ours: "), line -> List.of(line.substring(6).split(" ")));
        assertEquals(List.of("Name", "one", "two", "three", "Create's line", "four"), lines);
    }

    @Test
    void aSplitPieceIsNotSplitAgain() {
        List<String> lines = new ArrayList<>(List.of("ab"));
        TooltipWidth.wrap(lines, line -> true, line -> List.of(line, line));
        assertEquals(List.of("ab", "ab"), lines, "the pieces of a line went through the split a second time");
    }
}
