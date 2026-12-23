package com.voidreclaimer.debug;

import com.voidreclaimer.earth.PortalLedger;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * {@code /void_reclaimer debug portal loads} (the owner's Build it on n1222k-idea-portal-loads-readout): each loose thing with no owner that crossed the
 * Atmospheric Portal aboard a ship and is still written down ({@code earth/PortalLoads}), what it is, where it went and where it was last noted, and
 * which level's save it waits for before the list lets it go. Reads only: it loads nothing and makes no list.
 */
public final class PortalLoadsReadout {
    private PortalLoadsReadout() {}

    public static List<String> lines(List<PortalLedger.Entry> entries) {
        if (entries.isEmpty()) {
            return List.of("Nothing is written down: whatever crossed the portal aboard a ship has been through two saves of both levels, or nothing did");
        }
        List<String> lines = new ArrayList<>();
        List<PortalLedger.Entry> numbers = entries.stream().filter(PortalLoadsReadout::numberOnly).toList();
        lines.add((entries.size() - numbers.size()) + " crossed and written down, " + numbers.size() + " kept as a number only");
        for (PortalLedger.Entry entry : entries) {
            lines.add("  " + entry.id() + " crossing " + entry.number() + ": " + state(entry));
        }
        return lines;
    }

    /** A row from before the last start whose thing is accounted for: it goes on only to drop old copies, and waits for no save. */
    private static boolean numberOnly(PortalLedger.Entry entry) {
        return entry.old() && entry.tag() == null;
    }

    private static String state(PortalLedger.Entry entry) {
        if (numberOnly(entry)) {
            return "a number only, from before the last start: it waits for no save and stays, to drop any old copy a chunk still holds";
        }
        String went = entry.tag() == null ? "ended since (picked up, killed or gone on)" : what(entry.tag()) + String.format(java.util.Locale.ROOT, ", last noted at %d %d %d",
                Math.round(entry.at().x), Math.round(entry.at().y), Math.round(entry.at().z));
        String seen = entry.settled() ? "" : ", not found again yet (made " + entry.tries() + " times)";
        return went + seen + ", from " + entry.from() + " to " + entry.to() + "; " + waits(entry);
    }

    private static String what(CompoundTag tag) {
        String type = tag.getString("id");
        CompoundTag item = tag.getCompound("Item");
        return item.isEmpty() ? type : type + " (" + Math.max(1, item.getInt("count")) + " " + item.getString("id") + ")";
    }

    /** Which level's save it waits for; one not yet found again has the far level's saves counted only from when it is. */
    private static String waits(PortalLedger.Entry entry) {
        List<String> saves = new ArrayList<>();
        if (entry.fromSaves() > 0) {
            saves.add(saves(entry.fromSaves()) + " of " + entry.from());
        }
        if (entry.toSaves() > 0) {
            saves.add(saves(entry.toSaves()) + " of " + entry.to() + (entry.settled() ? "" : " once it is found"));
        }
        return saves.isEmpty() ? "waits for no save" : "waits for " + String.join(" and ", saves);
    }

    private static String saves(int count) {
        return count + (count == 1 ? " more save" : " more saves");
    }
}
