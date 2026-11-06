package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Sable put a slowly moving ship to sleep, its speeds to nothing, and the mod is about to give it its speeds back so it goes on (on the
 * game bus, server side, after a physics step). Cancel and the ship rests, as Sable left it; asked again only if it moves steadily and
 * slowly once more. Or change the speeds it gets back: a drag that slows it, say. Speeds in blocks and radians a second, as Sable gives
 * them. A drift or spin the mod's own code is holding still (a Helm's holds, the debug speed commands) comes as zero, and never
 * alone: the event fires only when something is to be given back.
 */
public final class ShipKeepMovingEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final UUID ship;
    private Vec3 linear;
    private Vec3 angular;

    public ShipKeepMovingEvent(ServerLevel level, UUID ship, Vec3 linear, Vec3 angular) {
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

    /** The speed it is given back, along the world's axes. */
    public Vec3 getLinear() {
        return linear;
    }

    /** The turning it is given back, about the world's axes. */
    public Vec3 getAngular() {
        return angular;
    }

    /**
     * Gives it back {@code linear} instead.
     *
     * @throws IllegalArgumentException if it is null or not a number on every axis; the ship then gets its own speeds back
     */
    public void setLinear(Vec3 linear) {
        this.linear = finite(linear, "linear");
    }

    /**
     * Gives it back {@code angular} instead.
     *
     * @throws IllegalArgumentException if it is null or not a number on every axis; the ship then gets its own speeds back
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
