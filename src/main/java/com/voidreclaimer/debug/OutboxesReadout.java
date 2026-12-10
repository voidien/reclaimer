package com.voidreclaimer.debug;

import com.voidreclaimer.link.Outboxes;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /void_reclaimer link outboxes <player>} (the owner's yes to idea i030): each crash-safe copy of a shell the player's link
 * state still holds ({@code link/Outboxes}), with what decides its fate: its epoch, whether it has been through a save of its level
 * (the second save ends it), whether the server has finished its one look this session, whether its chunk's entities are read, and
 * whether the shell is in the world, at which epoch, and how the last old copy seen going moved, which a wreck rebuilt for it takes (idea
 * n1202e-outbox-drift-readout), so a crash recovery choosing drifting or still can be read without a restart test.
 */
public final class OutboxesReadout {
    private OutboxesReadout() {}

    public static List<String> lines(List<Outboxes.Row> rows) {
        if (rows.isEmpty()) {
            return List.of("No outboxes: every shell put back has been through two saves, or none was");
        }
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + (rows.size() == 1 ? " outbox" : " outboxes"));
        for (Outboxes.Row row : rows) {
            lines.add("  " + row.shell().toString().substring(0, 8) + " epoch " + row.epoch() + (row.made() ? ", a wreck" : "") + ", "
                    + (row.saved() ? "saved once" : "not saved yet") + ", " + (row.settled() ? "looked at" : "not looked at yet") + ", chunk entities "
                    + (row.entitiesLoaded() ? "loaded" : "not loaded") + ", " + shell(row) + ", at " + Math.round(row.at().x) + " "
                    + Math.round(row.at().y) + " " + Math.round(row.at().z) + " in " + row.dimension() + oldDrift(row));
        }
        return lines;
    }

    /** How the last old copy seen going moved, or nothing when none is remembered. */
    private static String oldDrift(Outboxes.Row row) {
        if (row.oldDrift() == null) {
            return "";
        }
        if (row.oldDrift().lengthSqr() == 0) {
            return "; the old copy went still";
        }
        return String.format(java.util.Locale.ROOT, "; the old copy went drifting %.4f %.4f %.4f blocks a tick", row.oldDrift().x, row.oldDrift().y,
                row.oldDrift().z);
    }

    private static String shell(Outboxes.Row row) {
        if (row.shellEpoch() < 0) {
            return "shell not in the loaded world";
        }
        return row.shellEpoch() >= row.epoch() ? "shell there at epoch " + row.shellEpoch()
                : "an older copy there at epoch " + row.shellEpoch();
    }
}
