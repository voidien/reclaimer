package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.control.GridRows;
import com.voidreclaimer.control.RelayGrids;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.network.ControlRowsPayload;
import com.voidreclaimer.network.ControlSettingPayload;
import com.voidreclaimer.network.GridDronesPayload;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The Control tab's layout, scroll, lines, rows and order ({@link ControlLayout}). */
class ControlLayoutTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("deep_space"));
    private static final ResourceKey<Level> EARTH = ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("ruined_earth"));

    private static FarScreenRow row(ResourceKey<Level> dimension, int number, double distance, String status) {
        return new FarScreenRow(GlobalPos.of(dimension, new BlockPos(number, 80, 0)), Optional.of(VoidReclaimer.id("station_core")), distance, status,
                FarScreenRow.READY.equals(status) ? 0.5f : 0f);
    }

    private static int number(FarScreenRow row) {
        return row.place().pos().getX();
    }

    /** An open tab asks again every 2 s, on the 40th tick and each 40th after, never on its first (control-tab-live, cp-live-rows). */
    @Test
    void anOpenTabAsksAgainEveryTwoSeconds() {
        assertEquals(40, ControlLayout.ASK_AGAIN_TICKS);
        List<Integer> asked = java.util.stream.IntStream.rangeClosed(0, 130).filter(ControlLayout::asksAgain).boxed().toList();
        assertEquals(List.of(40, 80, 120), asked);
    }

    @Test
    void theRowsFitInsideThePaneAndThePanelOnTheSmallScreensAGuiScaleGives() {
        int fit = ControlLayout.rowsThatFit();
        assertTrue(fit >= 8, "only " + fit + " rows show at once");
        // 1280x720 at GUI scale 3 and 2.
        for (int[] screen : new int[][] {{426, 240}, {640, 360}}) {
            ControlLayout layout = ControlLayout.centred(screen[0], screen[1]);
            String at = screen[0] + "x" + screen[1];
            assertTrue(layout.left() >= 0 && layout.left() + ControlLayout.WIDTH <= screen[0], "the panel is wider than " + at);
            assertTrue(layout.top() >= 0 && layout.top() + ControlLayout.HEIGHT <= screen[1], "the panel is taller than " + at);
            assertTrue(layout.rowY(0) >= layout.top() + ControlLayout.PANE_TOP, "the first line starts above the pane at " + at);
            assertTrue(ControlLayout.HEADER_IN_LINE >= 0 && ControlLayout.HEADER_IN_LINE + PaneHeader.HEIGHT <= ControlLayout.ROW_HEIGHT,
                    "a header does not fit in its line");
            assertTrue(layout.rowY(fit - 1) + ControlLayout.ROW_HEIGHT <= layout.top() + ControlLayout.PANE_BOTTOM - ControlLayout.INSIDE,
                    "the last row shown runs out of the pane at " + at);
            ScrollBar bar = layout.bar(fit + 5);
            assertTrue(bar.top() + bar.height() <= layout.top() + ControlLayout.PANE_BOTTOM, "the scroll bar runs out of the pane at " + at);
        }
        assertTrue(ControlLayout.ROW_RIGHT < ControlLayout.BAR_X, "the rows run under the scroll bar");
        assertTrue(ControlLayout.BAR_X + Kit.SCROLL_BAR <= ControlLayout.PANE_RIGHT, "the scroll bar is outside the pane");
        assertTrue(ControlLayout.TEXT_ROOM > 200, "a row's text has room for a name, a distance and a signal");
    }

    @Test
    void theScrollStopsAtTheTopAndWhereTheLastRowIsAtTheBottom() {
        int fit = ControlLayout.rowsThatFit();
        assertEquals(0, ControlLayout.clampScroll(-3, 40));
        assertEquals(40 - fit, ControlLayout.clampScroll(1000, 40));
        assertEquals(7, ControlLayout.clampScroll(7, 40));
        assertEquals(0, ControlLayout.clampScroll(5, fit), "a list that fits does not scroll");
        assertEquals(0, ControlLayout.clampScroll(5, 0));
        ControlLayout layout = ControlLayout.centred(426, 240);
        assertEquals(40 - fit, layout.bar(40).furthest(), "the bar and the wheel stop at the same row");
    }

    @Test
    void theMouseFindsTheRowItIsOnScrolledAndNothingOffTheRows() {
        ControlLayout layout = ControlLayout.centred(640, 360);
        int fit = ControlLayout.rowsThatFit();
        int x = layout.left() + ControlLayout.TEXT_X;
        assertEquals(0, layout.rowAt(x, layout.rowY(0), 0, 30));
        assertEquals(2, layout.rowAt(x, layout.rowY(2) + ControlLayout.ROW_HEIGHT - 1, 0, 30));
        assertEquals(12, layout.rowAt(x, layout.rowY(2) + 5, 10, 30), "scrolled by ten");
        assertEquals(30 - fit, layout.rowAt(x, layout.rowY(0), 500, 30), "a scroll past the end reads as the furthest");
        assertEquals(-1, layout.rowAt(x, layout.rowY(0) - 1, 0, 30), "the header");
        assertEquals(-1, layout.rowAt(x, layout.rowY(fit), 0, 30), "under the last row shown");
        assertEquals(-1, layout.rowAt(x, layout.rowY(3), 0, 3), "past the list's end");
        assertEquals(-1, layout.rowAt(layout.left() + ControlLayout.BAR_X, layout.rowY(0), 0, 30), "the scroll bar");
        assertEquals(-1, layout.rowAt(layout.left() + ControlLayout.ROW_LEFT - 1, layout.rowY(0), 0, 30), "left of the rows");
        assertTrue(layout.onBar(layout.left() + ControlLayout.BAR_X, layout.rowY(0)));
        assertTrue(!layout.onBar(x, layout.rowY(0)));
    }

    @Test
    void readyRowsComeFirstThenTheNearestAndEqualRowsKeepTheServersOrder() {
        List<FarScreenRow> rows = List.of(
                row(SPACE, 1, 3000, FarScreenRow.OUT_OF_REACH),
                row(EARTH, 2, FarScreenRow.NOT_HERE, FarScreenRow.READY),
                row(SPACE, 3, 900, FarScreenRow.READY),
                row(SPACE, 4, FarScreenRow.NOT_HERE, FarScreenRow.NOT_LOADED),
                row(SPACE, 5, 120, FarScreenRow.READY),
                row(SPACE, 6, 900, FarScreenRow.READY),
                row(SPACE, 7, 40, FarScreenRow.OUT_OF_REACH),
                row(EARTH, 8, FarScreenRow.NOT_HERE, FarScreenRow.READY),
                row(SPACE, 9, FarScreenRow.NOT_HERE, FarScreenRow.NOT_LOADED));
        List<Integer> order = ControlLayout.order(rows).stream().map(ControlLayoutTest::number).toList();
        assertEquals(List.of(5, 3, 6, 2, 8, 7, 1, 4, 9), order);
        assertEquals(List.of(), ControlLayout.order(List.of()));
    }

    @Test
    void manyEqualRowsKeepTheirOrder() {
        List<FarScreenRow> rows = IntStream.range(0, 64).mapToObj(i -> row(SPACE, i, 500, FarScreenRow.READY)).toList();
        assertEquals(rows, ControlLayout.order(rows));
    }

    @Test
    void anUnreadAnswerSaysItIsReadingAndNoSectionIsASpectatorsTab() {
        assertEquals("screen.void_reclaimer.control.reading", key(ControlLayout.message(null)));
        assertEquals("screen.void_reclaimer.control.spectator", key(ControlLayout.message(List.of())));
        assertNull(ControlLayout.message(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(), 0))));
    }

    private static ControlRowsPayload.Row sent(FarScreenRow row, ResourceLocation kind) {
        return new ControlRowsPayload.Row(row.place(), row.kind(), kind, row.distance(), row.status(), row.strength(), Optional.empty(), List.of(), Optional.empty());
    }

    private static ControlRowsPayload.Row sent(FarScreenRow row, Optional<UUID> id) {
        return new ControlRowsPayload.Row(row.place(), row.kind(), GridRow.BLOCK, row.distance(), row.status(), row.strength(), Optional.empty(), List.of(), id);
    }

    /** The far list with rows {@code numbers}, each {@code number} blocks away at x {@code number}, none with an id. */
    private static List<ControlLayout.Line> far(IntStream numbers) {
        return ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(),
                numbers.mapToObj(n -> sent(row(SPACE, n, n, FarScreenRow.READY), GridRow.BLOCK)).toList(), 0)), Set.of());
    }

    @Test
    void aPickFollowsItsBlocksIdElseItsPlace() {
        UUID chest = UUID.randomUUID();
        List<ControlLayout.Line> before = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                sent(row(SPACE, 1, 10, FarScreenRow.READY), Optional.of(chest)), sent(row(SPACE, 2, 20, FarScreenRow.READY), Optional.empty())), 0)), Set.of());
        ControlLayout.Anchor picked = ControlLayout.Anchor.of((ControlLayout.Item) before.get(ControlLayout.findBlock(before, new ControlLayout.Anchor(Optional.of(chest), pos(SPACE, 99)))));
        assertEquals(Optional.of(chest), picked.id(), "the row carries its block's id");
        // The chest went aboard a ship: a new place, the same id, and a new block came to its old place.
        UUID other = UUID.randomUUID();
        List<ControlLayout.Line> after = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                sent(row(SPACE, 1, 5, FarScreenRow.READY), Optional.of(other)), sent(row(SPACE, 2, 20, FarScreenRow.READY), Optional.empty()),
                sent(row(SPACE, 7, 30, FarScreenRow.READY), Optional.of(chest))), 0)), Set.of());
        assertEquals(4, ControlLayout.findBlock(after, picked), "by id, at its new place, not the other block at its old one");
        List<ControlLayout.Line> gone = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                sent(row(SPACE, 1, 5, FarScreenRow.READY), Optional.of(other))), 0)), Set.of());
        assertEquals(-1, ControlLayout.findBlock(gone, picked), "another block's id at the place is not the picked block");
        assertEquals(2, ControlLayout.findBlock(gone, new ControlLayout.Anchor(Optional.empty(), pos(SPACE, 1))), "a pick with no id goes by place");
        assertEquals(3, ControlLayout.findBlock(after, new ControlLayout.Anchor(Optional.empty(), pos(SPACE, 2))));
        assertEquals(-1, ControlLayout.findBlock(after, null));
        // A /clone copied the chest's id: the row at its place is the chest; away from it, two rows with the id are no answer.
        List<ControlLayout.Line> cloned = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                sent(row(SPACE, 8, 5, FarScreenRow.READY), Optional.of(chest)), sent(row(SPACE, 1, 10, FarScreenRow.READY), Optional.of(chest))), 0)), Set.of());
        assertEquals(3, ControlLayout.findBlock(cloned, picked), "the row with its id at its place");
        assertEquals(-1, ControlLayout.findBlock(cloned, new ControlLayout.Anchor(Optional.of(chest), pos(SPACE, 99))));
    }

    @Test
    void theViewStaysOnTheSameBlocksAcrossAnswers() {
        // Line 0 is the not-aboard note, 1 the header, so line i is row i - 1.
        List<ControlLayout.Line> before = far(IntStream.rangeClosed(1, 30));
        assertEquals(10, ControlLayout.keepScroll(before, 10, before, false), "the same answer keeps the scroll");
        assertEquals(9, ControlLayout.keepScroll(before, 10, far(IntStream.rangeClosed(2, 30)), false),
                "a row gone above the view: row 9 stays at the view's top");
        assertEquals(11, ControlLayout.keepScroll(before, 10, far(IntStream.rangeClosed(0, 30)), false),
                "a row new above the view pushes the scroll down with it");
        // Row 9, at the top, is gone: the nearest kept row, row 10 just below, keeps its line.
        assertEquals(9, ControlLayout.keepScroll(before, 10, far(IntStream.rangeClosed(1, 30).filter(n -> n != 9)), false));
        // Rows 9 to 12 gone: rows 8 (one line above) and 13 (four below) are kept; 8 is nearer and stays just above the view.
        assertEquals(10, ControlLayout.keepScroll(before, 10, far(IntStream.rangeClosed(1, 30).filter(n -> n < 9 || n > 12)), false));
        assertEquals(0, ControlLayout.keepScroll(before, 10, far(IntStream.rangeClosed(40, 42)), false), "nothing kept: held in the list");
        assertEquals(0, ControlLayout.keepScroll(List.of(), 0, before, false));
    }

    private static ControlRowsPayload.Section section(ResourceLocation kind, Optional<String> name, List<ControlRowsPayload.Row> rows, int cut) {
        return new ControlRowsPayload.Section(kind, name, rows, cut);
    }

    /** What each line is, in a few letters: H title count/most, R number (lit when it opens), N key arguments. */
    private static List<String> describe(List<ControlLayout.Line> lines) {
        return lines.stream().map(line -> switch (line) {
            case ControlLayout.Header header -> "H " + key(header.title()) + " " + header.count() + "/" + header.most();
            case ControlLayout.Item item -> "R" + number(item.row()) + (item.openable() ? " lit" : "");
            case ControlLayout.DroneLine drone -> "D" + drone.drone().id().getLeastSignificantBits();
            case ControlLayout.Note note -> "N " + key(note.text()) + " " + List.of(((TranslatableContents) note.text().getContents()).getArgs());
        }).toList();
    }

    @Test
    void theGridComesFirstThenRemoteHeadersRowsAndTheCutLineInOneList() {
        List<ControlRowsPayload.Section> sections = List.of(
                section(GridInfo.SHIP, Optional.of("Test Deck"), List.of(
                        sent(row(SPACE, 1, 30, FarScreenRow.OUT_OF_REACH), GridRow.BLOCK),
                        sent(row(SPACE, 2, 9, FarScreenRow.READY), GridRow.BLOCK),
                        sent(row(SPACE, 3, 4, FarScreenRow.READY), GridRow.BLOCK),
                        sent(row(SPACE, 4, 2, FarScreenRow.READY), VoidReclaimer.id("addon_pipe"))), 7),
                section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                        sent(row(SPACE, 5, 900, FarScreenRow.OUT_OF_REACH), GridRow.BLOCK),
                        sent(row(SPACE, 6, 1200, FarScreenRow.READY), GridRow.BLOCK)), 0));
        // 2 is ready but not on the far list; 4 is an addon's row at a far list place: neither lights.
        Set<GlobalPos> openable = Set.of(pos(SPACE, 3), pos(SPACE, 4), pos(SPACE, 6));
        List<ControlLayout.Line> lines = ControlLayout.lines(sections, openable);
        assertEquals(List.of(
                "H screen.void_reclaimer.control.named 4/" + GridRows.CAP,
                "R4", "R3 lit", "R2", "R1",
                "N screen.void_reclaimer.control.cut [7]",
                "H screen.void_reclaimer.control.remote 2/" + FarScreens.MOST,
                "R6 lit", "R5"), describe(lines));
        ControlLayout.Header ship = (ControlLayout.Header) lines.get(0);
        Object[] named = ((TranslatableContents) ship.title().getContents()).getArgs();
        assertEquals("screen.void_reclaimer.control.ship", key((Component) named[0]));
        assertEquals("Test Deck", named[1]);
        assertEquals(VoidReclaimer.id("addon_pipe"), ((ControlLayout.Item) lines.get(1)).kind(), "a row keeps its kind");
    }

    /**
     * grid-relays: a far grid a relay reaches is a "VIA RELAY" section of at most 64 rows, its far screens machine lit only off the far
     * list, and one whose ship is not loaded is its header and a "Vessel not loaded" line, named by its relay's place.
     */
    @Test
    void aRelaysGridIsItsOwnSectionAndOneNotLoadedSaysSo() {
        List<ControlRowsPayload.Section> sections = List.of(
                section(ControlRowsPayload.RELAY_GRID, Optional.of("Tug"), List.of(
                        sent(row(SPACE, 1, 30, FarScreenRow.READY), GridRow.BLOCK),
                        sent(row(SPACE, 2, 40, FarScreenRow.READY), GridRow.BLOCK)), 3),
                section(ControlRowsPayload.RELAY_GRID_UNLOADED, Optional.of("10, 64, -4"), List.of(), 0),
                section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(), 0));
        List<ControlLayout.Line> lines = ControlLayout.lines(sections, Set.of(pos(SPACE, 2)), block -> true);
        assertEquals(List.of(
                "N screen.void_reclaimer.control.no_grid []",
                "H screen.void_reclaimer.control.named 2/" + RelayGrids.MOST_ROWS,
                "R1", "R2 lit",
                "N screen.void_reclaimer.control.cut [3]",
                "H screen.void_reclaimer.control.named 0/" + RelayGrids.MOST_ROWS,
                "N screen.void_reclaimer.control.relay_grid.not_loaded []",
                "H screen.void_reclaimer.control.remote 0/" + FarScreens.MOST,
                "N screen.void_reclaimer.far_screens.empty []"), describe(lines));
        Object[] named = ((TranslatableContents) ((ControlLayout.Header) lines.get(5)).title().getContents()).getArgs();
        assertEquals("screen.void_reclaimer.control.relay_grid_unloaded", key((Component) named[0]));
        assertEquals("10, 64, -4", named[1]);
    }

    /**
     * far-open-grid: a grid's ready block row of a far screens machine lights off the far list; a chest beside it, an addon's row, a row
     * out of reach and a REMOTE row off the list do not, and a far list place still lights as before.
     */
    @Test
    void aGridsFarScreensMachineLightsOffTheListAndNothingElseDoes() {
        FarScreenRow chest = new FarScreenRow(GlobalPos.of(SPACE, new BlockPos(7, 80, 0)), Optional.of(ResourceLocation.withDefaultNamespace("chest")), 3,
                FarScreenRow.READY, 0.5f);
        List<ControlRowsPayload.Section> sections = List.of(
                section(GridInfo.SHIP, Optional.empty(), List.of(
                        sent(row(SPACE, 1, 30, FarScreenRow.OUT_OF_REACH), GridRow.BLOCK),
                        sent(row(SPACE, 2, 9, FarScreenRow.READY), GridRow.BLOCK),
                        sent(row(SPACE, 4, 2, FarScreenRow.READY), VoidReclaimer.id("addon_pipe")),
                        sent(chest, GridRow.BLOCK)), 0),
                section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                        sent(row(SPACE, 5, 900, FarScreenRow.READY), GridRow.BLOCK),
                        sent(row(SPACE, 6, 1200, FarScreenRow.READY), GridRow.BLOCK)), 0));
        List<ControlLayout.Line> lines = ControlLayout.lines(sections, Set.of(pos(SPACE, 6)), block -> block.equals(VoidReclaimer.id("station_core")));
        assertEquals(List.of(
                "H screen.void_reclaimer.control.ship 4/" + GridRows.CAP,
                "R4", "R7", "R2 lit", "R1",
                "H screen.void_reclaimer.control.remote 2/" + FarScreens.MOST,
                "R5", "R6 lit"), describe(lines));
    }

    @Test
    void headersAndRowsScrollAsOneList() {
        List<ControlRowsPayload.Row> rows = IntStream.range(0, 30).mapToObj(i -> sent(row(SPACE, i, 10 + i, FarScreenRow.READY), GridRow.BLOCK)).toList();
        List<ControlLayout.Line> lines = ControlLayout.lines(List.of(section(GridInfo.STATION, Optional.empty(), rows, 0),
                section(ControlRowsPayload.REMOTE, Optional.empty(), rows.subList(0, 5), 0)), Set.of());
        assertEquals(1 + 30 + 1 + 5, lines.size());
        int fit = ControlLayout.rowsThatFit();
        assertEquals(lines.size() - fit, ControlLayout.clampScroll(1000, lines.size()), "the list scrolls to its last row, headers counted");
        ControlLayout layout = ControlLayout.centred(640, 360);
        int x = layout.left() + ControlLayout.TEXT_X;
        int remote = layout.rowAt(x, layout.rowY(31 - 25), 25, lines.size());
        assertTrue(lines.get(remote) instanceof ControlLayout.Header, "scrolled by 25, REMOTE's header is under the mouse with the rows");
        assertTrue(layout.rowAt(x, layout.rowY(0), 0, lines.size()) == 0 && lines.get(0) instanceof ControlLayout.Header);
    }

    @Test
    void notAboardAGridSaysSoAboveAnEmptyRemote() {
        assertEquals(List.of("N screen.void_reclaimer.control.no_grid []", "H screen.void_reclaimer.control.remote 0/" + FarScreens.MOST,
                        "N screen.void_reclaimer.far_screens.empty []"),
                describe(ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(), 0)), Set.of())));
    }

    @Test
    void aSectionsTitleIsItsKindsWordsWithItsNameAndAnAddonsKindFallsBackToItsPath() {
        assertEquals("screen.void_reclaimer.control.world_station", key(ControlLayout.title(GridInfo.WORLD_STATION, Optional.empty())));
        Component addon = ControlLayout.title(ResourceLocation.fromNamespaceAndPath("addon", "drone_bay"), Optional.empty());
        assertEquals("screen.addon.control.drone_bay", key(addon));
        assertEquals("DRONE BAY", ((TranslatableContents) addon.getContents()).getFallback());
        assertEquals("screen.void_reclaimer.control.remote", key(ControlLayout.title(ControlRowsPayload.REMOTE, Optional.of("ignored"))));
    }

    private static GlobalPos pos(ResourceKey<Level> dimension, int number) {
        return GlobalPos.of(dimension, new BlockPos(number, 80, 0));
    }

    @Test
    void anEightLinePaneAndTheListRowsAboveItFitAtGuiScaleThree() {
        int fit = ControlLayout.rowsThatFit(true);
        assertTrue(fit >= 4, "only " + fit + " rows show over the detail pane");
        assertEquals(8, ControlRowsPayload.MOST_LINES, "the pane is sized for the payload's most lines");
        // 1280x720 at GUI scale 3, the smallest screen the tab is drawn on whole, and scale 2.
        for (int[] screen : new int[][] {{426, 240}, {640, 360}}) {
            ControlLayout layout = ControlLayout.centred(screen[0], screen[1]);
            String at = screen[0] + "x" + screen[1];
            assertTrue(layout.top() >= 0 && layout.top() + ControlLayout.HEIGHT <= screen[1], "the panel is taller than " + at);
            int listBottom = layout.top() + ControlLayout.listBottom(true);
            assertTrue(layout.rowY(fit - 1) + ControlLayout.ROW_HEIGHT <= listBottom - ControlLayout.INSIDE, "the last row runs out of the list at " + at);
            ScrollBar bar = layout.bar(fit + 5, true);
            assertTrue(bar.top() + bar.height() <= listBottom, "the scroll bar runs into the detail pane at " + at);
            assertTrue(listBottom < layout.top() + ControlLayout.DETAIL_TOP, "the list's pane overlaps the detail pane at " + at);
            int lastLine = layout.top() + ControlLayout.detailLineY(ControlRowsPayload.MOST_LINES) + 9;
            assertTrue(lastLine <= layout.top() + ControlLayout.PANE_BOTTOM - ControlLayout.INSIDE, "the eighth state line runs out of the pane at " + at);
            assertTrue(layout.top() + ControlLayout.detailLineY(0) >= layout.top() + ControlLayout.OPEN_Y + ControlLayout.TITLE_HEIGHT,
                    "the place line runs under the open button at " + at);
            assertTrue(ControlLayout.OPEN_X + ControlLayout.OPEN_WIDTH <= ControlLayout.PANE_RIGHT - ControlLayout.INSIDE, "the open button leaves the pane");
            assertTrue(ControlLayout.NAME_ROOM > 100, "the name has no room beside the open button");
        }
        ControlLayout layout = ControlLayout.centred(426, 240);
        int x = layout.left() + ControlLayout.TEXT_X;
        assertEquals(-1, layout.rowAt(x, layout.rowY(fit), 0, 30, true), "the detail pane is no row");
        assertEquals(fit, layout.rowAt(x, layout.rowY(fit), 0, 30, false), "with nothing picked the list goes on there");
        assertEquals(30 - fit, ControlLayout.clampScroll(1000, 30, true));
    }

    @Test
    void aPickStaysOnItsPlaceAcrossAnswersAndScrollsIntoView() {
        List<ControlLayout.Line> before = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                sent(row(SPACE, 1, 10, FarScreenRow.READY), GridRow.BLOCK), sent(row(SPACE, 2, 20, FarScreenRow.READY), GridRow.BLOCK)), 0)), Set.of());
        assertEquals(3, ControlLayout.find(before, pos(SPACE, 2)), "under the not-aboard line and the header, the second row");
        // The next answer has 2 nearer, so it comes first: the pick follows its place, not its index.
        List<ControlLayout.Line> after = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                sent(row(SPACE, 1, 10, FarScreenRow.READY), GridRow.BLOCK), sent(row(SPACE, 2, 5, FarScreenRow.READY), GridRow.BLOCK)), 0)), Set.of());
        assertEquals(2, ControlLayout.find(after, pos(SPACE, 2)));
        assertEquals(-1, ControlLayout.find(after, pos(SPACE, 9)), "a place gone from the list drops the pick");
        assertEquals(-1, ControlLayout.find(after, null));
        int fit = ControlLayout.rowsThatFit(true);
        assertEquals(0, ControlLayout.scrollToShow(0, fit - 1, 30, true), "a row in view keeps the scroll");
        assertEquals(1, ControlLayout.scrollToShow(0, fit, 30, true), "a row under the list scrolls up to the bottom");
        assertEquals(3, ControlLayout.scrollToShow(9, 3, 30, true), "a row above the list scrolls to the top");
    }

    @Test
    void aRowsNameIsItsOwnElseItsBlocksAndItsPaneSaysItsLinesOrWhyThereAreNone() {
        FarScreenRow ready = row(SPACE, 1, 10, FarScreenRow.READY);
        ControlLayout.Item named = new ControlLayout.Item(ready, GridRow.BLOCK, true, Optional.of("Deck Gravity"), List.of("Pull: 0.80 g", "On"));
        ControlLayout.Item plain = new ControlLayout.Item(ready, GridRow.BLOCK, true, Optional.empty(), List.of());
        Optional<Component> block = Optional.of(Component.literal("Gravity Generator"));
        assertEquals("Deck Gravity", ControlLayout.name(named, block).getString());
        assertEquals("Gravity Generator", ControlLayout.name(plain, block).getString());
        assertEquals(List.of("Pull: 0.80 g", "On"), ControlLayout.state(named).stream().map(Component::getString).toList());
        assertEquals(List.of("screen.void_reclaimer.control.no_readout"), ControlLayout.state(plain).stream().map(ControlLayoutTest::key).toList());
        ControlLayout.Item away = new ControlLayout.Item(row(SPACE, 2, -1, FarScreenRow.NOT_LOADED), GridRow.BLOCK, false, Optional.empty(), List.of());
        assertEquals(List.of("screen.void_reclaimer.far_screens.not_loaded"), ControlLayout.state(away).stream().map(ControlLayoutTest::key).toList());
        List<ControlLayout.Line> lines = ControlLayout.lines(List.of(section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(
                new ControlRowsPayload.Row(ready.place(), ready.kind(), GridRow.BLOCK, 10, FarScreenRow.READY, 0.5f, Optional.of("Deck Gravity"),
                        List.of("On"), Optional.empty())), 0)), Set.of());
        ControlLayout.Item sentItem = (ControlLayout.Item) lines.get(2);
        assertEquals(Optional.of("Deck Gravity"), sentItem.name(), "the list keeps the row's name");
        assertEquals(List.of("On"), sentItem.state(), "the list keeps the row's lines");
    }

    /** The picked row's name box stands on the title line, clear of the open button and the place line, at GUI scale 2 and 3 (control-tab-rename). */
    @Test
    void theNameBoxFitsTheTitleLineBesideTheOpenButtonAtGuiScaleTwoAndThree() {
        // 1280x720 at GUI scale 3 and 2.
        for (int[] screen : new int[][] {{426, 240}, {640, 360}}) {
            ControlLayout layout = ControlLayout.centred(screen[0], screen[1]);
            String at = screen[0] + "x" + screen[1];
            int x = layout.left() + ControlLayout.NAME_BOX_X;
            int y = layout.top() + ControlLayout.NAME_BOX_Y;
            assertTrue(x >= layout.left() + ControlLayout.PANE_LEFT + ControlLayout.INSIDE, "the name box starts outside the pane at " + at);
            assertTrue(y >= layout.top() + ControlLayout.DETAIL_TOP + ControlLayout.INSIDE, "the name box starts above the detail pane at " + at);
            assertTrue(y + ControlLayout.TITLE_HEIGHT <= layout.top() + ControlLayout.detailLineY(0), "the name box runs over the place line at " + at);
            assertTrue(x + ControlLayout.nameBoxWidth(true) < layout.left() + ControlLayout.OPEN_X, "the name box runs under the open button at " + at);
            assertTrue(x + ControlLayout.nameBoxWidth(false) <= layout.left() + ControlLayout.PANE_RIGHT - ControlLayout.INSIDE,
                    "the name box leaves the pane at " + at);
            assertTrue(x >= 0 && x + ControlLayout.nameBoxWidth(false) <= screen[0], "the name box is off the screen at " + at);
        }
        // A whole name of the widest common letters (6 px) shows beside the open button, inside the box's 4 px each side.
        assertTrue(com.voidreclaimer.control.BlockNames.MAX_LENGTH * 6 <= ControlLayout.nameBoxWidth(true) - 8, "a long name does not fit the box");
    }

    /** A block row, ours or another mod's, is renamed from the tab when its block is known and loaded; an addon's own row never is. */
    @Test
    void onlyABlockRowWithItsBlockKnownAndLoadedIsRenamed() {
        FarScreenRow ready = row(SPACE, 1, 10, FarScreenRow.READY);
        assertTrue(ControlLayout.renamable(new ControlLayout.Item(ready, GridRow.BLOCK, true, Optional.empty(), List.of())));
        assertTrue(ControlLayout.renamable(new ControlLayout.Item(row(SPACE, 2, 400, FarScreenRow.OUT_OF_REACH), GridRow.BLOCK, false,
                Optional.of("Far"), List.of())), "a row out of reach keeps its box: the server says why not");
        assertFalse(ControlLayout.renamable(new ControlLayout.Item(row(SPACE, 3, -1, FarScreenRow.NOT_LOADED), GridRow.BLOCK, false,
                Optional.empty(), List.of())), "a row not loaded is renamed");
        assertFalse(ControlLayout.renamable(new ControlLayout.Item(ready, ResourceLocation.fromNamespaceAndPath("addon", "drone"), false,
                Optional.empty(), List.of())), "an addon's own row is renamed");
        FarScreenRow unknown = new FarScreenRow(ready.place(), Optional.empty(), 10, FarScreenRow.READY, 0.5f);
        assertFalse(ControlLayout.renamable(new ControlLayout.Item(unknown, GridRow.BLOCK, false, Optional.empty(), List.of())),
                "a row whose block is not known is renamed");
    }

    /** Enter sends the typed name stripped, an empty one clearing the name, and nothing when it changes nothing. */
    @Test
    void aTypedNameIsSentStrippedAndAnEmptyOneClearsAndAnUnchangedOneIsNotSent() {
        assertEquals(Optional.of("Deck Gravity"), ControlLayout.renameTo("  Deck Gravity ", Optional.empty()));
        assertEquals(Optional.of("Aft"), ControlLayout.renameTo("Aft", Optional.of("Fore")));
        assertEquals(Optional.of(""), ControlLayout.renameTo("   ", Optional.of("Fore")), "an empty name does not clear it");
        assertEquals(Optional.empty(), ControlLayout.renameTo("Fore ", Optional.of("Fore")), "an unchanged name is sent");
        assertEquals(Optional.empty(), ControlLayout.renameTo("", Optional.empty()), "clearing no name is sent");
    }

    private static ControlRowsPayload.Setting setting(String id, ControlRowsPayload.Kind kind, boolean active) {
        return new ControlRowsPayload.Setting(VoidReclaimer.id(id), kind, Component.literal("value"), active);
    }

    /**
     * The generator's settings as a box in plane mode, the most it shows (the switch, mode, shape, radius, strength and three sides),
     * fit the settings column with no scroll; the column stands inside the detail pane, right of the state lines, its controls inside
     * the rows' right edge and clear of the names; and the panel fits a 1080p screen at GUI scale 3 (640 x 360).
     */
    @Test
    void theGeneratorsSettingsFitTheColumnInsideTheDetailPane() {
        assertTrue(ControlLayout.settingsThatFit() >= 8, "the generator's eight settings scroll: " + ControlLayout.settingsThatFit());
        assertEquals(0, ControlLayout.clampSettingScroll(3, 8), "eight settings scroll");
        assertTrue(ControlLayout.SETTINGS_TOP + ControlLayout.settingsThatFit() * ControlLayout.SETTING_LINE <= ControlLayout.PANE_BOTTOM - ControlLayout.INSIDE,
                "the last setting runs past the detail pane");
        assertTrue(ControlLayout.SETTINGS_TOP >= ControlLayout.OPEN_Y + ControlLayout.TITLE_HEIGHT, "the settings overlap the title line");
        assertTrue(ControlLayout.DETAIL_TEXT_X + ControlLayout.STATE_ROOM < ControlLayout.SETTINGS_X, "the state lines run into the settings");
        assertTrue(ControlLayout.SETTINGS_X + ControlLayout.SETTING_NAME_ROOM < ControlLayout.CONTROL_X, "a setting's name runs into its control");
        assertTrue(ControlLayout.CONTROL_X + ControlLayout.CONTROL_WIDTH <= ControlLayout.BAR_X, "the controls run into the scroll bar");
        assertTrue(ControlLayout.CONTROL_WIDTH > 2 * ControlLayout.STEP_WIDTH + 24, "a number's value has no room between - and +");
        assertTrue(ControlLayout.SETTING_BUTTON < ControlLayout.SETTING_LINE, "two settings' buttons touch");
        assertTrue(ControlLayout.WIDTH <= 640 && ControlLayout.HEIGHT <= 360, "the panel is bigger than GUI scale 3 at 1080p");
        assertEquals(ControlLayout.STATE_ROOM, ControlLayout.detailRoom(true));
        assertEquals(ControlLayout.DETAIL_ROOM, ControlLayout.detailRoom(false), "a row with no settings loses its state lines' room");
    }

    /** A row with more settings than fit scrolls its column, never past its last setting; the mouse wheel works over the column only. */
    @Test
    void moreSettingsThanFitScrollTheColumn() {
        int fit = ControlLayout.settingsThatFit();
        assertEquals(0, ControlLayout.clampSettingScroll(-1, fit + 4));
        assertEquals(4, ControlLayout.clampSettingScroll(99, fit + 4));
        assertEquals(2, ControlLayout.clampSettingScroll(2, fit + 4));
        ControlLayout layout = ControlLayout.centred(640, 360);
        assertTrue(layout.settingBar(fit + 4).needed());
        assertFalse(layout.settingBar(fit).needed());
        int y = layout.settingY(0) + 1;
        assertTrue(layout.onSettings(layout.left() + ControlLayout.SETTINGS_X, y));
        assertTrue(layout.onSettings(layout.left() + ControlLayout.BAR_X, y), "the scroll bar is not the column's");
        assertFalse(layout.onSettings(layout.left() + ControlLayout.SETTINGS_X - 1, y), "the state lines scroll the settings");
        assertFalse(layout.onSettings(layout.left() + ControlLayout.SETTINGS_X, layout.settingY(fit)), "under the column scrolls it");
        assertEquals(layout.top() + ControlLayout.SETTINGS_TOP + 2 * ControlLayout.SETTING_LINE, layout.settingY(2));
    }

    /**
     * One click asks for one write: a toggle the other of what it is now; a choice the next option, a Shift-click the one before (the
     * choice's tooltip); a number a step down or up, a Shift-click the big step (the steppers' tooltip); a setting not active nothing.
     */
    @Test
    void aClickAsksForOneWriteByTheSettingsKind() {
        ControlRowsPayload.Setting on = setting("gravity_generator/on", new ControlRowsPayload.Kind.Toggle(true), true);
        assertEquals(Optional.of(new ControlSettingPayload.Value.On(false)), ControlLayout.press(on, false, false));
        assertEquals(Optional.of(new ControlSettingPayload.Value.On(true)),
                ControlLayout.press(setting("gravity_generator/on", new ControlRowsPayload.Kind.Toggle(false), true), false, true));
        ControlRowsPayload.Setting mode = setting("gravity_generator/mode", new ControlRowsPayload.Kind.Choice(List.of("point", "plane"), 0), true);
        assertEquals(Optional.of(new ControlSettingPayload.Value.Step((byte) 1, false)), ControlLayout.press(mode, false, false));
        assertEquals(Optional.of(new ControlSettingPayload.Value.Step((byte) -1, false)), ControlLayout.press(mode, false, true),
                "a Shift-click does not step a choice back");
        ControlRowsPayload.Setting radius = setting("gravity_generator/radius", new ControlRowsPayload.Kind.Slider(1, 32, 1, 8, 6), true);
        assertEquals(Optional.of(new ControlSettingPayload.Value.Step((byte) -1, false)), ControlLayout.press(radius, true, false));
        assertEquals(Optional.of(new ControlSettingPayload.Value.Step((byte) 1, false)), ControlLayout.press(radius, false, false));
        assertEquals(Optional.of(new ControlSettingPayload.Value.Step((byte) 1, true)), ControlLayout.press(radius, false, true),
                "a Shift-click is not the big step");
        assertEquals(Optional.empty(), ControlLayout.press(setting("gravity_generator/shape",
                new ControlRowsPayload.Kind.Choice(List.of("sphere", "box"), 0), false), false, false), "a greyed setting is written");
    }

    /** A setting's name is its lang key, a / in its path a .; an addon's with no words shows its path's last part. */
    @Test
    void aSettingIsNamedByItsLangKey() {
        Component name = ControlLayout.settingName(VoidReclaimer.id("gravity_generator/radius"));
        assertEquals("control_setting.void_reclaimer.gravity_generator.radius", key(name));
        assertEquals("pump rate", ((TranslatableContents) ControlLayout.settingName(ResourceLocation.fromNamespaceAndPath("addon", "pump/pump_rate"))
                .getContents()).getFallback());
    }

    /** A row's settings come with its line, in the order the server sent them. */
    @Test
    void aRowsSettingsComeWithItsLine() {
        FarScreenRow far = row(SPACE, 1, 10, FarScreenRow.READY);
        List<ControlRowsPayload.Setting> settings = List.of(setting("gravity_generator/on", new ControlRowsPayload.Kind.Toggle(true), true),
                setting("gravity_generator/radius", new ControlRowsPayload.Kind.Slider(1, 32, 1, 8, 6), true));
        ControlRowsPayload.Row sent = new ControlRowsPayload.Row(far.place(), far.kind(), GridRow.BLOCK, far.distance(), far.status(),
                far.strength(), Optional.empty(), List.of(), Optional.empty(), settings);
        List<ControlLayout.Line> lines = ControlLayout.lines(List.of(new ControlRowsPayload.Section(GridInfo.SHIP, Optional.empty(),
                List.of(sent), 0)), Set.of());
        ControlLayout.Item item = (ControlLayout.Item) lines.get(ControlLayout.find(lines, far.place()));
        assertEquals(settings, item.settings());
    }

    private static GridDronesPayload.Drone drone(long number, Optional<String> owner, String status, GridDronesPayload.Link... links) {
        return new GridDronesPayload.Drone(new UUID(0, number), owner, pos(SPACE, (int) number), status.equals(GridDronesPayload.NOT_LOADED) ? -1 : 5,
                status, "", -1f, List.of(links));
    }

    private static GridDronesPayload.Link link(String kind, int x) {
        return new GridDronesPayload.Link(kind, new BlockPos(x, 80, 0), true);
    }

    /** A link named by its kind and x, so a test reads which link a route took. */
    private static Component linkName(GridDronesPayload.Link link) {
        return Component.literal(link.kind() + link.pos().getX());
    }

    /**
     * control-tab-drones: the grid's drones stand under HELPER DRONES after the grid's sections and before REMOTE, in the server's order,
     * counted against the payload's cap, with a cut line; none listed off a grid or on a grid with no drone linked.
     */
    @Test
    void theDronesStandBetweenTheGridAndRemoteInTheServersOrderWithTheirCutLine() {
        ControlRowsPayload.Section grid = section(GridInfo.STATION, Optional.empty(), List.of(sent(row(SPACE, 1, 3, FarScreenRow.READY), GridRow.BLOCK)), 0);
        ControlRowsPayload.Section remote = section(ControlRowsPayload.REMOTE, Optional.empty(), List.of(sent(row(SPACE, 5, 900, FarScreenRow.READY), GridRow.BLOCK)), 0);
        GridDronesPayload drones = new GridDronesPayload(List.of(drone(8, Optional.empty(), "working"), drone(7, Optional.empty(), GridDronesPayload.NOT_LOADED)), 3);
        List<ControlLayout.Line> lines = ControlLayout.lines(List.of(grid, remote), Set.of(), block -> false, drones, Optional.of("Me"),
                ControlLayoutTest::linkName);
        assertEquals(List.of(
                "H screen.void_reclaimer.control.station 1/" + GridRows.CAP,
                "R1",
                "H screen.void_reclaimer.control.drones 2/" + GridDronesPayload.MOST,
                "D8", "D7",
                "N screen.void_reclaimer.control.cut [3]",
                "H screen.void_reclaimer.control.remote 1/" + FarScreens.MOST,
                "R5"), describe(lines));
        assertEquals(List.of("H screen.void_reclaimer.control.station 1/" + GridRows.CAP, "R1", "H screen.void_reclaimer.control.drones 1/"
                + GridDronesPayload.MOST, "D8"), describe(ControlLayout.lines(List.of(grid), Set.of(), block -> false,
                new GridDronesPayload(List.of(drone(8, Optional.empty(), "working")), 0), Optional.of("Me"), ControlLayoutTest::linkName)),
                "with no REMOTE the drones come last");
        assertEquals(describe(ControlLayout.lines(List.of(grid, remote), Set.of())), describe(ControlLayout.lines(List.of(grid, remote), Set.of(),
                block -> false, GridDronesPayload.NONE, Optional.of("Me"), ControlLayoutTest::linkName)), "no drone: no section");
        assertEquals(describe(ControlLayout.lines(List.of(remote), Set.of())), describe(ControlLayout.lines(List.of(remote), Set.of(),
                block -> false, drones, Optional.of("Me"), ControlLayoutTest::linkName)), "off a grid: no section");
        // A drone line is never picked or followed: the pick and the scroll look at rows only.
        assertEquals(-1, ControlLayout.find(lines, pos(SPACE, 8)));
    }

    /**
     * A drone's words: "Helper Drone" for one's own or an unowned one, "Name's drone" for a LAN guest's; its route from its start to its
     * destination, or the one end it has; its mark's word, the far list's "not loaded" for one not loaded, an unknown word spaced out.
     */
    @Test
    void aDronesRowSaysWhoseItIsItsRouteAndItsMark() {
        Optional<String> me = Optional.of("Me");
        Component own = ControlLayout.droneLabel(drone(1, me, "working", link("destination", 2), link("source", 1)), me, ControlLayoutTest::linkName);
        assertEquals("screen.void_reclaimer.control.drone.line", key(own));
        Object[] parts = ((TranslatableContents) own.getContents()).getArgs();
        assertEquals("entity.void_reclaimer.helper_drone", key((Component) parts[0]));
        assertEquals("screen.void_reclaimer.control.drone.route", key((Component) parts[1]));
        Object[] route = ((TranslatableContents) ((Component) parts[1]).getContents()).getArgs();
        assertEquals("source1", ((Component) route[0]).getString());
        assertEquals("destination2", ((Component) route[1]).getString());
        assertEquals("hud.void_reclaimer.helper.mark.working", key((Component) parts[2]));
        assertEquals("entity.void_reclaimer.helper_drone", key((Component) ((TranslatableContents) ControlLayout.droneLabel(
                drone(1, Optional.empty(), "idle"), me, ControlLayoutTest::linkName).getContents()).getArgs()[0]), "no owner: a plain Helper Drone");

        Component guests = ControlLayout.droneLabel(drone(2, Optional.of("Alex"), GridDronesPayload.NOT_LOADED, link("mine", 3), link("collect", 4)),
                me, ControlLayoutTest::linkName);
        Object[] guestParts = ((TranslatableContents) guests.getContents()).getArgs();
        assertEquals("screen.void_reclaimer.control.drone.owner", key((Component) guestParts[0]));
        assertEquals("Alex", ((TranslatableContents) ((Component) guestParts[0]).getContents()).getArgs()[0]);
        assertEquals("mine3", ((Component) guestParts[1]).getString(), "no destination: the first start alone, a mine before a collect point");
        assertEquals("screen.void_reclaimer.far_screens.not_loaded", key((Component) guestParts[2]));

        Component bare = ControlLayout.droneLabel(drone(3, me, "idle"), me, ControlLayoutTest::linkName);
        assertEquals("screen.void_reclaimer.control.named", key(bare), "no links: who and its mark only");
        assertEquals("destination9", ControlLayout.droneRoute(drone(4, me, "working", link("destination", 9)), ControlLayoutTest::linkName)
                .orElseThrow().getString());
        assertEquals("some new word", ((TranslatableContents) ControlLayout.droneStatus("some_new_word").getContents()).getFallback());
    }

    /**
     * The "Show on HUD" line fits the detail pane's foot (control-tab-pin-switch): under the eighth state line and the settings column,
     * its count or the cap's refusal beside the switch inside the pane, and the list still shows its 4 rows over the pane at GUI scale 3.
     */
    @Test
    void theSwitchFitsUnderTheStateLinesAndTheSettingsAndTheListKeepsItsRows() {
        assertTrue(ControlLayout.rowsThatFit(true) >= 4, "the pin line cost the list a row: " + ControlLayout.rowsThatFit(true));
        assertTrue(ControlLayout.settingsThatFit() >= 8, "the pin line cost the settings a line: " + ControlLayout.settingsThatFit());
        int lastState = ControlLayout.detailLineY(ControlRowsPayload.MOST_LINES) + 8;
        assertTrue(lastState <= ControlLayout.PIN_Y, "the eighth state line runs into the switch");
        assertTrue(ControlLayout.SETTINGS_TOP + ControlLayout.settingsThatFit() * ControlLayout.SETTING_LINE <= ControlLayout.PIN_Y,
                "the last setting runs into the switch");
        assertEquals(ControlLayout.PANE_BOTTOM - ControlLayout.INSIDE, ControlLayout.PIN_Y + ControlLayout.PIN_LINE, "the switch leaves the pane's foot");
        assertTrue(ControlLayout.PIN_X >= ControlLayout.PANE_LEFT + ControlLayout.INSIDE, "the switch leaves the pane's left");
        assertTrue(ControlLayout.PIN_X + ControlLayout.PIN_WIDTH < ControlLayout.PIN_TEXT_X, "the count runs into the switch");
        // "Show on HUD" is 61 px in the default font (seen in the client), centred; the mark stands 3 px in at its left, and 2 px clear of
        // the words (at 80 px wide they touched it).
        assertTrue((ControlLayout.PIN_WIDTH - 66) / 2 >= 3 + Kit.DOT + 2, "the switch's words run into its mark");
        // "At most 16 blocks show on the HUD": 33 characters, about 5 px each.
        assertTrue(ControlLayout.PIN_TEXT_ROOM >= 33 * 5 + 10, "the cap's refusal has no room: " + ControlLayout.PIN_TEXT_ROOM);
        assertTrue(ControlLayout.PIN_MARK_X + Kit.DOT <= ControlLayout.ROW_RIGHT, "a pinned row's mark leaves its row");
        assertTrue(ControlLayout.TEXT_X + ControlLayout.textRoom(true) < ControlLayout.PIN_MARK_X, "a pinned row's words run into its mark");
        assertEquals(ControlLayout.TEXT_ROOM, ControlLayout.textRoom(false));
    }

    /**
     * The switch's rules, read off the synced list (control-tab-pin-switch): a pin is the row's block by its id when both have one, else
     * by its place; "n / 16 on HUD" counts the list against its cap of 16; the cap refuses a 17th block, never one already pinned; and the
     * switch shows on a block row whose block is known, or on any row the list holds, so a pin can always be taken off.
     */
    @Test
    void theSwitchIsLitByTheSyncedListAndTheCapRefusesASeventeenthBlock() {
        UUID id = new UUID(7, 7);
        FarScreenRow here = row(SPACE, 1, 10, FarScreenRow.READY);
        ControlLayout.Item withId = new ControlLayout.Item(here, GridRow.BLOCK, true, Optional.empty(), List.of(), Optional.of(id));
        HudMarks.Pin moved = new HudMarks.Pin(GlobalPos.of(SPACE, new BlockPos(500, 80, 0)), Optional.of(id), Optional.empty(), Optional.empty());
        HudMarks one = HudMarks.NONE.with(moved).orElseThrow();
        assertTrue(ControlLayout.pinned(withId, one), "a block that moved with its ship reads as pinned by its id");
        ControlLayout.Item noId = new ControlLayout.Item(here, GridRow.BLOCK, true, Optional.empty(), List.of());
        assertFalse(ControlLayout.pinned(noId, one), "a row with no id is pinned by a pin elsewhere");
        HudMarks atPlace = HudMarks.NONE.with(HudMarks.Pin.at(here.place())).orElseThrow();
        assertTrue(ControlLayout.pinned(noId, atPlace), "a row with no id reads its pin by place");
        assertTrue(ControlLayout.pinned(withId, HudMarks.NONE.with(new HudMarks.Pin(here.place(), Optional.of(id), Optional.empty(),
                Optional.empty())).orElseThrow()));
        assertFalse(ControlLayout.pinned(withId, HudMarks.NONE));

        assertEquals(16, HudMarks.MOST_PINS);
        Component count = ControlLayout.onHud(one);
        assertEquals(ControlLayout.ON_HUD, key(count));
        assertEquals(List.of(1, 16), List.of(((TranslatableContents) count.getContents()).getArgs()));
        HudMarks full = HudMarks.NONE;
        for (int i = 0; i < HudMarks.MOST_PINS; i++) {
            full = full.with(HudMarks.Pin.at(GlobalPos.of(EARTH, new BlockPos(i, 70, 0)))).orElseThrow();
        }
        assertEquals(List.of(16, 16), List.of(((TranslatableContents) ControlLayout.onHud(full).getContents()).getArgs()));
        assertTrue(ControlLayout.capRefuses(noId, full), "a 17th block is not refused");
        assertFalse(ControlLayout.capRefuses(noId, full.without(HudMarks.Pin.at(GlobalPos.of(EARTH, new BlockPos(0, 70, 0))))),
                "the 16th block is refused");
        HudMarks fullWithIt = full.without(HudMarks.Pin.at(GlobalPos.of(EARTH, new BlockPos(0, 70, 0)))).with(HudMarks.Pin.at(here.place()))
                .orElseThrow();
        assertFalse(ControlLayout.capRefuses(noId, fullWithIt), "a block already pinned is refused at the cap");
        assertEquals(List.of(16), List.of(((TranslatableContents) ControlLayout.pinsFull().getContents()).getArgs()));
        assertEquals("message.void_reclaimer.control.pins_full", key(ControlLayout.pinsFull()));

        assertTrue(ControlLayout.pinnable(noId, HudMarks.NONE));
        assertTrue(ControlLayout.pinnable(new ControlLayout.Item(row(SPACE, 3, -1, FarScreenRow.NOT_LOADED), GridRow.BLOCK, false,
                Optional.empty(), List.of()), HudMarks.NONE), "a row not loaded has no switch: the server says why it refuses");
        ControlLayout.Item addon = new ControlLayout.Item(here, ResourceLocation.fromNamespaceAndPath("addon", "drone"), false, Optional.empty(), List.of());
        assertFalse(ControlLayout.pinnable(addon, HudMarks.NONE), "an addon's own row has the switch");
        FarScreenRow unknown = new FarScreenRow(here.place(), Optional.empty(), 10, FarScreenRow.READY, 0.5f);
        ControlLayout.Item unknownBlock = new ControlLayout.Item(unknown, GridRow.BLOCK, false, Optional.empty(), List.of());
        assertFalse(ControlLayout.pinnable(unknownBlock, HudMarks.NONE), "a row whose block is not known has the switch");
        assertTrue(ControlLayout.pinnable(unknownBlock, atPlace), "a pinned row whose block is not known can't be unpinned");
    }

    private static String key(Component text) {
        return ((TranslatableContents) text.getContents()).getKey();
    }
}
