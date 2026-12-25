package com.voidreclaimer.hull;

import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrusterLike;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * How hard a vessel's own thrusters push it each of its six ways, as a share of what those that push that way can give: what an Engine Bell
 * glows by. What pushes back is taken off, so jets that only turn the vessel, half one way and half the other, light no bell. Read once in
 * {@link #EVERY} ticks for a vessel, whatever the number of its bells. Server thread only.
 */
final class BellThrust {
    /** Ticks between looks at a vessel's thrusters. */
    static final int EVERY = 4;
    /** A share under which nothing is seen: a hold's small nudges. */
    static final double LEAST = 0.05;

    private record Look(long at, double[] shares) {}

    private static final Map<ServerSubLevel, Look> LOOKS = new WeakHashMap<>();

    private BellThrust() {}

    /** How hard the vessel the block at {@code pos} is on is pushed {@code way} (its own frame), 0 to 1; 0 on no vessel. */
    static double share(ServerLevel level, BlockPos pos, Direction way) {
        ServerSubLevel ship = Ships.shipAt(level, pos);
        if (ship == null) {
            return 0;
        }
        Look look = LOOKS.get(ship);
        long now = level.getGameTime();
        if (look == null || now < look.at() || now - look.at() >= EVERY) {
            look = new Look(now, look(level, ship));
            LOOKS.put(ship, look);
        }
        return look.shares()[way.ordinal()];
    }

    private static double[] look(ServerLevel level, ServerSubLevel ship) {
        double[] push = new double[6];
        double[] full = new double[6];
        Ships.Parts parts = Ships.partsOf(level, ship);
        for (ThrusterLike thruster : parts.thrusters()) {
            int way = thruster.pushDirection().ordinal();
            push[way] += thruster.force();
            full[way] += Math.max(thruster.force(), thruster.maxForce());
        }
        for (var other : parts.propulsion()) {
            var read = PropulsionThrusters.balanceRead(other);
            Vec3 at = read.push();
            int way = Direction.getNearest(at.x, at.y, at.z).ordinal();
            push[way] += read.force();
            full[way] += Math.max(read.force(), read.maxForce());
        }
        return shares(push, full);
    }

    /** The share each way ({@link Direction#ordinal}): what is left of {@code push} once the push the other way is taken off, of {@code full}. */
    static double[] shares(double[] push, double[] full) {
        double[] out = new double[6];
        for (Direction way : Direction.values()) {
            double left = push[way.ordinal()] - push[way.getOpposite().ordinal()];
            double share = full[way.ordinal()] > 0 ? Math.min(1, left / full[way.ordinal()]) : 0;
            out[way.ordinal()] = share < LEAST ? 0 : share;
        }
        return out;
    }
}
