package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A fast ship is about to be stopped against the world's blocks or another ship, on the game bus and the server side, just before one of
 * Sable's physics steps: the sweep of fast ships ({@code ships.sweepFastShips}) found it touching what it hit and still closing on it. By
 * default it is a dead stop, with what drives the two together shared by their masses.
 *
 * <p>Not cancellable: a ship that is not stopped here passes through what it hit. Change the stop instead: {@link #setBounce} makes the two
 * part again, and between two ships {@link #setShare} changes which of them loses the speed. The physics step runs right after, so only set
 * numbers here: adding or removing ships or blocks in a handler is not safe (queue that with the server's {@code execute}). A ship's speed
 * changed all at once by the stop also breaks blocks a tick later ({@link ShipCrashEvent}).
 *
 * <p>Between two ships it comes once a meeting, for whichever ship was swept first; a ship pushing another into a wall can be stopped
 * against it more than once in one step.
 */
public final class ShipHitEvent extends Event {
    private final ServerLevel level;
    private final UUID ship;
    @Nullable private final UUID other;
    private final Vec3 at;
    private final Vec3 into;
    private final double closing;
    private final double mass;
    private final double otherMass;
    private double bounce;
    private double share;

    public ShipHitEvent(ServerLevel level, UUID ship, @Nullable UUID other, Vec3 at, Vec3 into, double closing, double mass, double otherMass,
                        double share) {
        this.level = level;
        this.ship = ship;
        this.other = other;
        this.at = at;
        this.into = into;
        this.closing = closing;
        this.mass = mass;
        this.otherMass = otherMass;
        this.share = other == null ? 1.0 : share;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The ship being stopped, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** The ship it hit, by Sable's id for it, or null when it hit the world's blocks. */
    @Nullable
    public UUID getOther() {
        return other;
    }

    /** Where they touch, in the world. */
    public Vec3 getAt() {
        return at;
    }

    /** The way the ship was driving into what it hit, a unit vector along the world's axes. */
    public Vec3 getInto() {
        return into;
    }

    /** How fast they were closing where they touch, in blocks a second. */
    public double getClosing() {
        return closing;
    }

    /** The ship's mass, as Sable counts it. */
    public double getMass() {
        return mass;
    }

    /** The other ship's mass, as Sable counts it; infinite for the world's blocks, which never move. */
    public double getOtherMass() {
        return otherMass;
    }

    /** How much of the closing speed they part with, 0 (a dead stop, the default) to 1 (they part as fast as they closed). */
    public double getBounce() {
        return bounce;
    }

    /** Sets the bounce, held to 0 to 1. */
    public void setBounce(double bounce) {
        if (!Double.isNaN(bounce)) {
            this.bounce = Math.max(0.0, Math.min(1.0, bounce));
        }
    }

    /**
     * The share of the stop this ship takes, 0 to 1; the other ship takes the rest. By default the other's mass over both, so the heavier
     * ship loses less; against the world always 1.
     */
    public double getShare() {
        return share;
    }

    /**
     * Sets this ship's share of the stop, held to 0 to 1: at 0 it loses nothing and the other ship takes it all (an armoured ram), at 1 it
     * takes it all and the other is not moved. Whatever the share, they stop closing. Against the world's blocks it stays 1, since the world
     * can't take any.
     */
    public void setShare(double share) {
        if (other != null && !Double.isNaN(share)) {
            this.share = Math.max(0.0, Math.min(1.0, share));
        }
    }
}
