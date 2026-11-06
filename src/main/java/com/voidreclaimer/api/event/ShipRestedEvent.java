package com.voidreclaimer.api.event;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A ship that was moving has come to rest, on the game bus and the server side, after a physics step: it is now exactly still and the ship
 * layer is not setting it going again. Sable put it to sleep after it slowed down (a brake, a Helm's dampener, a drift into a wall), or
 * after it was let rest (a Helm's holds, an addon cancelling {@link ShipKeepMovingEvent}), or something stopped it dead. A slow ship that
 * Sable put to sleep while it drifted steadily is set going again ({@code ships.keepMoving}) and has not come to rest.
 *
 * <p>Once each time it comes to rest: it comes again only after it has moved again. Told only, nothing to change.
 */
public final class ShipRestedEvent extends Event {
    private final ServerLevel level;
    private final UUID ship;
    private final Vec3 linear;
    private final Vec3 angular;

    public ShipRestedEvent(ServerLevel level, UUID ship, Vec3 linear, Vec3 angular) {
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

    /** Its speed the physics step before it stopped, along the world's axes, in blocks a second. */
    public Vec3 getLinear() {
        return linear;
    }

    /** Its turning the physics step before it stopped, about the world's axes, in radians a second. */
    public Vec3 getAngular() {
        return angular;
    }
}
