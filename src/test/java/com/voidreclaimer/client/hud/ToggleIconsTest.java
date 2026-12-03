package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ToggleIconsTest {
    private static List<ToggleIcons.Glyph> glyphs(List<ToggleIcons.Toggle> toggles) {
        return toggles.stream().map(ToggleIcons.Toggle::glyph).toList();
    }

    @Test
    void theRowKeepsItsOrderAndSaysWhichAreOn() {
        List<ToggleIcons.Toggle> row = ToggleIcons.toggles(false, true, false, true, true, false);
        assertEquals(List.of(ToggleIcons.Glyph.THRUSTERS, ToggleIcons.Glyph.DAMPENER, ToggleIcons.Glyph.ORBIT_CAMERA,
                ToggleIcons.Glyph.BLACK_HOLE_MARKS), glyphs(row));
        assertEquals(List.of(true, false, true, false), row.stream().map(ToggleIcons.Toggle::on).toList());
        List<ToggleIcons.Toggle> flipped = ToggleIcons.toggles(false, false, true, false, true, true);
        assertEquals(List.of(false, true, false, true), flipped.stream().map(ToggleIcons.Toggle::on).toList());
    }

    @Test
    void theBlackHoleMarksShowOnlyOnceOneIsFoundHere() {
        assertEquals(List.of(ToggleIcons.Glyph.THRUSTERS, ToggleIcons.Glyph.DAMPENER, ToggleIcons.Glyph.ORBIT_CAMERA),
                glyphs(ToggleIcons.toggles(false, true, true, false, false, true)));
    }

    @Test
    void nothingWhileSeated() {
        assertTrue(ToggleIcons.toggles(true, true, true, true, true, true).isEmpty());
    }

    @Test
    void theThrustersAreOnUnlessSwitchedOffOrCreativeWithoutTheirKey() {
        assertTrue(ToggleIcons.thrustersOn(false, false, false));
        assertFalse(ToggleIcons.thrustersOn(true, false, false));
        assertFalse(ToggleIcons.thrustersOn(false, true, false));
        assertTrue(ToggleIcons.thrustersOn(false, true, true));
        assertFalse(ToggleIcons.thrustersOn(true, true, true));
    }

    @Test
    void theRowIsAsWideAsItsIconsAndGaps() {
        assertEquals(0, ToggleIcons.width(0));
        assertEquals(ToggleIcons.SIZE, ToggleIcons.width(1));
        assertEquals(4 * ToggleIcons.SIZE + 3 * ToggleIcons.GAP, ToggleIcons.width(4));
        assertTrue(ToggleIcons.width(4) < HudSlots.leftOfHotbarRoom(320), "the whole row fits beside the hotbar at the smallest width");
    }

    @Test
    void eachGlyphIsItsOwnShapeAndItsShadowFitsTheRow() {
        Set<List<String>> seen = new HashSet<>();
        for (ToggleIcons.Glyph glyph : ToggleIcons.Glyph.ALL) {
            assertEquals(ToggleIcons.SIZE, glyph.rows().size(), glyph.name());
            assertTrue(seen.add(glyph.rows()), glyph.name() + " looks like another glyph");
            // Drawn a pixel down, its shadow a pixel lower still: inside the row's height.
            int lowest = glyph.spans().stream().mapToInt(span -> span[1]).max().orElse(-1);
            assertTrue(1 + lowest + 1 < ToggleIcons.HEIGHT, glyph.name() + "'s shadow leaves the row");
            assertFalse(glyph.spans().isEmpty(), glyph.name());
        }
        assertEquals(4, ToggleIcons.Glyph.ALL.size());
    }

    @Test
    void litAndDimDiffer() {
        assertNotEquals(ToggleIcons.LIT, ToggleIcons.DIM);
        assertTrue((ToggleIcons.DIM >>> 24) < 0xFF, "off is see-through, so on stands out by more than its colour");
    }
}
