package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarScreenRow;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The Control tab's layout, scroll, rows and order ({@link ControlLayout}). */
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
            assertTrue(layout.rowY(0) >= layout.top() + ControlLayout.HEADER_Y + PaneHeader.HEIGHT, "the first row is under the header at " + at);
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
    void anUnreadListSaysItIsReadingAndAnEmptyOneHowAMachineJoins() {
        assertEquals("screen.void_reclaimer.control.reading", key(ControlLayout.message(null)));
        assertEquals("screen.void_reclaimer.far_screens.empty", key(ControlLayout.message(List.of())));
        assertNull(ControlLayout.message(List.of(row(SPACE, 1, 10, FarScreenRow.READY))));
    }

    @Test
    void anAnswerGoesToTheOpenTabAndOneTheClosedTabAskedForOpensNothing() {
        assertEquals(ControlLayout.Answer.CONTROL, ControlLayout.answer(true, true, false));
        assertEquals(ControlLayout.Answer.CONTROL, ControlLayout.answer(true, false, false));
        assertEquals(ControlLayout.Answer.LIST, ControlLayout.answer(false, false, true), "the Far Screens key over the game");
        assertEquals(ControlLayout.Answer.DROPPED, ControlLayout.answer(false, true, true), "the tab closed before its answer came");
        assertEquals(ControlLayout.Answer.DROPPED, ControlLayout.answer(false, false, false), "a late answer over another screen");
    }

    private static String key(net.minecraft.network.chat.Component text) {
        return ((TranslatableContents) text.getContents()).getKey();
    }
}
