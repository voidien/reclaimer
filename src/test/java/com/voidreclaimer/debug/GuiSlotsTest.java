package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The slot and hit-area lines of {@code quick.sh gui} (gui-slots-stars): grouped, one line each, with where to click. */
class GuiSlotsTest {
    private static GuiSlots.Slot slot(int index, int inContainer, String group, int x, int y, String item, int count) {
        return new GuiSlots.Slot(index, inContainer, group, x, y, 16, item, count);
    }

    /** The real case: a Fabricator's first output slot with plates in it, then the body's inventory, then the second output slot. */
    @Test
    void slotsAreGroupedInTheOrderTheirFirstSlotComes() {
        List<String> lines = GuiSlots.lines(List.of(
                slot(0, 0, "output", 388, 233, "void_reclaimer:iron_plate", 4),
                slot(9, 9, "player inventory", 212, 233, "", 0),
                slot(1, 1, "output", 406, 233, "", 0)), 0);
        assertEquals(6, lines.size(), String.join("\n", lines));
        assertTrue(lines.get(0).startsWith("Slots: 3 shown, 1 filled ("), lines.get(0));
        assertEquals("  output: 2 slots, 1 filled", lines.get(1));
        assertEquals("    #0   [ 0]   388  233  centre  396  241  16x16  void_reclaimer:iron_plate x4", lines.get(2));
        assertEquals("    #1   [ 1]   406  233  centre  414  241  16x16  empty", lines.get(3));
        assertEquals("  player inventory: 1 slots, 0 filled", lines.get(4));
        assertTrue(lines.get(5).startsWith("    #9   [ 9]   212  233  centre  220  241"), lines.get(5));
    }

    @Test
    void hiddenSlotsAreCountedNotListed() {
        List<String> lines = GuiSlots.lines(List.of(slot(0, 0, "block", 10, 10, "", 0)), 3);
        assertTrue(lines.get(0).startsWith("Slots: 1 shown, 0 filled, 3 hidden ("), lines.get(0));
        assertEquals(3, lines.size());
        assertTrue(GuiSlots.lines(List.of(), 0).isEmpty(), "a screen with no slots gets no slot lines");
        assertTrue(GuiSlots.lines(List.of(), 2).get(0).startsWith("Slots: 0 shown, 0 filled, 2 hidden"));
    }

    @Test
    void aSlotWithNoCountIsEmpty() {
        assertEquals("empty", GuiSlots.contents("minecraft:air", 0));
        assertEquals("empty", GuiSlots.contents("", 5));
        assertEquals("minecraft:iron_ingot x1", GuiSlots.contents("minecraft:iron_ingot", 1));
        assertTrue(slot(0, 0, "g", 0, 0, "minecraft:air", 0).empty());
        assertTrue(!slot(0, 0, "g", 0, 0, "minecraft:stone", 1).empty());
    }

    /** The star at a Fabricator row's right end: its centre is where a click saves or forgets the pattern. */
    @Test
    void aStarIsListedWithItsStateRowAndCentre() {
        List<String> lines = GuiSlots.spotLines(List.of(new GuiLayout.Rect(GuiSlots.star(true, "Mechanical Drill"), 354, 40, 12, 18),
                new GuiLayout.Rect(GuiSlots.star(false, "Iron Plate"), 354, 58, 12, 18)));
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).startsWith("Hit areas: 2 ("), lines.get(0));
        assertEquals("   354   40   12 x  18  centre  360   49  star on: Mechanical Drill", lines.get(1));
        assertEquals("   354   58   12 x  18  centre  360   67  star off: Iron Plate", lines.get(2));
        assertTrue(GuiSlots.spotLines(List.of()).isEmpty());
    }
}
