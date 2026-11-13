package com.voidreclaimer.helper;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3d;

/**
 * A helper drone's link to a chest on a ship (the owner's answer, 2026-11-13). A block of a ship is kept in the ship's own plot, far from where
 * the ship is, so the drone flies to where the ship has put the block, and only while it can: the ship must be loaded, and no faster than the
 * drone can keep up with. Otherwise the drone holds still, and its mark says why.
 */
public final class ShipLink {
    /** How a link can be reached right now. */
    public enum Reach {
        /** A block in the world: fly to it as it stands. */
        WORLD,
        /** A block on a ship that is loaded and slow enough: fly to where the ship has it. */
        FOLLOW,
        /** A block in a ship's plot with no ship there: it is not loaded, or it has gone. */
        GONE,
        /** A block on a ship going faster than {@code helper.shipSpeed}. */
        TOO_FAST;

        /** Whether the drone can fly to the link now. */
        public boolean flyable() {
            return this == WORLD || this == FOLLOW;
        }
    }

    private ShipLink() {}

    /** How a link can be reached: {@code inPlots} for a block in a ship's plot, {@code shipThere} for a ship that is loaded in it, at {@code speed} blocks a second. */
    public static Reach reach(boolean inPlots, boolean shipThere, double speed, double limit) {
        if (!inPlots) {
            return Reach.WORLD;
        }
        if (!shipThere) {
            return Reach.GONE;
        }
        return speed > limit ? Reach.TOO_FAST : Reach.FOLLOW;
    }

    /** How fast {@code ship} is going, in blocks a second; a ship Sable has no body for yet is not going anywhere. */
    public static double speed(ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        return body == null ? 0.0 : body.getLinearVelocity(new Vector3d()).length();
    }
}
