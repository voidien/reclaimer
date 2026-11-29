package com.voidreclaimer.debug;

import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.SeatCharge;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What {@code link status} says of a link made from an Uplink Seat (the idea "A debug readout for a link" in "Ideas for the owner",
 * built under the standing yes for read-only debug aids): whether the link holds the seat as standing or lost and since when, the
 * charge it gives the main body (the rate {@link Links#seatChargePerSecond} gives the real charge), and whether a seat with its id is
 * by the main body. The link keeps the seat's id but not its place, so the place is looked for near the main body, where it was left.
 */
public final class SeatLinkReadout {
    /** How far from the main body, in blocks on each axis, a seat with the link's id is looked for. */
    static final int NEAR = 3;

    private SeatLinkReadout() {
    }

    /** The lines for {@code player}'s link, or none when it isn't made from an Uplink Seat (no link, or the body's own Uplink). */
    public static List<String> lines(ServerPlayer player) {
        LinkState.Link link = Links.state(player).link().orElse(null);
        if (link == null || link.seat().isEmpty() || link.seat().get().equals(player.getUUID())) {
            return List.of();
        }
        UUID seat = link.seat().get();
        Vec3 body = link.from().position();
        ServerLevel level = player.server.getLevel(link.from().dimension());
        boolean loaded = level != null && level.isLoaded(BlockPos.containing(body));
        return lines(seat, link.since(), link.seatEnd(), player.server.overworld().getGameTime(), Links.seatChargePerSecond(player.server, link),
                link.shielded(), body, loaded, loaded ? find(level, seat, body) : null);
    }

    /** The seat with id {@code seat} nearest {@code body}, within {@link #NEAR} blocks on each axis, or null. */
    @Nullable
    private static BlockPos find(ServerLevel level, UUID seat, Vec3 body) {
        BlockPos centre = BlockPos.containing(body);
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-NEAR, -NEAR, -NEAR), centre.offset(NEAR, NEAR, NEAR))) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof UplinkSeatBlockEntity found && found.id().equals(seat)
                    && (best == null || pos.distToCenterSqr(body) < best.distToCenterSqr(body))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    /**
     * The lines themselves: {@code since} and {@code seatEnd} as the link holds them (0 while the seat stands; a loss time still to come
     * counts as standing, as {@link SeatCharge#ticks} reads it), {@code now} the overworld's game time, {@code loaded} whether the main
     * body's chunk is, and {@code seatAt} the seat found by it (null when none is, or the chunk isn't loaded).
     */
    static List<String> lines(UUID seat, long since, long seatEnd, long now, double perSecond, boolean shielded, Vec3 body, boolean loaded,
                              @Nullable BlockPos seatAt) {
        List<String> lines = new ArrayList<>();
        long ticks = Math.max(0L, SeatCharge.ticks(since, seatEnd, now));
        String rate = String.format(Locale.ROOT, "%.2f energy a second (%.2f at most, as far as its store holds)", perSecond,
                perSecond * ticks / 20.0);
        String name = "Linked from Uplink Seat " + seat.toString().substring(0, 8);
        if (seatEnd > 0 && seatEnd <= now) {
            lines.add(name + ", lost " + seconds(now - seatEnd) + " ago: it charged the main body for " + seconds(ticks) + ", " + rate
                    + ", and charges it no more");
        } else {
            lines.add(name + ", which stands: it has charged the main body for " + seconds(ticks) + " so far, " + rate
                    + (shielded ? "; its Ion Shield Upgrade is on" : ""));
        }
        if (!loaded) {
            lines.add("  The main body's chunk, at " + xyz(body) + ", is not loaded: the seat isn't looked for");
        } else if (seatAt == null) {
            lines.add("  No seat with its id is within " + NEAR + " blocks of the main body at " + xyz(body)
                    + " (a ship may have taken it along: a seat found again says so within a second)");
        } else {
            lines.add("  The seat is at " + seatAt.getX() + " " + seatAt.getY() + " " + seatAt.getZ() + ", by the main body at " + xyz(body));
        }
        return lines;
    }

    private static String seconds(long ticks) {
        return String.format(Locale.ROOT, "%.1f s", ticks / 20.0);
    }

    private static String xyz(Vec3 at) {
        return String.format(Locale.ROOT, "%.1f %.1f %.1f", at.x, at.y, at.z);
    }
}
