package com.voidreclaimer.debug;

import com.voidreclaimer.body.OnlineSystems;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code /void_reclaimer systems list} (the owner's yes to idea i003): a player's log of systems that came online, first time ever
 * ({@link OnlineSystems}), in the order they came, as the Codex's Journal reads it. One line for each, with its kind and id, so an id
 * nothing has any more shows as plainly as the rest.
 */
public final class SystemsReadout {
    private SystemsReadout() {}

    public static List<String> lines(OnlineSystems log) {
        if (log.online().isEmpty()) {
            return List.of("No systems logged: the next look logs the body's frame and sensors");
        }
        List<String> lines = new ArrayList<>();
        lines.add(log.online().size() + (log.online().size() == 1 ? " system" : " systems") + " logged, oldest first");
        for (OnlineSystems.Entry entry : log.online()) {
            lines.add("  " + entry.kind().getSerializedName() + " " + entry.id()
                    + (entry.time() == OnlineSystems.Entry.UNKNOWN ? ", time not saved" : ", at game time " + entry.time()));
        }
        return lines;
    }
}
