package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class JournalLayoutTest {
    private static boolean inside(int[] pane, int x0, int y0, int x1, int y1) {
        return x0 >= pane[0] && y0 >= pane[1] && x1 <= pane[2] && y1 <= pane[3];
    }

    private static boolean overlap(int ax0, int ay0, int ax1, int ay1, int bx0, int by0, int bx1, int by1) {
        return ax0 < bx1 && bx0 < ax1 && ay0 < by1 && by0 < ay1;
    }

    @Test
    void theNarrowLayoutKeepsTheJournalsOldPlaces() {
        JournalLayout narrow = JournalLayout.twoColumns(ProductionLayout.NARROW_WIDTH);
        assertFalse(narrow.wide());
        assertEquals(155, narrow.listTop(), "the log list under the objectives, where it was");
        assertEquals(4, narrow.rows());
        assertEquals(208, narrow.textX());
        assertEquals(96, narrow.textWidth());
        assertEquals(-1, narrow.chipsY(), "no kind chips in the narrow panel");
        assertEquals(narrow, JournalLayout.of(ProductionLayout.twoColumns()));
    }

    @Test
    void theWideLayoutGivesTheObjectivesTheLeftAndTheListMoreRows() {
        JournalLayout wide = JournalLayout.of(ProductionLayout.threeZones());
        assertTrue(wide.wide());
        assertTrue(wide.rows() > JournalLayout.twoColumns(ProductionLayout.NARROW_WIDTH).rows(), "more rows than the narrow list");
        assertTrue(wide.objectivesBottom() - wide.objectivesTop() >= ObjectiveRows.MOST * (ObjectiveRows.ROW + ObjectiveRows.LINE),
                "room for three objectives each with two hint lines");
        assertTrue(wide.textWidth() >= 196, "the text no narrower than the wide panel's column was");
        assertTrue((ProductionLayout.PANES_BOTTOM - wide.textTop()) / 10 >= 7, "at least seven lines of text show at once");
    }

    @Test
    void everythingSitsInItsPaneAndNothingOverlaps() {
        for (JournalLayout layout : List.of(JournalLayout.twoColumns(ProductionLayout.NARROW_WIDTH), JournalLayout.twoZones())) {
            int panel = layout.wide() ? ProductionLayout.WIDE_WIDTH : ProductionLayout.NARROW_WIDTH;
            List<int[]> panes = layout.panes(panel);
            int[] objectives = {layout.objectivesX(), layout.objectivesTop(), layout.objectivesX() + layout.objectivesWidth(), layout.objectivesBottom()};
            int[] list = {layout.listX(), layout.listTop(), layout.listX() + layout.listWidth(), layout.listBottom()};
            // The list's bar sits in the gap right of it: between the two columns' panes in the narrow layout, as it always did.
            int[] bar = {layout.listX() + layout.listWidth(), layout.listTop(), layout.listX() + layout.listWidth() + layout.barGap(), layout.listBottom()};
            int[] text = {layout.textX(), layout.textTop(), layout.textBarX() + Kit.SCROLL_BAR, layout.textBottom()};
            for (int[] box : List.of(objectives, list, text)) {
                assertTrue(panes.stream().anyMatch(pane -> inside(pane, box[0], box[1], box[2], box[3])),
                        (layout.wide() ? "wide" : "narrow") + ": a box leaves its pane: " + java.util.Arrays.toString(box));
                assertTrue(box[2] <= panel - 6, "inside the panel");
            }
            assertFalse(overlap(objectives[0], objectives[1], objectives[2], objectives[3], list[0], list[1], list[2], list[3]));
            assertFalse(overlap(list[0], list[1], list[2], list[3], text[0], text[1], text[2], text[3]));
            assertFalse(overlap(objectives[0], objectives[1], objectives[2], objectives[3], text[0], text[1], text[2], text[3]));
            assertFalse(overlap(bar[0], bar[1], bar[2], bar[3], text[0], text[1], text[2], text[3]), "the list's bar clear of the text");
            assertTrue(bar[2] <= panel - 6, "the list's bar inside the panel");
            if (layout.wide()) {
                int[] chips = {layout.chipsX(), layout.chipsY(), layout.chipsX() + layout.chipsWidth(), layout.chipsY() + JournalLayout.CHIP};
                assertTrue(inside(panes.get(1), chips[0], chips[1], chips[2], chips[3]), "the chips in the right zone");
                assertFalse(overlap(chips[0], chips[1], chips[2], chips[3], list[0], list[1], list[2], list[3]));
                assertTrue(layout.headerY() + PaneHeader.HEIGHT <= layout.objectivesTop(), "the header over the objectives");
                int chip = JournalLayout.chipWidth(layout.chipsWidth(), JournalKind.ALL.size());
                assertTrue(JournalKind.ALL.size() * chip + (JournalKind.ALL.size() - 1) * AiTabs.GAP <= layout.chipsWidth(), "the chips fit their row");
                assertTrue(chip >= 66, "\"Systems (12)\" fits its chip: " + chip);
            }
        }
    }

    @Test
    void aPointOverTheTextIsToldFromOneOverTheList() {
        JournalLayout wide = JournalLayout.twoZones();
        assertTrue(wide.overText(wide.textX() + 5, wide.textTop() + 5));
        assertFalse(wide.overText(wide.listX() + 5, wide.listTop() + 5));
        JournalLayout narrow = JournalLayout.twoColumns(ProductionLayout.NARROW_WIDTH);
        assertTrue(narrow.overText(narrow.textX() + 5, narrow.textTop() + 5));
        assertFalse(narrow.overText(narrow.listX() + 5, narrow.listTop() + 5));
    }
}
