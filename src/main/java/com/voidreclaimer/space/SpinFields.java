package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * The spin gravity of the ships in a level ({@link SpinGravity}, held bodies plan Phase 5): each ship turning faster than config
 * {@code gravity.spinThreshold} throws what is inside its bounds outward from its axis.
 *
 * <p>It only pushes: mobs, items, XP and parked shells on the server, and a body on thrusters through its own client
 * ({@code ThrusterFlight} reads {@code ZeroGravity.pullOn}). Nothing is held in a spinning ship's frame by it yet ({@code space.hold}).
 */
public final class SpinFields {
    private SpinFields() {}

    /**
     * The pull of every spinning ship whose bounds hold {@code at}, added up to no more than normal gravity. The server reads each
     * ship's turning from Sable; a client reads it from the poses it has seen ({@link #fromPoses}), so only for ships near its bodies.
     */
    public static Vec3 pull(Level level, Vec3 at) {
        double threshold = Config.SPIN_GRAVITY_THRESHOLD.get();
        Vec3 total = Vec3.ZERO;
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(at, at).inflate(1.0E-3)))) {
            if (!(level instanceof ServerLevel)) {
                total = GravityField.add(total, fromPoses(level, access, at, threshold));
                continue;
            }
            if (!(access instanceof ServerSubLevel ship)) {
                continue;
            }
            RigidBodyHandle body = RigidBodyHandle.of(ship);
            if (body == null || !body.isValid()) {
                continue;
            }
            Vector3d spin = body.getAngularVelocity(new Vector3d());
            var middle = ship.getMassTracker() == null ? null : ship.getMassTracker().getCenterOfMass();
            Vec3 centre = middle == null ? new Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z())
                    : ship.logicalPose().transformPosition(new Vec3(middle.x(), middle.y(), middle.z()));
            total = GravityField.add(total, SpinGravity.pull(new Vec3(spin.x, spin.y, spin.z), centre, at, threshold));
        }
        return total;
    }

    /**
     * One ship's pull at {@code at} from what this side has seen of its poses ({@code body.ShipMotion}): its turning from how its
     * orientation changed, about the point its pose turns on ({@link #turnsOn}). What a client pulls a body on thrusters with, so the
     * body's own move agrees with the server's rule; near the server's value for a ship turning steadily, behind it while the spin changes.
     */
    public static Vec3 fromPoses(Level level, SubLevelAccess ship, Vec3 at, double threshold) {
        return SpinGravity.pull(com.voidreclaimer.body.ShipMotion.spin(level, ship), turnsOn(ship), at, threshold);
    }

    /** The point in the world {@code ship}'s pose turns on: its centre of mass, as measured ({@code SpinGravityGameTests}). */
    public static Vec3 turnsOn(SubLevelAccess ship) {
        var point = ship.logicalPose().rotationPoint();
        return ship.logicalPose().transformPosition(new Vec3(point.x(), point.y(), point.z()));
    }
}
