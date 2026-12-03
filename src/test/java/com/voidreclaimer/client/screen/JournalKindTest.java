package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.Test;

class JournalKindTest {
    private record Row(String name, JournalKind kind) {}

    private static final List<Row> ROWS = List.of(new Row("first log", JournalKind.LOGS), new Row("a hint", JournalKind.HINTS),
            new Row("second log", JournalKind.LOGS), new Row("thrusters online", JournalKind.SYSTEMS), new Row("another hint", JournalKind.HINTS));

    @Test
    void theWideListShowsOneKindInItsOrder() {
        assertEquals(List.of(ROWS.get(0), ROWS.get(2)), JournalKind.shown(ROWS, Row::kind, JournalKind.LOGS, true));
        assertEquals(List.of(ROWS.get(1), ROWS.get(4)), JournalKind.shown(ROWS, Row::kind, JournalKind.HINTS, true));
        assertEquals(List.of(ROWS.get(3)), JournalKind.shown(ROWS, Row::kind, JournalKind.SYSTEMS, true));
    }

    @Test
    void theNarrowListShowsEveryRow() {
        for (JournalKind kind : JournalKind.ALL) {
            assertEquals(ROWS, JournalKind.shown(ROWS, Row::kind, kind, false));
        }
    }

    @Test
    void eachChipCountsItsOwnKind() {
        assertEquals(2, JournalKind.count(ROWS, Row::kind, JournalKind.LOGS));
        assertEquals(2, JournalKind.count(ROWS, Row::kind, JournalKind.HINTS));
        assertEquals(1, JournalKind.count(ROWS, Row::kind, JournalKind.SYSTEMS));
        int total = 0;
        for (JournalKind kind : JournalKind.ALL) {
            total += JournalKind.count(ROWS, Row::kind, kind);
        }
        assertEquals(ROWS.size(), total, "the chips' counts add up to the whole Journal");
    }

    @Test
    void anEmptyKindOpensOnTheFirstWithEntriesUnlessThePlayerPickedIt() {
        List<Row> noLogs = List.of(new Row("a hint", JournalKind.HINTS), new Row("thrusters online", JournalKind.SYSTEMS));
        assertSame(JournalKind.HINTS, JournalKind.opening(noLogs, Row::kind, JournalKind.LOGS, false), "a new player's Journal opens on its hints");
        assertSame(JournalKind.LOGS, JournalKind.opening(noLogs, Row::kind, JournalKind.LOGS, true), "a chip the player chose stays chosen");
        assertSame(JournalKind.LOGS, JournalKind.opening(ROWS, Row::kind, JournalKind.LOGS, false));
        assertSame(JournalKind.LOGS, JournalKind.opening(List.of(), Row::kind, JournalKind.LOGS, false), "nothing at all: the logs");
        for (int i = 0; i < JournalKind.ALL.size(); i++) {
            assertEquals(i, JournalKind.ALL.get(i).index);
        }
    }
}
