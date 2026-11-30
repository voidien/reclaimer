package com.voidreclaimer.body;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How far a point on a ship goes in a tick, over the last few ticks. A client moves a ship through poses it smooths out, so what one tick's
 * change says is noisy, and a body that kept that speed would drop off a hull it is pushing. This only steadies how a body flies against a
 * hull: what a hit costs is worked out on the server, from the ship's real speed. Each side keeps its own, on its own thread.
 */
public final class ShipMotion {
    private static final int TICKS = 5;
    /**
     * Over how many ticks {@link #speedAt} measures. A body flying with a ship goes by this all the time, and at 60 blocks a second a client's ship
     * jumps by a whole server tick's travel now and then: a window of {@link #TICKS} read that as 12 blocks a second either way.
     */
    private static final int LONG_TICKS = 20;
    /**
     * How far from a body a ship is kept track of, in blocks. A ship needs {@link #TICKS} of history by the time a box touches it: far enough
     * for a Titan's length plus those ticks at the top closing speed.
     */
    private static final double WATCH_REACH = 64.0;
    private static final ShipMotion CLIENT = new ShipMotion();
    private static final ShipMotion SERVER = new ShipMotion();

    record Seen(long tick, Pose3d pose) {}

    private final Map<UUID, ArrayDeque<Seen>> ships = new HashMap<>();

    static ShipMotion of(Level level) {
        return level.isClientSide ? CLIENT : SERVER;
    }

