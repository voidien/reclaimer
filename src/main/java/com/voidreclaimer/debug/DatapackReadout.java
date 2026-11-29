package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /void_reclaimer debug datapack}: read-only, the check a server runs as it starts ({@link com.voidreclaimer.registry.DatapackChecks}) run again now and
 * said in chat, so a datapack maker sees the ids that name nothing after a {@code /reload} without restarting (an idea from the
 * start-up check's own PR, built under the standing yes for read-only debug aids). A {@code /reload} reloads the recipes and loot
 * tables; the other data (milestones, chassis, hints, the Codex, relics, space weather) loads with the world, so the lines say which.
 */
public final class DatapackReadout {
    /** What the check reads and when that was loaded, said at the end of the first line. */
    static final String WHAT = "the recipes and loot tables as of the last /reload, the other data as the world loaded";

    private DatapackReadout() {
    }

    /** The lines for {@code problems}, the check's own lines in its order. */
    public static List<String> lines(List<String> problems) {
        List<String> lines = new ArrayList<>();
        if (problems.isEmpty()) {
            lines.add("Every id the loaded data names exists (" + WHAT + ")");
            return lines;
        }
        lines.add((problems.size() == 1 ? "1 id" : problems.size() + " ids") + " in the loaded data name"
                + (problems.size() == 1 ? "s" : "") + " nothing (" + WHAT + "):");
        problems.forEach(problem -> lines.add("  " + problem));
        return lines;
    }
}
