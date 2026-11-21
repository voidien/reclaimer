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

    /**
     * How a debug reply names a vessel: "Vessel" and its name, or with none the first eight characters of its id, as
     * {@code debug gforce ship} does (Sable leaves an assembled vessel unnamed, which read "Ship null").
     */
    public static String vessel(String name, java.util.UUID id) {
        return "Vessel " + (name == null || name.isBlank() ? id.toString().substring(0, 8) : name);
    }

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

    /** Sets {@code ship} turning at {@code degreesPerSecond} about the world's axes, for trying a spinning or tumbling ship. */
    public static void spin(ServerSubLevel ship, Vec3 degreesPerSecond) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        Vector3d wanted = new Vector3d(Math.toRadians(degreesPerSecond.x), Math.toRadians(degreesPerSecond.y), Math.toRadians(degreesPerSecond.z));
        body.addLinearAndAngularVelocity(new Vector3d(), wanted.sub(body.getAngularVelocity(new Vector3d())));
        // A spin set to nothing stays nothing: the ship layer would otherwise give a slow one back once Sable put it to sleep.
        com.voidreclaimer.ship.motion.ShipKeeper.letRest(ship, false, true);
        // Given on purpose: the jump from the old spin is not a push on its blocks (block wear PR 9a, n1119l-shipg-reset).
        com.voidreclaimer.ship.motion.ShipG.reset(ship);
    }

    /** Gives {@code ship} this speed, in blocks a second along the world's axes. */
    public static void set(ServerSubLevel ship, Vec3 speed) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        Vector3d change = new Vector3d(speed.x, speed.y, speed.z).sub(body.getLinearVelocity(new Vector3d())).mul(ship.getMassTracker().getMass());
        // Through the centre of mass, so it doesn't turn the ship. Sable takes an impulse in the ship's own coordinates.
        body.applyImpulseAtPoint(new Vector3d(ship.getMassTracker().getCenterOfMass()), new Quaterniond(Ships.orientation(ship)).conjugate().transform(change));
        com.voidreclaimer.ship.motion.ShipKeeper.letRest(ship, true, false);
        com.voidreclaimer.ship.motion.ShipG.reset(ship);
    }
}
