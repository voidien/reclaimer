package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A body flew into something hard enough to matter, on the game bus and the server side, before any harm is done: from the speed whose
 * impact spike is G-force's instant limit (2.4 blocks a second at 30 g), and blocks break only over {@code crash.safeSpeed}. Cancel it and
 * nothing happens, the G-force meter included; change {@link #setDamage the damage} or {@link #setBreaksBlocks whether blocks break} for a
 * part that softens a hit. The damage is in health points; with {@code crash.wearsFirst} on, the body's sections and modules wear first, as
 * G-force wears them, and only what they have no room for reaches its health. A debris rock ({@code struck}) takes health at once.
 */
public final class BodyCrashEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final double speed;
    private float damage;
    private boolean breaksBlocks;

    public BodyCrashEvent(ServerPlayer player, double speed, float damage, boolean breaksBlocks) {
        this.player = player;
        this.speed = speed;
        this.damage = damage;
        this.breaksBlocks = breaksBlocks;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** How fast it hit, in blocks a second, along what it hit. */
    public double getSpeed() {
        return speed;
    }

    public float getDamage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = Math.max(0f, damage);
    }

    public boolean breaksBlocks() {
        return breaksBlocks;
    }

    /**
     * Whether the hit breaks the blocks it lands on, for a body big enough to break any. Only a hit over {@code crash.safeSpeed} can: under
     * it every block counts as too hard, so setting this true there breaks nothing.
     */
    public void setBreaksBlocks(boolean breaksBlocks) {
        this.breaksBlocks = breaksBlocks;
    }
}
