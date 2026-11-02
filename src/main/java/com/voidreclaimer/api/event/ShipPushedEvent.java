package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** A big body is about to push a ship it ran into, on the game bus and the server side. Cancel it and the ship stays as it was. */
public final class ShipPushedEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final Vec3 speed;

    public ShipPushedEvent(ServerPlayer player, Vec3 speed) {
        this.player = player;
        this.speed = speed;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** The speed the body lost to the ship, in blocks a tick. */
    public Vec3 getSpeed() {
        return speed;
    }
}
