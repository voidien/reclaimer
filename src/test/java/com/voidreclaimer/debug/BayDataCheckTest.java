package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class BayDataCheckTest {
    @Test
    void aCopyKeepingDataSaysWhatLoadsWhatDoesNotAndWhatHoldsItems() {
        var check = new BayDataCheck.Check(40, 9, Map.of("create:shaft", 3, "void_reclaimer:helm", 5, "minecraft:chest", 1), 6,
                List.of("1, 2, 3 (void_reclaimer:helm)"), 1, 1, List.of("4, 5, 6 (minecraft:chest)"));
        var lines = BayDataCheck.lines("vessel", check);
        assertEquals("Copy of vessel: 40 blocks, 9 keep block data: void_reclaimer:helm 5, create:shaft 3, minecraft:chest 1", lines.get(0));
        assertEquals("  6 would load; 1 would not: 1, 2, 3 (void_reclaimer:helm); 1 of a mod that is gone (kept as saved); 1 for a block with no block entity.",
                lines.get(1));
        assertEquals("  1 hold items, which a copy must never keep: 4, 5, 6 (minecraft:chest).", lines.get(2));
        assertEquals("  Nothing was placed, marked or saved.", lines.get(3));
    }

    @Test
    void aCopyKeepingNoDataSaysSoAndNamesNoItems() {
        var lines = BayDataCheck.lines("deck", new BayDataCheck.Check(12, 0, Map.of(), 0, List.of(), 0, 0, List.of()));
        assertEquals(List.of("Copy of deck: 12 blocks, 0 keep block data", "  None holds items (a copy never keeps them).", "  Nothing was placed, marked or saved."), lines);
    }

    @Test
    void aLongListIsCut() {
        var places = List.of("a", "b", "c", "d", "e", "f", "g");
        var check = new BayDataCheck.Check(7, 7, Map.of("x:y", 7), 0, places, 0, 0, List.of());
        assertTrue(BayDataCheck.lines("v", check).get(1).contains("7 would not: a, b, c, d, e and 2 more;"), BayDataCheck.lines("v", check).get(1));
    }

    @Test
    void anInventoryIsFoundByItsUsualKeys() {
        CompoundTag chest = new CompoundTag();
        chest.put("Items", new ListTag());
        assertTrue(BayDataCheck.holdsItems(chest));
        CompoundTag sign = new CompoundTag();
        sign.putString("front_text", "{}");
        assertFalse(BayDataCheck.holdsItems(sign));
    }
}
