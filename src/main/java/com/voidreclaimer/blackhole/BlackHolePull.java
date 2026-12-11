package com.voidreclaimer.blackhole;

import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Black holes pull vessels (black holes Phase 2, `docs/design/plans.md`): a step of the ship layer ({@code ship/motion/ShipLayer}, after a
 * test black hole's pull) gives every ship within a black hole's reach the change in speed its pull makes over the step, toward its
 * centre: GM over the distance squared, GM from the kind's {@code pull} and the hole's edge (the owner's numbers: a starter Drone just
 * escapes at 3 edge radii), out to the kind's {@code reach} in edge radii. Inside the edge it pulls no more: what crosses the edge is
 * the edge's, a later PR.
 */
public final class BlackHolePull {
    /** How many regions round a ship to look in: one is enough, as a black hole lies a tenth of a region in from its region's edges. */
    private static final int RINGS = 1;
    /**
     * Deep space's black holes as asked for this tick, on the server's thread: the field is made from the registry and config, a region's
     * black hole from a random source of its own and a black hole as it is now from the level's rows, so none of them again for every
     * ship, body, loose thing and step. Only deep space has black holes ({@link BlackHoles#fieldOf}), so one level at a time; held
     * weakly, so a world that has closed is not kept.
     */
    private static volatile Cached cached;

    private static final class Cached {
        final WeakReference<ServerLevel> level;
        final long tick;
        @Nullable
        final BlackHoleField field;
        /** By region asked from: the black holes round it ({@link BlackHoleField#around}), each as it is now once asked for. */
        final Long2ObjectOpenHashMap<Near> regions = new Long2ObjectOpenHashMap<>();

        Cached(WeakReference<ServerLevel> level, long tick, @Nullable BlackHoleField field) {
            this.level = level;
            this.tick = tick;
            this.field = field;
        }
    }

    private static final class Near {
        final BlackHoleField.Spot[] spots;
        final BlackHoles.Hole[] holes;
        final boolean[] read;

        Near(BlackHoleField.Spot[] spots) {
            this.spots = spots;
            this.holes = new BlackHoles.Hole[spots.length];
            this.read = new boolean[spots.length];
        }

        @Nullable
        BlackHoles.Hole hole(ServerLevel level, int index) {
            if (!read[index]) {
                holes[index] = BlackHoles.of(level, spots[index]);
                read[index] = true;
            }
            return holes[index];
        }
    }

    private BlackHolePull() {}

    /**
     * A step of the ship layer: the pull of the black hole nearest {@code ship}, if it is in reach, over the step's {@code seconds}. Gives
     * the change in speed it made, in blocks a second, which the ship's blocks don't feel ({@code ship/motion/ShipG}).
     */
    public static Vec3 pull(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Vector3d at = ship.logicalPose().position();
        BlackHoles.Hole hole = nearest(level, at.x, at.z);
        if (hole == null) {
            return Vec3.ZERO;
        }
        Vec3 change = change(hole, new Vec3(at.x, at.y, at.z), seconds);
        if (change != Vec3.ZERO) {
            handle.addLinearAndAngularVelocity(new Vector3d(change.x, change.y, change.z), new Vector3d());
        }
        return change;
    }

    /** The change in speed {@code hole} gives something at {@code at} over {@code seconds}: none beyond its reach, nor inside its edge. */
    public static Vec3 change(BlackHoles.Hole hole, Vec3 at, double seconds) {
        if (at.distanceTo(hole.centre()) <= hole.edge()) {
            return Vec3.ZERO;
        }
        return OrbitMath.pull(hole.centre(), at, hole.strength(), hole.reach(), seconds);
    }

    /**
     * The black hole whose pull {@code at} in {@code level} feels, found or not, or null: the one nearest across the plane
     * ({@link #nearest}), with {@code at} within its reach and a pull at all. The one rule for "which black hole is this in" for the
     * HUD's readout, the Helm's and the Cortex's {@code getOrbit} and the Orbital Computer's drain (n1211w-idea-one-pulling); a reader
     * that tells a player or a script checks it is found ({@link BlackHoles#found}) itself.
     */
    @Nullable
    public static BlackHoles.Hole pulling(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = nearest(level, at.x, at.z);
        return hole != null && hole.strength() > 0 && at.distanceTo(hole.centre()) <= hole.reach() ? hole : null;
    }

    /**
     * The black hole nearest {@code x}, {@code z} in {@code level}, or null: from this tick's field and black holes, so cheap enough for
     * every vessel, body and loose thing, every tick (no allocation once its region has been asked from this tick).
     */
    @Nullable
    public static BlackHoles.Hole nearest(ServerLevel level, double x, double z) {
        if (!ModDimensions.isDeepSpace(level)) {
            return null;
        }
        if (!level.getServer().isSameThread()) {
            // Not asked off the server's thread today; were it, the answer is made afresh and the tick's cache left to that thread alone.
            return BlackHoles.nearest(level, new Vec3(x, 0.0, z), RINGS);
        }
        Cached now = cachedOf(level);
        if (now.field == null) {
            return null;
        }
        int regionX = now.field.regionOf(x);
        int regionZ = now.field.regionOf(z);
        long key = BlackHoleField.key(regionX, regionZ);
        Near near = now.regions.get(key);
        if (near == null) {
            near = new Near(now.field.around(regionX, regionZ, now.field::in));
            now.regions.put(key, near);
        }
        int best = BlackHoleField.nearestOf(near.spots, x, z);
        return best < 0 ? null : near.hole(level, best);
    }

    /**
     * Forgets the black holes {@code level} gave this tick, keeping its field: its rows changed ({@link BlackHoles}), so a black hole's
     * kind or mass may have, and the next ask reads it again.
     */
    static void changed(ServerLevel level) {
        Cached now = cached;
        if (now != null && now.level.get() == level) {
            cached = new Cached(now.level, now.tick, now.field);
        }
    }

    private static Cached cachedOf(ServerLevel level) {
        long tick = level.getGameTime();
        Cached now = cached;
        if (now == null || now.tick != tick || now.level.get() != level) {
            now = new Cached(new WeakReference<>(level), tick, BlackHoles.fieldOf(level));
            cached = now;
        }
        return now;
    }
}
