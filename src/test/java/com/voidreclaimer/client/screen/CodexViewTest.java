package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class CodexViewTest {
    /** The Replicator screen's content box: 320 wide less 6 px each side, from under the chips (38) to above the buttons (236 - 28). */
    private static final int BOX_WIDTH = 320 - 12;
    private static final int BOX_HEIGHT = 236 - 28 - 38;

    @Test
    void theListsRowsFitTheBox() {
        assertTrue(CodexView.ROWS * CodexView.ROW <= BOX_HEIGHT, CodexView.ROWS + " rows of " + CodexView.ROW + " overflow " + BOX_HEIGHT);
    }

    @Test
    void thePageKeepsRoomForItsText() {
        // About 30 characters a line: below that a page of three sentences turns into a column.
        int width = CodexView.textWidth(BOX_WIDTH);
        assertTrue(width >= 170, "the text is " + width + " px wide");
        assertEquals(BOX_WIDTH, CodexView.LIST_WIDTH + 8 + width + 8 + Kit.SCROLL_BAR + 2, "the list, the gap and the page fill the box");
    }

    @Test
    void aHeadingsRuleStaysInItsOwnRow() {
        // The list's rows, the Controls table's and a page's lines: the rule under a heading's name (PaneHeader.title, 10 px down) is the
        // row's last line, and the name starts at most 1 px above the row, in the gap a row leaves above its text.
        for (int height : new int[] {CodexView.ROW, CodexView.KEY_ROW, CodexView.LINE}) {
            int y = CodexView.headingY(100, height);
            assertEquals(100 + height - 1, y + 10, "the rule in a row " + height + " tall");
            assertTrue(y >= 99, "the name in a row " + height + " tall starts at " + y);
        }
    }

    @Test
    void systemsIsTheFirstChip() {
        assertEquals(CodexView.Page.SYSTEMS, CodexView.Page.values()[0]);
        assertEquals(CodexView.Page.SYSTEMS, CodexView.lastPage(), "the Codex opens on its first chip");
    }

    @Test
    void otherKeysListsEveryKeyNoOpenPageShowsOnceEach() {
        List<List<String>> open = List.of(List.of("key.dampener", "key.orbit"), List.of());
        List<List<String>> closed = List.of(List.of("key.map", "key.orbit"), List.of("key.relic", "key.map"));
        List<String> ours = List.of("key.dampener", "key.replicator", "key.relic", "key.recall");
        assertEquals(List.of("key.map", "key.relic", "key.replicator", "key.recall"), CodexView.otherKeys(open, closed, ours),
                "pages not open yet first, by page, then our keys on no page; nothing an open page lists, and nothing twice");
        assertEquals(List.of(), CodexView.otherKeys(List.of(List.of("key.map")), List.of(), List.of("key.map")), "every key on an open page");
    }

    @Test
    void aClickFindsTheControlsRowUnderIt() {
        int row = CodexView.KEY_ROW;
        assertEquals(-1, CodexView.rowAt(100, 0, 5, 99), "above the table");
        assertEquals(0, CodexView.rowAt(100, 0, 5, 100));
        assertEquals(1, CodexView.rowAt(100, 0, 5, 100 + row));
        assertEquals(7, CodexView.rowAt(100, 3, 5, 100 + 4 * row + row - 1), "scrolled by 3: the fifth row shown is line 7");
        assertEquals(-1, CodexView.rowAt(100, 3, 5, 100 + 5 * row), "below the last row shown");
        assertEquals(-1, CodexView.rowAt(100, 0, 0, 100), "no rows");
    }

    @Test
    void theLastChosenPageStaysChosenElseTheFirst() {
        ResourceLocation flight = VoidReclaimer.id("flight");
        ResourceLocation dust = VoidReclaimer.id("dust");
        ResourceLocation helm = VoidReclaimer.id("helm");
        List<ResourceLocation> pages = List.of(flight, dust);
        assertEquals(1, CodexView.chosen(pages, dust));
        assertEquals(0, CodexView.chosen(pages, helm), "a page not open yet (or gone with its datapack) falls back to the first");
        assertEquals(0, CodexView.chosen(pages, null), "nothing chosen yet");
        assertEquals(0, CodexView.chosen(List.of(), dust), "no pages: the view draws its empty line, and nothing is chosen");
    }

    /** Systems' list: each category's heading, then its pages in their order; the next heading after them. */
    @Test
    void eachHeadingStandsOverItsPages() {
        Component basics = Component.literal("Basics");
        Component other = Component.literal("Other");
        var rows = CodexView.rows(List.of(Map.entry(basics, List.of("flight", "energy")), Map.entry(other, List.of("pump"))));
        assertEquals(List.of(new CodexView.Row<>(basics, null), new CodexView.Row<>(null, "flight"), new CodexView.Row<>(null, "energy"),
                new CodexView.Row<>(other, null), new CodexView.Row<String>(null, "pump")), rows);
        assertEquals(List.of(), CodexView.rows(List.<Map.Entry<Component, List<String>>>of()));
    }
}
