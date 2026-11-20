package com.voidreclaimer.debug;

import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What {@code link status} says of a main body left through its own Uplink (the owner's idea n1119n-link-status-aboard): the vessel it
 * rides, by the first eight characters of its id as {@code debug ghosts} names one, its spot in the vessel's own blocks, and where that
 * spot is now, read as {@link BodyUplink}'s ride reads it. Otherwise only the player file holds which vessel it is.
 */
public final class UplinkRideReadout {
    private UplinkRideReadout() {}

    /** The line for {@code player}'s link, or none when the link isn't through the body's own Uplink (a shell's seat, or no link). */
    public static Optional<String> line(ServerPlayer player) {
        LinkState.Link link = Links.state(player).link().orElse(null);
        if (link == null || link.seat().filter(player.getUUID()::equals).isEmpty()) {
            return Optional.empty();
        }
        if (link.aboard().isEmpty()) {
            return Optional.of(line(null, null, link.from().position(), null, false));
        }
        LinkState.Aboard aboard = link.aboard().get();
        ServerLevel level = player.server.getLevel(link.from().dimension());
        SubLevel ship = level == null ? null : Holds.ship(level, aboard.ship());
        Vec3 now = ship == null ? null : ship.logicalPose().transformPosition(aboard.local());
        return Optional.of(line(aboard.ship(), aboard.local(), link.from().position(), now, now != null && BodyUplink.inPull(level, now)));
    }

    /**
     * The line itself: {@code ship} null for a body left on no vessel; {@code now} where its spot on the vessel is, null when the vessel
     * isn't loaded (it doesn't move then, and the body waits where it was last carried, {@code left}); {@code inPull} when that spot is in
     * a black hole's pull, where the body waits at its last spot outside.
     */
    static String line(@Nullable UUID ship, @Nullable Vec3 local, Vec3 left, @Nullable Vec3 now, boolean inPull) {
        if (ship == null || local == null) {
            return "Left through its own Uplink on no vessel, at " + xyz(left) + ": it stays there.";
        }
        String rides = "Rides vessel " + ship.toString().substring(0, 8) + ", left through its own Uplink at " + xyz(local) + " in the vessel's own blocks";
        if (now == null) {
            return rides + "; the vessel isn't loaded, so the body waits where it was last carried, at " + xyz(left) + ".";
        }
        if (inPull) {
            return rides + ", now at " + xyz(now) + ", in a black hole's pull: the body waits at its last spot outside, at " + xyz(left) + ".";
        }
        return rides + ", now at " + xyz(now) + ".";
    }

    private static String xyz(Vec3 at) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", at.x, at.y, at.z);
    }
}
