package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.monolith.MonolithMenu;
import com.voidreclaimer.relic.Archives;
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
}
