package com.voidreclaimer.debug;

import com.voidreclaimer.body.BodyData;
import java.util.List;
import net.minecraft.nbt.Tag;

/**
 * How much saved data a player keeps that can't be read, for {@code /void_reclaimer body get} and {@code replicator unread}: entries from
 * a mod that is gone are kept as saved rather than dropped, so nothing shows in the game. A count above zero points at a missing addon.
 */
public final class UnreadReadout {
    private UnreadReadout() {}

    /** A body's line: the sections, modules and handed-back items it keeps unread. */
    public static String body(BodyData.Unread unread) {
        int sections = unread.sections().size();
        int modules = unread.modules().size();
        int pending = unread.pending().size();
        if (sections + modules + pending == 0) {
            return "Unread parts kept: none";
        }
        return "Unread parts kept: " + (sections + modules + pending) + " (" + count(sections, "section") + ", " + count(modules, "module")
                + ", " + count(pending, "item") + " to hand back); a missing addon?";
    }

    /** A Replicator's line: the queued jobs and the output items it keeps unread. */
    public static String replicator(List<Tag> jobs, List<Tag> items) {
        if (jobs.isEmpty() && items.isEmpty()) {
            return "Unread Replicator data kept: none";
        }
        return "Unread Replicator data kept: " + count(jobs.size(), "job") + ", " + count(items.size(), "output item") + "; a missing addon?";
    }

    private static String count(int count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }
}
