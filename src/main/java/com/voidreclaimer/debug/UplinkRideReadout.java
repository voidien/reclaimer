package com.voidreclaimer.debug;

import com.voidreclaimer.link.AboardFacing;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;

/**
 * What {@code link status} says of a main body left through its own Uplink (the owner's idea n1119n-link-status-aboard): the vessel it
 * rides, by the first eight characters of its id as {@code debug ghosts} names one, its spot in the vessel's own blocks, and where that
 * spot is now, read as {@link BodyUplink}'s ride reads it. Otherwise only the player file holds which vessel it is. A second line names the
 * facing kept on the vessel (the owner's idea n1128o-link-status-facing), for checking by hand that the body turns with the ship.
 */
public final class UplinkRideReadout {
    private UplinkRideReadout() {}

    /**
     * The lines for {@code player}'s link: none when the link isn't through the body's own Uplink (a shell's seat, or no link), one for a
     * body left on no vessel, and for one left on a vessel the ride and then the facing kept on it.
     */
    public static List<String> lines(ServerPlayer player) {
        LinkState.Link link = Links.state(player).link().orElse(null);
        if (link == null || link.seat().filter(player.getUUID()::equals).isEmpty()) {
            return List.of();
        }
        if (link.aboard().isEmpty()) {
            return List.of(line(null, null, link.from().position(), null, false));
        }
        LinkState.Aboard aboard = link.aboard().get();
        ServerLevel level = player.server.getLevel(link.from().dimension());
        SubLevel ship = level == null ? null : Holds.ship(level, aboard.ship());
        Vec3 now = ship == null ? null : ship.logicalPose().transformPosition(aboard.local());
        return List.of(line(aboard.ship(), aboard.local(), link.from().position(), now, now != null && BodyUplink.inPull(level, now)),
                facing(aboard.facing().orElse(null), ship == null ? null : ship.logicalPose().orientation()));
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

    /**
     * The facing line: {@code facing} the way the body looked as a unit vector in the vessel's own frame, null when the link keeps none
     * (a body left before facings were kept, 2026-11-28, or one whose facing couldn't be read, which costs only the facing); {@code turned}
     * the vessel's orientation now, null when it isn't loaded. The yaw and pitch are the game's, as {@link AboardFacing#world} gives them.
     */
    static String facing(@Nullable Vec3 facing, @Nullable Quaterniondc turned) {
        if (facing == null) {
            return "No facing kept on the vessel: the body keeps the facing it had in the world when it was left.";
        }
        float[] own = AboardFacing.world(new Quaterniond(), facing.x, facing.y, facing.z, 0f);
        String kept = String.format(Locale.ROOT, "Facing kept on the vessel: %.2f %.2f %.2f in its own frame (yaw %.1f, pitch %.1f in it)",
                plain(facing.x), plain(facing.y), plain(facing.z), degrees(own[0]), degrees(own[1]));
        if (turned == null) {
            return kept + "; the vessel isn't loaded, so the body keeps the facing it was last carried with.";
        }
        float[] now = AboardFacing.world(turned, facing.x, facing.y, facing.z, own[0]);
        return kept + String.format(Locale.ROOT, ", on the vessel as it lies now yaw %.1f, pitch %.1f in the world.", degrees(now[0]), degrees(now[1]));
    }

    /** {@code angle} with a hair below zero made plain, so a look along an axis reads 0.0, not -0.0. */
    private static float degrees(float angle) {
        return Math.abs(angle) < 0.05f ? 0f : angle;
    }

    /** {@code part} of a facing with a hair below zero made plain, so it reads 0.00, not -0.00. */
    private static double plain(double part) {
        return Math.abs(part) < 0.005 ? 0.0 : part;
    }

    private static String xyz(Vec3 at) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", at.x, at.y, at.z);
    }
}