    /**
     * Notes every ship near {@code body}, every tick and not only once they touch. A body that drops off a hull for a moment would otherwise
     * come back to a ship with no history, whose one-tick change on a client can be nothing, and stop dead on a moving hull: it then falls
     * behind and does the same again, which reads as the ship being tugged in pulses.
     */
    public static void watch(LivingEntity body) {
        Level level = body.level();
        ShipMotion motion = of(level);
        long tick = level.getGameTime();
        motion.forget(tick);
        for (SubLevelAccess ship : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(body.getBoundingBox().inflate(WATCH_REACH)))) {
            motion.see(ship, tick);
        }
    }

    /** How many ticks back this side can see {@code ship}: what {@link #perTick} averages over. */
    public static int history(Level level, SubLevelAccess ship) {
        ArrayDeque<Seen> seen = of(level).ships.get(ship.getUniqueId());
        return seen == null || seen.isEmpty() ? 0 : (int) Math.min(TICKS, seen.peekLast().tick() - seen.peekFirst().tick());
    }

    /** How far the part of {@code ship} at {@code at}, a place in the world, goes in a tick. */
    public static Vec3 speedAt(Level level, SubLevelAccess ship, Vec3 at) {
        return of(level).perTick(ship, level.getGameTime(), ship.logicalPose().transformPositionInverse(at), LONG_TICKS);
    }

    /**
     * How {@code ship} is turning in the world, in radians a second, read from the poses this side has seen of it over the last
     * {@link #LONG_TICKS} ticks: zero for a ship with no history here (none of this side's bodies is near it). A client's only word of a
     * ship's spin; the server has Sable's own.
     */
    public static Vec3 spin(Level level, SubLevelAccess ship) {
        ArrayDeque<Seen> seen = of(level).ships.get(ship.getUniqueId());
        if (seen == null || seen.isEmpty()) {
            return Vec3.ZERO;
        }
        long tick = level.getGameTime();
        Seen oldest = seen.stream().filter(one -> one.tick() >= tick - LONG_TICKS).findFirst().orElse(null);
        return oldest == null ? Vec3.ZERO : com.voidreclaimer.space.SpinGravity.spin(oldest.pose().orientation(), ship.logicalPose().orientation(), tick - oldest.tick());
    }

    /**
     * Adds {@code ship} as it is at game tick {@code tick}, and drops what has gone out of the window. A ship moved in one step (a jump,
     * an orbit catch-up, {@code debug shipjump}) has its history moved with it ({@link #movedBy}), so its speed reads as before the move
     * and not the move spread over the window (known issue ship-move-frame-spike; the owner's "Build it" on
     * n1130w-forget-moved-ship-motion). Each side sees the move in the poses it gets, so no word of it crosses the network.
     */
    ArrayDeque<Seen> see(SubLevelAccess ship, long tick) {
        ArrayDeque<Seen> seen = ships.computeIfAbsent(ship.getUniqueId(), id -> new ArrayDeque<>());
        if (seen.isEmpty() || seen.peekLast().tick() != tick) {
            Pose3d now = new Pose3d(ship.logicalPose());
            Vec3 move = seen.isEmpty() ? null : movedBy(List.copyOf(seen), tick, now);
            if (move != null) {
                ArrayDeque<Seen> shifted = new ArrayDeque<>();
                for (Seen one : seen) {
                    Pose3d pose = new Pose3d(one.pose());
                    pose.position().add(move.x, move.y, move.z);
                    shifted.addLast(new Seen(one.tick(), pose));
                }
                seen.clear();
                seen.addAll(shifted);
            }
            seen.addLast(new Seen(tick, now));
        }
        while (seen.peekFirst().tick() < tick - LONG_TICKS) {
            seen.removeFirst();
        }
        return seen;
    }

    /**
     * Drops every ship not seen within the window as of game tick {@code tick}: one that has gone, or is far from every body. Nothing
     * reads poses that old, so only the map shrinks. One seen "after" {@code tick} goes too: it is another world's, left in this
     * session, and its ticks mean nothing here.
     */
    void forget(long tick) {
        ships.values().removeIf(seen -> seen.isEmpty() || seen.peekLast().tick() < tick - LONG_TICKS || seen.peekLast().tick() > tick);
    }

    /**
     * The one-step move in {@code now}, the pose at game tick {@code tick}, after the poses {@code seen} (oldest first, all before
     * {@code tick}), or null for none: a step from the last seen pose of more than {@link com.voidreclaimer.flight.GForceTrack#JUMP} blocks
     * a tick, beyond any ship's flight and a client's catching up, less what the history's own speed would have carried it over the gap.
     */
    static Vec3 movedBy(List<Seen> seen, long tick, Pose3d now) {
        Seen last = seen.get(seen.size() - 1);
        long gap = Math.max(1L, tick - last.tick());
        Vec3 step = position(now).subtract(position(last.pose()));
        if (step.length() <= com.voidreclaimer.flight.GForceTrack.JUMP * gap) {
            return null;
        }
        Seen first = seen.get(0);
        long over = last.tick() - first.tick();
        Vec3 speed = over > 0 ? position(last.pose()).subtract(position(first.pose())).scale(1.0 / over) : Vec3.ZERO;
        return step.subtract(speed.scale(gap));
    }

    private static Vec3 position(Pose3d pose) {
        return new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
    }

    /** How many ships this side keeps poses of. */
    int kept() {
        return ships.size();
    }

    /** How far {@code point}, in the ship's own coordinates, goes in a tick, as of game tick {@code tick}. */
    Vec3 perTick(SubLevelAccess ship, long tick, Vec3 point) {
        return perTick(ship, tick, point, TICKS);
    }

    private Vec3 perTick(SubLevelAccess ship, long tick, Vec3 point, int over) {
        Seen oldest = see(ship, tick).stream().filter(seen -> seen.tick() >= tick - over).findFirst().orElseThrow();
        long ticks = tick - oldest.tick();
        Vec3 now = ship.logicalPose().transformPosition(point);
        // Nothing to go on yet: this ship has only just come near a body.
        Vec3 then = ticks > 0 ? oldest.pose().transformPosition(point) : ship.lastPose().transformPosition(point);
        return now.subtract(then).scale(1.0 / Math.max(1L, ticks));
    }
}
