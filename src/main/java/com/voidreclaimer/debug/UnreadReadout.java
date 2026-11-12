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

    /**
     * A saved item that can't be read, for the debug commands that plant one: its id names no item (its mod gone), or it is a
     * stick with a component that names nothing, which read leniently would come back stripped of it.
     */
    public static net.minecraft.nbt.CompoundTag unreadableItem(boolean component) {
        net.minecraft.nbt.CompoundTag item = new net.minecraft.nbt.CompoundTag();
        item.putString("id", component ? "minecraft:stick" : "gone_mod:item");
        item.putInt("count", 1);
        if (component) {
            net.minecraft.nbt.CompoundTag components = new net.minecraft.nbt.CompoundTag();
            components.putInt("gone_mod:mark", 1);
            item.put("components", components);
        }
        return item;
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
