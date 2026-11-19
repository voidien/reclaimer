package com.voidreclaimer.blackhole;

import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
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
     * Each level's black hole field as it was this tick, and each region's black hole as asked for this tick: the field is made from the
     * registry and config, and a region's black hole from a random source of its own, so neither again for every ship, body, loose thing
     * and step.
     */
    private static final Map<ServerLevel, Cached> FIELDS = Collections.synchronizedMap(new WeakHashMap<>());

    private record Cached(long tick, @Nullable BlackHoleField field, Map<Long, Optional<BlackHoleField.Spot>> spots) {
        @Nullable
        BlackHoleField.Spot in(int regionX, int regionZ) {
            return spots.computeIfAbsent(BlackHoleField.key(regionX, regionZ), key -> Optional.ofNullable(field.in(regionX, regionZ))).orElse(null);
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

    /** The black hole nearest {@code x}, {@code z} in {@code level}, or null: from this tick's field, so cheap enough for every vessel, body and loose thing. */
    @Nullable
    public static BlackHoles.Hole nearest(ServerLevel level, double x, double z) {
        Cached cached = cachedOf(level);
        BlackHoleField.Spot spot = cached.field() == null ? null : cached.field().nearest(x, z, RINGS, cached::in);
        return spot == null ? null : BlackHoles.of(level, spot);
    }

    private static Cached cachedOf(ServerLevel level) {
        long tick = level.getGameTime();
        Cached cached = FIELDS.get(level);
        if (cached == null || cached.tick() != tick) {
            cached = new Cached(tick, BlackHoles.fieldOf(level), new ConcurrentHashMap<>());
            FIELDS.put(level, cached);
        }
        return cached;
    }
}
