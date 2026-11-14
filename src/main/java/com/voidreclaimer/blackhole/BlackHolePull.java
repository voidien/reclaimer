package com.voidreclaimer.blackhole;

import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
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
    /** Each level's black hole field as it was this tick: it is made from the registry and config, so not again for every ship and step. */
    private static final Map<ServerLevel, Cached> FIELDS = Collections.synchronizedMap(new WeakHashMap<>());

    private record Cached(long tick, @Nullable BlackHoleField field) {}

    private BlackHolePull() {}

    /** A step of the ship layer: the pull of the black hole nearest {@code ship}, if it is in reach, over the step's {@code seconds}. */
    public static void pull(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Vector3d at = ship.logicalPose().position();
        BlackHoles.Hole hole = nearest(level, at.x, at.z);
        if (hole == null) {
            return;
        }
        Vec3 change = change(hole, new Vec3(at.x, at.y, at.z), seconds);
        if (change != Vec3.ZERO) {
            handle.addLinearAndAngularVelocity(new Vector3d(change.x, change.y, change.z), new Vector3d());
        }
    }

    /** The change in speed {@code hole} gives something at {@code at} over {@code seconds}: none beyond its reach, nor inside its edge. */
    public static Vec3 change(BlackHoles.Hole hole, Vec3 at, double seconds) {
        if (at.distanceTo(hole.centre()) <= hole.edge()) {
            return Vec3.ZERO;
        }
        return OrbitMath.pull(hole.centre(), at, hole.strength(), hole.reach(), seconds);
    }

    /** The black hole nearest {@code x}, {@code z} in {@code level}, or null: from this tick's field, so cheap enough for every vessel and body. */
    @Nullable
    static BlackHoles.Hole nearest(ServerLevel level, double x, double z) {
        BlackHoleField field = fieldOf(level);
        BlackHoleField.Spot spot = field == null ? null : field.nearest(x, z, RINGS);
        return spot == null ? null : BlackHoles.of(level, spot);
    }

    @Nullable
    private static BlackHoleField fieldOf(ServerLevel level) {
        long tick = level.getGameTime();
        Cached cached = FIELDS.get(level);
        if (cached == null || cached.tick() != tick) {
            cached = new Cached(tick, BlackHoles.fieldOf(level));
            FIELDS.put(level, cached);
        }
        return cached.field();
    }
}
