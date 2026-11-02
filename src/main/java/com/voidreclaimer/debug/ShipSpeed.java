package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Sets a ship moving, for trying what a moving ship does with nothing on it to drive it. */
public final class ShipSpeed {
    private ShipSpeed() {}

    /** The ship nearest {@code from} in {@code level}, if it has any. */
    public static Optional<ServerSubLevel> nearest(ServerLevel level, Vec3 from) {
        double best = Double.MAX_VALUE;
        ServerSubLevel near = null;
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            Vector3dc at = sub.logicalPose().position();
            double distance = from.distanceToSqr(at.x(), at.y(), at.z());
            if (distance < best && sub instanceof ServerSubLevel ship && ship.getMassTracker() != null) {
                best = distance;
                near = ship;
            }
        }
        return Optional.ofNullable(near);
    }

    /** Gives {@code ship} this speed, in blocks a second along the world's axes. */
    public static void set(ServerSubLevel ship, Vec3 speed) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        Vector3d change = new Vector3d(speed.x, speed.y, speed.z).sub(body.getLinearVelocity(new Vector3d())).mul(ship.getMassTracker().getMass());
        // Through the centre of mass, so it doesn't turn the ship. Sable takes an impulse in the ship's own coordinates.
        body.applyImpulseAtPoint(new Vector3d(ship.getMassTracker().getCenterOfMass()), new Quaterniond(Ships.orientation(ship)).conjugate().transform(change));
    }
}
