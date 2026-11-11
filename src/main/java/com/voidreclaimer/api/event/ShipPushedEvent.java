package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A big body is about to push a ship it ran into, or a held body is about to push the deck it lands on after a fall, on the game bus and
 * the server side. Cancel it and the ship stays as it was.
 */
public final class ShipPushedEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final Vec3 speed;
    private final boolean landing;

    public ShipPushedEvent(ServerPlayer player, Vec3 speed) {
        this(player, speed, false);
    }

    public ShipPushedEvent(ServerPlayer player, Vec3 speed, boolean landing) {
        this.player = player;
        this.speed = speed;
        this.landing = landing;
    }

    /** Whether this is a held body landing on a deck after a fall, rather than a flying body running into a hull. */
    public boolean isLanding() {
        return landing;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** The speed the body lost to the ship, in blocks a tick, in the world; for a landing, the speed it fell onto the deck at. */
    public Vec3 getSpeed() {
        return speed;
    }
}
