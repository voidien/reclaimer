package com.voidreclaimer.space.hold;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.world.phys.Vec3;

/**
 * A short grace from vanilla's "moved too quickly" check after the server lets a held player go. While held, vanilla reads the player's move
 * packets as the server's own position ({@code mixin/HeldMovePacketMixin}), so the place it measures the first packet after the let-go from
 * is the server's copy, and the client's own place lags it by the frame's travel over the network's delay: about 15 blocks at 100 b/s with
 * 150 ms of lag, over vanilla's 10. So for {@link #TICKS} server ticks after the let-go, a packet whose gap points back along the frame's
 * carry at the feet (the frame's own motion, never the player's walk in it) is not "too quick" when it is within a slack (the config's
 * {@code gravity.letGoSlack}) of the segment from where vanilla measures to {@link #TICKS} ticks of that carry back. The grace is used up: a tick that spared a packet is its
 * last. A gap the other way, a bigger one, a later packet or a let-go from a frame that wasn't moving is checked as before. Only the server
 * starts and ends a hold, so a client cannot open a let-go's window itself; the same grace after Sable stops carrying a player on a ship
 * ({@code ShipLeave}) opens on Sable's tracking, which the client's own packets set. Pure.
 */
public final class ReleaseGrace {
    /** How many server ticks after a let-go the grace lasts, and how many ticks of the carry back a gap may reach: 500 ms of round trip. */
    public static final int TICKS = 10;
    /**
     * When the server let a body go (its {@code getTickCount}), the frame's carry at its feet then, in blocks a tick, and the last tick the
     * grace spares packets in ({@link Long#MAX_VALUE} until one was spared).
     */
    public record Mark(long at, Vec3 carry, long last) {
        public Mark(long at, Vec3 carry) {
            this(at, carry, Long.MAX_VALUE);
        }
    }

    private ReleaseGrace() {}

    /**
     * Whether a packet {@code gap} off where vanilla measures it (the packet's place less that one), at server tick {@code now}, is spared
     * after the let-go {@code mark} (null for none), when at most {@code slack} blocks off the line back along its carry.
     */
    static boolean allows(Mark mark, long now, Vec3 gap, double slack) {
        if (mark == null || now < mark.at() || now - mark.at() > TICKS || now > mark.last()) {
            return false;
        }
        Vec3 back = mark.carry().scale(-TICKS);
        double reach = back.lengthSqr();
        if (!(reach > 0.0) || !Double.isFinite(reach)) {
            return false;
        }
        // The nearest point to the gap on the segment from no lag to the whole reach back: a NaN gap is never within the slack.
        double along = Math.clamp(gap.dot(back) / reach, 0.0, 1.0);
        return gap.distanceTo(back.scale(along)) <= slack;
    }

    /**
     * Why {@link #allows} spares or refuses the same packet, for the play-test recorder's {@code grace} line ({@code debug/PlaytestRecorder}):
     * {@code spared}; {@code no_let_go} (never let go since login); {@code out_of_window} (before the let-go, or over {@link #TICKS} after);
     * {@code used_up} (a tick after the one that spared a packet); {@code no_carry} (let go from a frame that wasn't moving); {@code over_bound}
     * (back along the carry but past its reach and the slack); {@code not_back_along} (any other way off the line: the other way, or aside).
     * Read only: it decides nothing, and it says {@code spared} exactly when {@link #allows} does.
     */
    public static String why(Mark mark, long now, Vec3 gap, double slack) {
        if (mark == null) {
            return "no_let_go";
        }
        if (now < mark.at() || now - mark.at() > TICKS) {
            return "out_of_window";
        }
        if (now > mark.last()) {
            return "used_up";
        }
        Vec3 back = mark.carry().scale(-TICKS);
        double reach = back.lengthSqr();
        if (!(reach > 0.0) || !Double.isFinite(reach)) {
            return "no_carry";
        }
        double along = gap.dot(back) / reach;
        if (gap.distanceTo(back.scale(Math.clamp(along, 0.0, 1.0))) <= slack) {
            return "spared";
        }
        return along > 1.0 ? "over_bound" : "not_back_along";
    }

    /** The mark after a packet was spared at {@code now}: that tick is its last. */
    static Mark spent(Mark mark, long now) {
        return now < mark.last() ? new Mark(mark.at(), mark.carry(), now) : mark;
    }

    /**
     * How far the frame alone carried a body's feet each tick, in the world: where its pose {@code now} puts the feet it had at the last
     * placing ({@code lastFeet}, in the frame's coordinates) less where they were placed then ({@code lastWorld}), over the {@code ticks}
     * between. The body's own walk in the frame, which its client claims, is not in it.
     */
    static Vec3 frameCarry(Pose3dc now, Vec3 lastFeet, Vec3 lastWorld, long ticks) {
        return now.transformPosition(lastFeet).subtract(lastWorld).scale(1.0 / Math.max(1L, ticks));
    }
}
