package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A ship has come back, its chunks loaded again or its world opened, and the mod is about to give it the speeds it had when it went (on
 * the game bus, server side, just before a physics step): Sable wakes it with about 90% of them, so an orbit would sink. Cancel and it
 * keeps what Sable gave it; or change what it is given, an addon that parks ships while they are away, say. Speeds in blocks and
 * radians a second, along and about the world's axes. Fired only for a ship that came back where its speeds were taken.
 */
public final class ShipResumeEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final UUID ship;
    private Vec3 linear;
    private Vec3 angular;

    public ShipResumeEvent(ServerLevel level, UUID ship, Vec3 linear, Vec3 angular) {
        this.level = level;
        this.ship = ship;
        this.linear = linear;
        this.angular = angular;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The ship, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** The speed it is given, along the world's axes. */
    public Vec3 getLinear() {
        return linear;
    }

    /** The turning it is given, about the world's axes. */
    public Vec3 getAngular() {
        return angular;
    }

    /**
     * Gives it {@code linear} instead.
     *
     * @throws IllegalArgumentException if it is null or not a number on every axis; the ship then gets the speeds it went with
     */
    public void setLinear(Vec3 linear) {
        this.linear = finite(linear, "linear");
    }

    /**
     * Gives it {@code angular} instead.
     *
     * @throws IllegalArgumentException if it is null or not a number on every axis; the ship then gets the speeds it went with
     */
    public void setAngular(Vec3 angular) {
        this.angular = finite(angular, "angular");
    }

    private static Vec3 finite(Vec3 speed, String what) {
        if (speed == null || !Double.isFinite(speed.x) || !Double.isFinite(speed.y) || !Double.isFinite(speed.z)) {
            throw new IllegalArgumentException("A ship's " + what + " speed must be a finite vector, not " + speed);
        }
        return speed;
    }
}
