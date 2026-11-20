package com.voidreclaimer.debug;

import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.GravitySync;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug gravsync}: what the server last sent each player about gravity fields (the owner's idea n1119f-debug-gravsync): on which
 * tick, how often, and the fields and far vessel places in it, as {@code space/GravitySync} keeps them. {@code /vrphoto fields} is the
 * client's side of the same list.
 */
public final class GravSyncReadout {
    private GravSyncReadout() {}

    /** The readout for {@code player}: a first line, then one line a field and one a far vessel. */
    public static List<String> lines(ServerPlayer player) {
        return lines(player.getScoreboardName(), GravitySync.told(player.getUUID()), player.server.getTickCount());
    }

    /** The readout for a player named {@code name} who was last sent {@code told}, at server tick {@code now}. */
    public static List<String> lines(String name, Optional<GravitySync.Told> told, long now) {
        List<String> lines = new ArrayList<>();
        if (told.isEmpty()) {
            lines.add("Nothing sent to " + name + " about gravity fields since they came (one list goes at their first tick, then one on each change).");
            return lines;
        }
        GravitySync.Told last = told.get();
        lines.add(header(name, last.dimension().location().toString(), last.fields().size(), last.far().size(), last.tick(), last.firstTick(), last.sends(), now));
        last.fields().forEach(sent -> lines.add("  " + field(sent)));
        last.far().values().forEach(far -> lines.add("  " + far(far)));
        return lines;
    }

    /**
     * The first line: what the last list held, on which tick it went and how long ago, and how many lists went since the first, with the
     * mean ticks between them once there are two.
     */
    static String header(String name, String dimension, int fields, int far, long tick, long firstTick, int sends, long now) {
        String often = sends > 1 ? String.format(Locale.ROOT, ", one every %.1f ticks", (tick - firstTick) / (double) (sends - 1)) : "";
        return String.format(Locale.ROOT, "Last sent to %s on tick %d (%d ticks ago), in %s: %s, %s. %s since tick %d%s.", name, tick, now - tick,
                dimension, count(fields, "field"), count(far, "far vessel place"), count(sends, "list"), firstTick, often);
    }

    /** One field as sent: its kind, where its source is in its vessel's own blocks (or the world's), the way it faces, reach and pull. */
    static String field(GravitySync.Sent sent) {
        String where = sent.ship().map(id -> "on vessel " + id.toString().substring(0, 8) + " at " + place(sent.localCentre()) + " in its own blocks")
                .orElse("in the world at " + place(sent.localCentre()));
        String shape = sent.box().map(box -> String.format(Locale.ROOT, ", a box %.1f x %.1f x %.1f", box.x, box.y, box.z))
                .orElse(String.format(Locale.ROOT, ", reach %.1f", sent.radius()));
        return String.format(Locale.ROOT, "%s field %s, facing %s%s, pull %.3f", sent.mode() == GravityMode.POINT ? "Point" : "Plane", where,
                sent.facing().getName(), shape, sent.strength());
    }

    /** One far vessel's place as sent, for a game that may not have the vessel. */
    static String far(GravitySync.Far far) {
        return "Far vessel " + far.ship().toString().substring(0, 8) + " sent at " + place(far.position());
    }

    private static String count(int n, String what) {
        return n + " " + what + (n == 1 ? "" : "s");
    }

    private static String place(Vec3 at) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", at.x, at.y, at.z);
    }
}
