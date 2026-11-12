package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.monolith.MonolithMenu;
import com.voidreclaimer.relic.Archives;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.PagedChestMenu;
import com.voidreclaimer.station.StationAnchorMenu;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DebugScreensTest {
    @Test
    void everyNameIsOneWordSaidOnceWithAWordAboutIt() {
        Set<String> seen = new HashSet<>();
        for (DebugScreens.Entry entry : DebugScreens.ENTRIES) {
            assertTrue(entry.name().matches("[a-z_]+"), entry.name() + " is not one lower-case word, which the command takes");
            assertTrue(seen.add(entry.name()), entry.name() + " is listed twice");
            assertFalse(entry.about().isBlank(), entry.name() + " says nothing about what it shows");
        }
        assertEquals(DebugScreens.ENTRIES.size(), DebugScreens.names().size());
    }

    @Test
    void theShellListShowsEveryStatusAnotherDimensionAndASecondPage() {
        List<ShellRow> rows = DebugScreens.shellRows();
        Set<String> statuses = new HashSet<>();
        for (ShellRow row : rows) {
            statuses.add(row.status());
        }
        assertEquals(Set.of(ShellRow.READY, ShellRow.OUT_OF_RANGE, ShellRow.WRECK, ShellRow.OLD_COPY), statuses, "a new status needs a made-up row");
        assertTrue(rows.stream().anyMatch(row -> !row.sameDimension()), "no shell in another dimension");
        assertTrue(rows.size() > 8, "the picker pages after eight rows: the second page and its Next button need more");
        assertTrue(rows.stream().anyMatch(row -> row.recoverable() && row.distance() >= 100_000), "the widest row is an old copy six digits off: keep one, it is what clipped");
        assertEquals(rows.size(), rows.stream().map(ShellRow::shell).distinct().count(), "two shells share an id");
        assertEquals(rows.size(), rows.stream().map(ShellRow::number).distinct().count(), "two shells share a number");
    }

    @Test
    void theMonolithHasANumberForEveryDataSlotItsMenuHolds() {
        Set<Integer> given = new HashSet<>();
        for (int[] number : DebugScreens.MONOLITH_NUMBERS) {
            assertTrue(given.add(number[0]), "slot " + number[0] + " is set twice");
        }
        Set<Integer> all = new HashSet<>();
        for (int slot = 0; slot < MonolithMenu.DATA; slot++) {
            all.add(slot);
        }
        assertEquals(all, given, "the menu holds a data slot the made-up Monolith does not fill, or one it no longer has");
        for (int[] number : DebugScreens.MONOLITH_NUMBERS) {
            if (number[0] == MonolithMenu.ARCHIVE_STATE) {
                assertTrue(number[1] >= 0 && number[1] < Archives.State.values().length, "the archive state is not one of the states");
            }
        }
    }

    private static Set<Integer> slotsGiven(int[][] numbers, String screen) {
        Set<Integer> given = new HashSet<>();
        for (int[] number : numbers) {
            assertTrue(given.add(number[0]), screen + ": slot " + number[0] + " is set twice");
        }
        return given;
    }

    private static int number(int[][] numbers, int slot) {
        for (int[] number : numbers) {
            if (number[0] == slot) {
                return number[1];
            }
        }
        throw new AssertionError("no number for slot " + slot);
    }

    @Test
    void theStationScreensHaveANumberForEveryDataSlotTheirMenusHold() {
        Set<Integer> core = new HashSet<>();
        for (int slot = 0; slot < PagedChestMenu.PAGED_DATA; slot++) {
            core.add(slot);
        }
        assertEquals(core, slotsGiven(DebugScreens.STATION_CORE_NUMBERS, "Station Core"), "the Core's menu holds a data slot the made-up one does not fill");
        Set<Integer> anchor = new HashSet<>();
        for (int slot = 0; slot < StationAnchorMenu.DATA; slot++) {
            anchor.add(slot);
        }
        assertEquals(anchor, slotsGiven(DebugScreens.STATION_ANCHOR_NUMBERS, "Station Anchor"), "the Anchor's menu holds a data slot the made-up one does not fill");
    }

    @Test
    void theMadeUpChestsShowTheirLastPageWithAClosedSlotOnIt() {
        for (int[][] numbers : new int[][][] {DebugScreens.STATION_CORE_NUMBERS, DebugScreens.STATION_ANCHOR_NUMBERS}) {
            int open = number(numbers, PagedChestMenu.OPEN);
            int pages = number(numbers, PagedChestMenu.PAGES);
            assertEquals(PagedChestMenu.pages(open, 0), pages, "the page count is not what the menu counts for that many slots");
            assertEquals(pages - 1, number(numbers, PagedChestMenu.PAGE), "the picture is meant to show the last page, the widest line");
            assertTrue(pages > 1, "a chest on one page shows no page buttons");
            assertTrue(open % PagedChestMenu.PAGE_SLOTS != 0, "a full last page has no closed slot to show");
        }
        assertEquals(512, number(DebugScreens.STATION_CORE_NUMBERS, PagedChestMenu.OPEN), "the Core's chest grows to 512 slots at most");
        assertEquals(128, number(DebugScreens.STATION_ANCHOR_NUMBERS, PagedChestMenu.OPEN), "the Anchor's chest grows to 128 slots at most");
    }

    @Test
    void theAnchorsHalvesJoinBackToTheNumbersItIsMeantToShow() {
        int[][] numbers = DebugScreens.STATION_ANCHOR_NUMBERS;
        assertEquals(DebugScreens.ANCHOR_RESERVE, StationAnchorMenu.join(number(numbers, StationAnchorMenu.RESERVE_LOW), number(numbers, StationAnchorMenu.RESERVE_HIGH)));
        assertEquals(DebugScreens.ANCHOR_CAPACITY, StationAnchorMenu.join(number(numbers, StationAnchorMenu.CAPACITY_LOW), number(numbers, StationAnchorMenu.CAPACITY_HIGH)));
        assertEquals(DebugScreens.ANCHOR_MAX_BLOCKS, StationAnchorMenu.join(number(numbers, StationAnchorMenu.MAX_LOW), number(numbers, StationAnchorMenu.MAX_HIGH)));
        assertTrue(DebugScreens.ANCHOR_RESERVE > 0 && DebugScreens.ANCHOR_RESERVE < DebugScreens.ANCHOR_CAPACITY, "a holding Anchor has a reserve that is not empty and not full");
        assertTrue(DebugScreens.ANCHOR_CAPACITY >= 100_000_000, "the config lets the capacity reach 100,000,000: that is the line to fit");
        assertEquals(AnchorRules.HOLDING, number(numbers, StationAnchorMenu.STATE), "the picture shows the Anchor holding, which is the state with the most text");
        assertTrue(AnchorRules.secondsLeft(DebugScreens.ANCHOR_RESERVE, DebugScreens.ANCHOR_UPKEEP) >= 0, "a holding Anchor with an upkeep says how long it lasts");
    }
}
