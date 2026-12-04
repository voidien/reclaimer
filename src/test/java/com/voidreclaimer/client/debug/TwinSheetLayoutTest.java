package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The arithmetic of {@code /vrphoto twinsheet} ({@link TwinSheetLayout}). */
class TwinSheetLayoutTest {
    private static DebugScreens.Entry entry(String name, String... states) {
        return new DebugScreens.Entry(name, "about", mc -> null,
                java.util.Arrays.stream(states).map(state -> new DebugScreens.State(state, "about", mc -> null)).toList());
    }

    @Test
    void onlyTheVanillaTwinsAreOnTheSheetInTheirOrder() {
        List<DebugScreens.Entry> entries = List.of(entry("shell_picker"), entry("vanilla_chest", "1", "6"), entry("monolith"), entry("vanilla_horse", "saddled"));
        assertEquals(List.of("vanilla_chest", "vanilla_horse"), TwinSheetLayout.shots(entries, false).stream().map(TwinSheetLayout.Shot::label).toList());
        assertEquals(List.of("vanilla_chest", "vanilla_chest 1", "vanilla_chest 6", "vanilla_horse", "vanilla_horse saddled"),
                TwinSheetLayout.shots(entries, true).stream().map(TwinSheetLayout.Shot::label).toList(), "with states, each after its plain picture");
    }

    @Test
    void theRealListHasEveryTwinAndNoneOfOurOwn() {
        List<TwinSheetLayout.Shot> plain = TwinSheetLayout.shots(DebugScreens.ENTRIES, false);
        assertFalse(plain.isEmpty());
        assertTrue(plain.stream().allMatch(shot -> shot.label().startsWith("vanilla_")), "ours stay off");
        assertEquals(DebugScreens.ENTRIES.stream().filter(e -> e.name().startsWith("vanilla_")).count(), plain.size());
        int states = DebugScreens.ENTRIES.stream().filter(e -> e.name().startsWith("vanilla_")).mapToInt(e -> e.states().size()).sum();
        assertEquals(plain.size() + states, TwinSheetLayout.shots(DebugScreens.ENTRIES, true).size());
    }

    @Test
    void aShotMakesItsStateWhenItHasOne() {
        DebugScreens.Entry chest = entry("vanilla_chest", "6");
        assertTrue(new TwinSheetLayout.Shot(chest, null).maker() == chest.make());
        assertTrue(new TwinSheetLayout.Shot(chest, chest.states().get(0)).maker() == chest.states().get(0).make());
    }

    @Test
    void theCropHoldsThePanelItsMarginAndTheLabelStrip() {
        // The 176 x 166 image at GUI 232, 97 of a 640 x 360 GUI (scale 2): the margin 6 and the 12 strip over it.
        assertEquals(new TwinSheetLayout.Rect((232 - 6) * 2, (97 - 6 - 12) * 2, (176 + 12) * 2, (166 + 6 + 6 + 12) * 2), TwinSheetLayout.crop(232, 97, 176, 166, 2, 1280, 720));
        // At scale 3 (a 427 x 240 GUI) from 125, 37.
        assertEquals(new TwinSheetLayout.Rect(357, 57, 564, 570), TwinSheetLayout.crop(125, 37, 176, 166, 3, 1280, 720));
    }

    @Test
    void theCropIsCutToTheWindow() {
        TwinSheetLayout.Rect wide = TwinSheetLayout.crop(2, 3, 276, 250, 3, 640, 480);
        assertEquals(0, wide.x());
        assertEquals(0, wide.y());
        assertEquals(640, wide.x() + wide.w());
        assertEquals(480, wide.y() + wide.h());
    }

    private static TwinSheetLayout.Rect size(int w, int h) {
        return new TwinSheetLayout.Rect(0, 0, w, h);
    }

    @Test
    void aBookHasABoxInTheMiddleOfTheWindow() {
        // A 640 x 360 GUI at scale 2: 220 GUI px wide from 210, the margin 6 each side, from the window's top to its bottom.
        assertEquals(new TwinSheetLayout.Rect(408, 0, 464, 720), TwinSheetLayout.fallbackBox(640, 360, 2, 1280, 720));
        TwinSheetLayout.Rect small = TwinSheetLayout.fallbackBox(100, 80, 3, 300, 240);
        assertTrue(small.x() >= 0 && small.x() + small.w() <= 300 && small.y() + small.h() <= 240, "cut to a small window");
    }

