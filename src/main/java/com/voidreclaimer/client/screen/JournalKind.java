package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The Journal's kinds of entry (the UI redo, plan step 3; docs/design/ui.md, "Codex"): the milestones' logs, the hints seen and the
 * systems that came online. The wide panel's list shows one kind at a time, chosen by a chip that carries its count, so its rows need no
 * "Hint:" or "Online:" before them; the narrow panel keeps the one list of all three, as it always was. A final class with three
 * constants rather than an enum: it is the Journal's own sorting, not a set anything outside the screen extends.
 */
public final class JournalKind {
    public static final JournalKind LOGS = new JournalKind(0, "replicator.void_reclaimer.journal.logs", "replicator.void_reclaimer.no_logs");
    public static final JournalKind HINTS = new JournalKind(1, "replicator.void_reclaimer.journal.hints", "replicator.void_reclaimer.journal.no_hints");
    public static final JournalKind SYSTEMS = new JournalKind(2, "replicator.void_reclaimer.journal.systems", "replicator.void_reclaimer.journal.no_systems");
    /** The three, in their chips' order. */
    public static final List<JournalKind> ALL = List.of(LOGS, HINTS, SYSTEMS);

    /** Its place in {@link #ALL}. */
    public final int index;
    /** Its chip's label, with its count as {@code %s}. */
    public final String chip;
    /** The line shown when none of it has come yet. */
    public final String empty;

    private JournalKind(int index, String chip, String empty) {
        this.index = index;
        this.chip = chip;
        this.empty = empty;
    }

    /** The rows the list shows: those of {@code kind} in their order in the wide panel, every row in the narrow one. */
    public static <T> List<T> shown(List<T> rows, Function<T, JournalKind> kindOf, JournalKind kind, boolean wide) {
        if (!wide) {
            return rows;
        }
        List<T> shown = new ArrayList<>();
        for (T row : rows) {
            if (kindOf.apply(row) == kind) {
                shown.add(row);
            }
        }
        return shown;
    }

    /** How many of {@code rows} are of {@code kind}: the count on its chip. */
    public static <T> int count(List<T> rows, Function<T, JournalKind> kindOf, JournalKind kind) {
        int count = 0;
        for (T row : rows) {
            if (kindOf.apply(row) == kind) {
                count++;
            }
        }
        return count;
    }

    /** The kind the Journal opens on: {@code chosen} if the player picked it or it has entries, else the first kind that has any. */
    public static <T> JournalKind opening(List<T> rows, Function<T, JournalKind> kindOf, JournalKind chosen, boolean picked) {
        if (picked || count(rows, kindOf, chosen) > 0) {
            return chosen;
        }
        for (JournalKind kind : ALL) {
            if (count(rows, kindOf, kind) > 0) {
                return kind;
            }
        }
        return chosen;
    }
}
