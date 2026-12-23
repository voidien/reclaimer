package com.voidreclaimer.debug;

import com.voidreclaimer.station.BayCopies;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /void_reclaimer debug bay diff [ship]} (the owner's Build it on n1218k-idea-bay-diff): read only, what a Repair Bay's hold would
 * make of a vessel's copy now ({@link BayCopies#diff}), so a split ship or a docked station shows at a glance what the copy marks, with no
 * ghost left.
 */
public final class BayDiffReadout {
    private BayDiffReadout() {}

    /** The lines for a vessel called {@code name} whose copy reads as {@code diff}. */
    public static List<String> lines(String name, BayCopies.Diff diff) {
        List<String> lines = new ArrayList<>();
        lines.add("Copy of " + name + ": " + diff.copied() + " blocks" + (diff.owed() ? ", ghosts owed from the last hold" : "") + "; now "
                + diff.held() + " held, " + diff.ghosts() + " ghosts already, " + diff.empty() + " empty, " + diff.unloaded() + " not loaded, "
                + diff.notIts() + " no longer its own, " + diff.unreadable() + " of a mod that is gone, "
                + diff.moving() + " on a moving contraption");
        if (diff.split()) {
            lines.add("  A hold marks nothing: the vessel holds fewer of the copied blocks (" + diff.held() + ") than it lacks (" + diff.empty()
                    + "), so it may be a piece that kept the id in a split.");
        } else if (diff.empty() == 0) {
            lines.add("  A hold marks nothing: no copied place is empty.");
        } else {
            lines.add("  A hold would leave " + diff.marked() + " ghost" + (diff.marked() == 1 ? "" : "s") + "; " + diff.overRoom()
                    + " over the room (" + Math.max(diff.room(), 0) + " left, blockWear.mostGhosts), owed to the next hold; " + diff.unreached()
                    + " unreached (no block of the vessel near), never marked.");
        }
        lines.add("  Nothing was marked, saved or loaded.");
        return lines;
    }
}
