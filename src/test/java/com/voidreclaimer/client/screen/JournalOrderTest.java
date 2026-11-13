package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The Journal's hint and "Online" rows as one timeline (docs/design/ui.md, "Systems online"). */
class JournalOrderTest {
    private record Row(String name, long time) {}

    private static List<String> names(Row... rows) {
        return JournalOrder.byTime(List.of(rows), Row::time).stream().map(Row::name).toList();
    }

    @Test
    void hintsAndSystemsReadAsOneTimeline() {
        assertEquals(List.of("hint flight", "online drone", "hint dust", "online sensor"),
                names(new Row("hint flight", 100), new Row("hint dust", 900), new Row("online drone", 400), new Row("online sensor", 2000)));
    }

    @Test
    void rowsFromBeforeTimesWereSavedComeFirstInTheirOldOrder() {
        assertEquals(List.of("old hint a", "old hint b", "old online", "hint new", "online new"),
                names(new Row("old hint a", 0), new Row("old hint b", 0), new Row("hint new", 500), new Row("old online", 0), new Row("online new", 700)));
        assertEquals(List.of("a", "b"), names(new Row("a", -5), new Row("b", 0)), "a negative time is unknown too");
    }

    @Test
    void rowsOfOneTimeKeepTheOrderGiven() {
        assertEquals(List.of("hint", "online"), names(new Row("hint", 300), new Row("online", 300)));
        assertEquals(List.of(), names());
    }
}