    @Test
    void theRowIsAsWideAsASixteenByNineSheetNeeds() {
        List<TwinSheetLayout.Rect> square = java.util.Collections.nCopies(36, size(400, 400));
        int width = TwinSheetLayout.rowWidth(square);
        TwinSheetLayout.Sheet sheet = TwinSheetLayout.place(square, width);
        double ratio = (double) sheet.width() / sheet.height();
        assertTrue(ratio > 1.0 && ratio < 2.2, "36 square panels make a sheet " + sheet.width() + " x " + sheet.height());
        assertEquals(size(500, 100).w() + 2 * TwinSheetLayout.GAP, TwinSheetLayout.rowWidth(List.of(size(500, 100))), "never narrower than the widest panel and its gaps");
    }

    @Test
    void placeFillsARowThenStartsTheNextWithNoPanelsTouching() {
        List<TwinSheetLayout.Rect> sizes = List.of(size(100, 50), size(300, 80), size(120, 200), size(90, 60), size(10, 10));
        int gap = TwinSheetLayout.GAP;
        TwinSheetLayout.Sheet sheet = TwinSheetLayout.place(sizes, 450);
        // 100 + 300 fit in 450 (6 + 100 + 6 + 300 + 6 = 418); the 120 would end at 544 and starts a row, 90 and 10 follow it.
        assertEquals(List.of(new TwinSheetLayout.Placed(gap, gap), new TwinSheetLayout.Placed(gap + 100 + gap, gap),
                new TwinSheetLayout.Placed(gap, gap + 80 + gap), new TwinSheetLayout.Placed(gap + 120 + gap, gap + 80 + gap),
                new TwinSheetLayout.Placed(gap + 120 + gap + 90 + gap, gap + 80 + gap)), sheet.places());
        assertEquals(gap + 100 + gap + 300 + gap, sheet.width(), "the widest row");
        assertEquals(gap + 80 + gap + 200 + gap, sheet.height(), "each row as tall as its tallest");
        for (int i = 0; i < sizes.size(); i++) {
            for (int j = i + 1; j < sizes.size(); j++) {
                TwinSheetLayout.Placed a = sheet.places().get(i);
                TwinSheetLayout.Placed b = sheet.places().get(j);
                boolean apart = a.x() + sizes.get(i).w() <= b.x() || b.x() + sizes.get(j).w() <= a.x()
                        || a.y() + sizes.get(i).h() <= b.y() || b.y() + sizes.get(j).h() <= a.y();
                assertTrue(apart, "panels " + i + " and " + j + " overlap");
            }
        }
    }

    @Test
    void aPanelWiderThanTheRowStandsAloneAndNothingIsStillASheet() {
        TwinSheetLayout.Sheet wide = TwinSheetLayout.place(List.of(size(500, 40), size(30, 30)), 100);
        assertEquals(TwinSheetLayout.GAP, wide.places().get(0).x());
        assertEquals(TwinSheetLayout.GAP, wide.places().get(1).x(), "the next panel starts its own row");
        assertTrue(wide.places().get(1).y() >= wide.places().get(0).y() + 40);
        TwinSheetLayout.Sheet none = TwinSheetLayout.place(List.of(), 100);
        assertTrue(none.places().isEmpty() && none.width() > 0 && none.height() > 0, "no panels is still a sheet");
    }

    @Test
    void theFileNameIsCutToSafeCharacters() {
        assertEquals("twin-sheet", TwinSheetLayout.fileName(null));
        assertEquals("twin-sheet", TwinSheetLayout.fileName(""));
        assertEquals("twin-sheet", TwinSheetLayout.fileName("../.."));
        assertEquals("twin-sheet-my_run-2", TwinSheetLayout.fileName("My_Run-2"));
        assertEquals("twin-sheet-abc", TwinSheetLayout.fileName("a/b\\c"));
    }
}
