package com.voidreclaimer.helper;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import org.joml.Vector3d;

/**
 * A helper drone's link to a chest on a ship (the owner's answer, 2026-11-13). A block of a ship is kept in the ship's own plot, far from where
 * the ship is, so the drone flies to where the ship has put the block, and only while it can: the ship must be loaded, and no faster than
 * {@code helper.vesselSpeed}. Otherwise the drone holds still, and its mark says why. While it follows, the ship carries it along as it would a
 * body in its frame (the owner's answer, 2026-11-14): its step is its own speed plus how far the ship moved the chest, so it catches a ship
 * faster than itself.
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
        /** A block on a ship going faster than {@code helper.vesselSpeed}. */
        TOO_FAST,
        /** The drone is not in the dimension its links were made in (its ship took it through the Atmospheric Portal): they name nothing here. */
        ELSEWHERE;

        /** Whether the drone can fly to the link now. */
        public boolean flyable() {
            return this == WORLD || this == FOLLOW;
        }
    }

    private ShipLink() {}

    /** How a link can be reached: {@code inPlots} for a block in a ship's plot, {@code shipThere} for a ship that is loaded in it, at {@code speed} blocks a second. */
    public static Reach reach(boolean inPlots, boolean shipThere, double speed, double limit) {
        return reach(inPlots, shipThere, true, speed, limit);
    }

    /**
     * As above, with {@code sameShip}: whether the ship in the plot now is the one the drone first found there. Sable gives a removed ship's plot
     * to the next ship, so a link to a chest on a ship that has gone can name a block of a new one: that is not the drone's ship, and it is gone.
     */
    public static Reach reach(boolean inPlots, boolean shipThere, boolean sameShip, double speed, double limit) {
        if (!inPlots) {
            return Reach.WORLD;
        }
        if (!shipThere || !sameShip) {
            return Reach.GONE;
        }
        return speed > limit ? Reach.TOO_FAST : Reach.FOLLOW;
    }

    /** Whether a ship with id {@code now} is the one first found at a link, {@code seen} (null when none was found there yet, so any ship is). */
    public static boolean sameShip(@Nullable UUID seen, UUID now) {
        return seen == null || seen.equals(now);
    }

    /**
     * How much further than its own speed a drone goes this tick while it follows a chest on a ship: as far as the ship moved the chest's spot
     * since the last tick ({@code moved}), turning included, so the drone keeps its own speed for closing in. Never more than {@code mostPerTick}
     * (a tick of {@code helper.vesselSpeed}), so a spot that jumps, a ship moved by a command, is not taken in one step.
     */
    public static double carry(double moved, double mostPerTick) {
        return Math.max(0.0, Math.min(moved, mostPerTick));
    }

    /** How fast {@code ship} is going, in blocks a second; a ship Sable has no body for yet is not going anywhere. */
    public static double speed(ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        return body == null ? 0.0 : body.getLinearVelocity(new Vector3d()).length();
    }
}
