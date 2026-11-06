package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A fast ship is about to be stopped against the world's blocks or another ship, on the game bus and the server side, just before one of
 * Sable's physics steps: the sweep of fast ships ({@code ships.sweepFastShips}) found it touching what it hit and still closing on it, at
 * {@link #LEAST_CLOSING} or more. By default it is a dead stop, with what drives the two together shared by their masses.
 *
 * <p>Not cancellable: a ship that is not stopped here passes through what it hit. Change the stop instead: {@link #setBounce} makes the two
 * part again, and between two ships {@link #setShare} changes which of them loses the speed. Call only this event's setters: the physics
 * step runs right after, and a handler that changes a ship's speed itself, adds or removes ships or blocks, breaks the sweep's plan for the
 * step (queue anything else with the server's {@code execute}; a sound or particles are fine). A handler that throws is logged and the hit
 * stays a dead stop. The speed a stop takes off, bounce included, also breaks blocks a tick later ({@link ShipCrashEvent}).
 *
 * <p>Which ship is {@link #getShip} depends on the order the sweep takes them: an addon that cares for one ship looks for it on either side.
 * The sweep's stop rules ({@code ship.motion.ShipStops}) decide what is asked. A ship stopped against the world's blocks is held against
 * them until the step ends: a ship pressing it toward that wall meets it as the wall, along the wall's way only ({@link #getOtherMass}
 * infinite, the share stays 1), and it loses any bounce it had, squeezed; then the pressing ship is {@link #getShip}, whichever was moving.
 * Met side-on, or by a ship going away from its wall, a held ship is like any other. Not asked, as dead stops that are part of a hit already
 * asked: a ship meeting a wall or a ship it already met this step, and two held ships squeezed between their walls. Ships squeezed together
 * move together for the rest of the step, so a mass is the ship's with any it moves with. Fuzzed: energy never grows unless an addon's share
 * says so, and the sweep always settles.
 */
public final class ShipHitEvent extends Event {
    /** The slowest closing speed that is asked about, in blocks a second: slower, a fast ship scraping along a wall is stopped without an event. */
    public static final double LEAST_CLOSING = 1.0;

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
        this.share = fixed() ? 1.0 : share;
    }

    /** Whether what it hit can't take any of the stop: the world's blocks, or a ship pressed into the wall it is held against. */
    private boolean fixed() {
        return other == null || Double.isInfinite(otherMass);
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

    /** The way the ship was driving into what it hit, across the faces they touch: a unit vector in the world, not always along an axis. */
    public Vec3 getInto() {
        return into;
    }

    /** How fast they were closing along {@link #getInto}, in blocks a second: where they touch, or as their middles go if that is slower. */
    public double getClosing() {
        return closing;
    }

    /** The ship's mass, as Sable counts it, with any ship it moves together with this step. */
    public double getMass() {
        return mass;
    }

    /** The other ship's mass, as {@link #getMass}; infinite for the world's blocks, and for a ship this one presses into the wall it is held against. */
    public double getOtherMass() {
        return otherMass;
    }

    /** How much of the closing speed they part with along {@link #getInto}, 0 (a dead stop, the default) to 1 (they part as fast as they closed). */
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
     * ship loses less; against the world, or a ship pressed into the wall it is held against, always 1.
     */
    public double getShare() {
        return share;
    }

    /**
     * Sets this ship's share of the stop, held to 0 to 1: at 0 it loses nothing and the other ship takes it all (an armoured ram, whose addon
     * sets 1 when the ram is the other), at 1 it takes it all and the other is not moved. Whatever the share, they stop closing along
     * {@link #getInto}. Against the world's blocks, or a ship pressed into the wall it is held against, it stays 1, since they can't take any.
     */
    public void setShare(double share) {
        if (!fixed() && !Double.isNaN(share)) {
            this.share = Math.max(0.0, Math.min(1.0, share));
        }
    }
}
