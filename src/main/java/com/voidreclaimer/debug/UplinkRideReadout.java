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
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * What {@code link status} says of a main body left through its own Uplink (the owner's idea n1119n-link-status-aboard): the vessel it
 * rides, by the first eight characters of its id as {@code debug ghosts} names one, its spot in the vessel's own blocks, and where that
 * spot is now, read as {@link BodyUplink}'s ride reads it. Otherwise only the player file holds which vessel it is. A second line names the
 * facing kept on the vessel (the owner's idea n1128o-link-status-facing), for checking by hand that the body turns with the ship, and a
 * third what a wake now would do with it (n1201d-link-status-wake): the vessel's tilt, whether the body is on its spot, and whether it
 * stays upright, is stood on the deck or is set down, by the wake's own rule ({@link BodyUplink#wokeOnSpot}).
 */
public final class UplinkRideReadout {
    private UplinkRideReadout() {}

    /**
     * The lines for {@code player}'s link: none when the link isn't through the body's own Uplink (a shell's seat, or no link), one for a
     * body left on no vessel, and for one left on a vessel the ride, the facing kept on it and what a wake now would do.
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
        boolean inPull = now != null && BodyUplink.inPull(level, now);
        return List.of(line(aboard.ship(), aboard.local(), link.from().position(), now, inPull),
                facing(aboard.facing().orElse(null), ship == null ? null : ship.logicalPose().orientation()),
                ship == null ? wake(Double.NaN, false, 0.0, false, null, false, 0.0, null) : wakeNow(player, link, ship, level, now, inPull));
    }

    /**
     * What a wake now would do with the body on {@code ship}, read as the wake reads it ({@code BodyUplink.standAboard}), taking it to wake
     * where it was left: on its spot by {@link BodyUplink#wokeOnSpot}, and in the hull or not by {@link Holds#inShip} asked of its mirror,
     * which stands for it there; a set-down's lift by {@link Holds#setDownLift}, the wake's own reckoning; and whether the hold rule keeps it
     * stood on the deck by {@link Holds#keptOnStand}, a dry run of the rule's first pass asked of the mirror (wake-dry-hold). The rule's
     * own checks of the body are read as the woken body's: it may be taken when it walks or has its thrusters switched off (they are not
     * engaged as it wakes), and its Mag Boots are on with its thrusters switched off and legs or a Mag Boots module; its energy is not
     * asked.
     */
    private static String wakeNow(ServerPlayer player, LinkState.Link link, SubLevel ship, ServerLevel level, Vec3 now, boolean inPull) {
        Vec3 from = link.from().position();
        double trail = BodyUplink.trail(level, ship.getUniqueId(), now);
        boolean onSpot = BodyUplink.wokeOnSpot(from, from, now, trail, inPull);
        LivingEntity mirror = BodyUplink.mirror(player.getUUID());
        Boolean inHull = onSpot && mirror != null ? Holds.inShip(mirror, ship) : null;
        boolean ruleOn = com.voidreclaimer.Config.HOLD_BODIES.get() && com.voidreclaimer.space.ModDimensions.isDeepSpace(level);
        double lift = Boolean.TRUE.equals(inHull) ? Holds.setDownLift(mirror, ship.logicalPose(), Direction.UP) : 0.0;
        String keptBy = null;
        if (Boolean.TRUE.equals(inHull) && ruleOn) {
            boolean walks = com.voidreclaimer.body.Bodies.walks(mirror);
            boolean off = player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS).thrustersOff();
            boolean booted = off && (walks || com.voidreclaimer.flight.BootModules.of(mirror) != null);
            keptBy = Holds.keptOnStand(mirror, ship, Direction.UP, walks || off, booted);
        }
        return wake(tilt(ship.logicalPose().orientation()), onSpot, now.distanceTo(from), inPull, inHull, ruleOn, lift, keptBy);
    }

    /** How far, in degrees, a vessel turned by {@code orientation} has its own up from the world's: 0 level, 180 turned over. */
    static double tilt(Quaterniondc orientation) {
        Vector3d up = orientation.transform(new Vector3d(0.0, 1.0, 0.0));
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, up.y / up.length()))));
    }

    /**
     * The wake line: {@code tilt} the vessel's tilt in degrees, NaN when it isn't loaded; {@code onSpot} whether a body woken where it was
     * left would be on its spot ({@link BodyUplink#wokeOnSpot}), {@code off} how far that place is from the spot and {@code inPull} whether
     * the spot is in a black hole's pull; {@code inHull} whether its box standing upright would be in the hull, null where its mirror isn't
     * here to ask; {@code ruleOn} whether the hold rule works here at all ({@code gravity.holdBodies}, deep space); {@code lift} how far a
     * set-down would move it, 0 for no move, NaN where it can't be cleared; {@code keptBy} what keeps it held once stood on the deck ("a
     * field", "its Mag Boots", "the vessel's spin"), null where the rule would keep it by nothing and it is set down.
     */
    static String wake(double tilt, boolean onSpot, double off, boolean inPull, @Nullable Boolean inHull, boolean ruleOn, double lift, @Nullable String keptBy) {
        if (Double.isNaN(tilt)) {
            return "A wake now: the vessel isn't loaded, so the body waits as it wakes and is stood on the deck once the vessel is, if it has not moved.";
        }
        String head = String.format(Locale.ROOT, "A wake now (vessel tilted %.1f degrees): ", tilt < 0.05 ? 0.0 : tilt);
        if (inPull) {
            return head + "its spot is in a black hole's pull, so the body is left as it wakes, away from the spot.";
        }
        if (!onSpot) {
            return head + String.format(Locale.ROOT, "its spot is %.2f blocks from where its link was, past a tick's travel,"
                    + " so the body is left as it wakes.", off);
        }
        if (inHull == null) {
            return head + "on its spot, but its mirror isn't loaded, so whether it would stand in the hull can't be read.";
        }
        if (!inHull) {
            return head + "on its spot and clear of the hull, so it stays upright, taking the vessel's speed there (the hold rule may take it a tick later).";
        }
        String down = Double.isNaN(lift) ? "can't be set down clear, so it stays where it is"
                : lift <= 0.0 ? "is set down where it is, needing no move"
                : String.format(Locale.ROOT, "is set down %.2f blocks clear along the deck's up", lift);
        if (!ruleOn) {
            return head + "on its spot with the hull in its upright box, and the hold rule is off here, so it " + down + ".";
        }
        if (keptBy != null) {
            return head + "on its spot with the hull in its upright box, so it is stood on the deck and held there by " + keptBy + ".";
        }
        return head + "on its spot with the hull in its upright box, so it is stood on the deck, but no field, Mag Boots or spin would keep"
                + " it there, so it " + down + ".";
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
