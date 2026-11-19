package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Lightning is about to strike during a Thunderstorm on ruined Earth (the Lightning Calls page, answered as recommended 2026-11-19), on the
 * game bus and the server side, after the strike has found what it hits and before anything happens. Cancel it and nothing happens: no
 * flash, no wear. Change the wear to make the strike harder or softer; a rod or a raised Monolith takes it with none.
 */
public final class LightningStrikeEvent extends Event implements ICancellableEvent {
    /** What the strike hits. A fixed set: these are the things a strike can find. */
    public enum Target {
        /** A block of the world, or of a ship ({@link #getShip}). */
        BLOCK,
        /** A lightning rod (`#void_reclaimer:lightning_rods`), on the ground or on a ship: it takes the strike, harmlessly. */
        ROD,
        /** A raised Monolith or Shield pylon: it takes the strike, harmlessly. */
        MONOLITH
    }

    private final ServerLevel level;
    private final ServerPlayer near;
    private final Vec3 spot;
    private final Target target;
    private final Vec3 at;
    private final BlockPos block;
    @Nullable
    private final UUID ship;
    private int wearStruck;
    private int wearTouching;

    public LightningStrikeEvent(ServerLevel level, ServerPlayer near, Vec3 spot, Target target, Vec3 at, BlockPos block, @Nullable UUID ship,
            int wearStruck, int wearTouching) {
        this.level = level;
        this.near = near;
        this.spot = spot;
        this.target = target;
        this.at = at;
        this.block = block;
        this.ship = ship;
        this.wearStruck = wearStruck;
        this.wearTouching = wearTouching;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The player whose storm it is: each strike lands within reach of one player. */
    public ServerPlayer getNear() {
        return near;
    }

    /** The random spot the strike started from; it hits the highest thing near it. */
    public Vec3 getSpot() {
        return spot;
    }

    public Target getTarget() {
        return target;
    }

    /** Where the bolt lands, in the world: the top of the block struck. */
    public Vec3 getAt() {
        return at;
    }

    /** The block struck: in the world, or in its ship's own space when {@link #getShip} is set. */
    public BlockPos getBlock() {
        return block;
    }

    /** The ship whose block is struck, by its id; null for the world. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** The wear stages the block struck takes (0 for a rod or a Monolith). */
    public int getWearStruck() {
        return wearStruck;
    }

    public void setWearStruck(int wearStruck) {
        this.wearStruck = Math.max(0, wearStruck);
    }

    /** The wear stages each block touching the one struck takes. */
    public int getWearTouching() {
        return wearTouching;
    }

    public void setWearTouching(int wearTouching) {
        this.wearTouching = Math.max(0, wearTouching);
    }
}
