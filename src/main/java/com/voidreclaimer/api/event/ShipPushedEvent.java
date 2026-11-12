package com.voidreclaimer.api.event;

import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A big body is about to push a ship it ran into, or a held body, a player's or a mob's, is about to push the deck it lands on after a
 * fall, on the game bus and the server side. Cancel it and the ship is not pushed. A landing pushes only by the speed the body came
 * into the ship's field with, but every hard landing posts this: after a fall from rest inside the field {@link #getSpeed} is zero,
 * nothing is pushed whether it is cancelled or not, and {@link #getLandingSpeed} still says how hard it landed. A landing wakes the
 * ship before this is posted, so a cancelled one leaves it awake.
 */
public final class ShipPushedEvent extends Event implements ICancellableEvent {
    private final LivingEntity entity;
    private final Vec3 speed;
    private final boolean landing;
    private final Vec3 landingSpeed;

    public ShipPushedEvent(ServerPlayer player, Vec3 speed) {
        this(player, speed, false);
    }

    public ShipPushedEvent(LivingEntity entity, Vec3 speed, boolean landing) {
        this.entity = entity;
        this.speed = speed;
        this.landing = landing;
        this.landingSpeed = speed;
    }

    /** A landing: {@code speed} is the part that pushes, zero when none does, and {@code landingSpeed} all of the speed it landed with. */
    public ShipPushedEvent(LivingEntity entity, Vec3 speed, Vec3 landingSpeed) {
        this.entity = entity;
        this.speed = speed;
        this.landing = true;
        this.landingSpeed = landingSpeed;
    }

    /** Whether this is a held body landing on a deck after a fall, rather than a flying body running into a hull. */
    public boolean isLanding() {
        return landing;
    }

    /** Who pushes: a player, or for a landing ({@link #isLanding}) perhaps a mob. */
    public LivingEntity getEntity() {
        return entity;
    }

    /** The player who pushes, or null when a mob does: only a landing can be a mob's. */
    @Nullable
    public ServerPlayer getPlayer() {
        return entity instanceof ServerPlayer player ? player : null;
    }

    /**
     * The speed the body lost to the ship, in blocks a tick, in the world; for a landing, the part of its speed that pushes: the speed
     * it came into the field with, and zero for a landing that only wakes the ship.
     */
    public Vec3 getSpeed() {
        return speed;
    }

    /** For a landing, the speed the body met the deck with, in blocks a tick, in the world: all of it, pushing or not. For a hull hit, the same as {@link #getSpeed}. */
    public Vec3 getLandingSpeed() {
        return landingSpeed;
    }
}
