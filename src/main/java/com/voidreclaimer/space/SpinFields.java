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
 * <p>Part one works on the server only, where a ship's turning is Sable's own word ({@code RigidBodyHandle}): mobs, items, XP and
 * parked shells are pushed. A client reads no pull here yet, so a body on thrusters does not feel it, and nothing is held in a
 * spinning ship's frame by it ({@code space.hold}).
 */
public final class SpinFields {
    private SpinFields() {}

    /** The pull of every spinning ship whose bounds hold {@code at}, added up to no more than normal gravity; zero on a client. */
    public static Vec3 pull(Level level, Vec3 at) {
        if (!(level instanceof ServerLevel)) {
            return Vec3.ZERO;
        }
        double threshold = Config.SPIN_GRAVITY_THRESHOLD.get();
        Vec3 total = Vec3.ZERO;
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(at, at).inflate(1.0E-3)))) {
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
}
