package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A vessel woken in a black hole's reach after time away is about to be moved on along its orbit by that time, as if it had flown on
 * loaded (the orbit catch-up, config {@code ships.catchUpOrbits}; on the game bus, server side, just before the move). Cancel and it
 * stays where it woke, as with the catch-up off: an addon or a CC script that keeps a vessel parked, say. Fired only once every rule
 * lets the vessel go and its landing has loaded, so a cancel is the last word. Places are the vessel's middle, in world coordinates.
 */
public final class ShipCaughtUpEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final UUID ship;
    private final Vec3 from;
    private final Vec3 to;
    private final double seconds;

    public ShipCaughtUpEvent(ServerLevel level, UUID ship, Vec3 from, Vec3 to, double seconds) {
        this.level = level;
        this.ship = ship;
        this.from = from;
        this.to = to;
        this.seconds = seconds;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The vessel, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** Where its middle woke. */
    public Vec3 getFrom() {
        return from;
    }

    /** Where its middle is moved to: on along its orbit; for a landing against something, as far as its path is clear, short of it. */
    public Vec3 getTo() {
        return to;
    }

    /**
     * The seconds of its orbit it is moved on by: the time it was away, at most {@code ships.catchUpMaxTicks}; fewer for a landing against
     * something, which it is moved short of, to meet it live.
     */
    public double getSeconds() {
        return seconds;
    }
}
