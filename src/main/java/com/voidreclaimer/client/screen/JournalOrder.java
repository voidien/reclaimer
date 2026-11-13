package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToLongFunction;

/**
 * The order of the Journal's hint and "Online" rows (docs/design/ui.md, "Systems online"; the owner's answer of 2026-11-12): one list by
 * the game time each came at. A row from before times were saved (time 0) comes first, and rows of one time keep the order given, so
 * with the hints given first an old save reads as it always did: hints, then systems. Pure.
 */
public final class JournalOrder {
    private JournalOrder() {}

    public static <T> List<T> byTime(List<T> rows, ToLongFunction<T> time) {
        List<T> out = new ArrayList<>(rows);
        out.sort(Comparator.comparingLong(row -> Math.max(0L, time.applyAsLong(row))));
        return out;
    }
}
