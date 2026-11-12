package com.voidreclaimer.debug;

import com.voidreclaimer.link.Outboxes;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /void_reclaimer link outboxes <player>} (the owner's yes to idea i030): each crash-safe copy of a shell the player's link
 * state still holds ({@code link/Outboxes}), with what decides its fate: its epoch, whether it has been through a save of its level
 * (the second save ends it), whether the server has finished its one look this session, whether its chunk's entities are read, and
 * whether the shell is in the world, at which epoch.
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
                    + Math.round(row.at().y) + " " + Math.round(row.at().z) + " in " + row.dimension());
        }
        return lines;
    }

    private static String shell(Outboxes.Row row) {
        if (row.shellEpoch() < 0) {
            return "shell not in the loaded world";
        }
        return row.shellEpoch() >= row.epoch() ? "shell there at epoch " + row.shellEpoch()
                : "an older copy there at epoch " + row.shellEpoch();
    }
}
