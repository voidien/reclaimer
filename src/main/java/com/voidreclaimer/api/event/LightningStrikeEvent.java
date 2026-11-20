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
 * flash, no wear, no harm. Change the wear, or what a body struck loses, to make the strike harder or softer; a rod or a raised Monolith
 * takes it with none.
 */
public final class LightningStrikeEvent extends Event implements ICancellableEvent {
    /** What the strike hits. A fixed set: these are the things a strike can find. */
    public enum Target {
        /** A block of the world, or of a ship ({@link #getShip}). */
        BLOCK,
        /** A lightning rod (`#void_reclaimer:lightning_rods`), on the ground or on a ship: it takes the strike, harmlessly. */
        ROD,
        /** A raised Monolith or Shield pylon: it takes the strike, harmlessly. */
        MONOLITH,
        /** A body in flight ({@link #getBody}): its section hit and its energy take a share, never below the last tenth. */
        BODY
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
    @Nullable
    private final ServerPlayer body;
    @Nullable
    private final String section;
    private float sectionLoss;
    private float energyLoss;

    public LightningStrikeEvent(ServerLevel level, ServerPlayer near, Vec3 spot, Target target, Vec3 at, BlockPos block, @Nullable UUID ship,
            int wearStruck, int wearTouching) {
        this(level, near, spot, target, at, block, ship, wearStruck, wearTouching, null, null, 0f, 0f);
    }

    public LightningStrikeEvent(ServerLevel level, ServerPlayer near, Vec3 spot, Target target, Vec3 at, BlockPos block, @Nullable UUID ship,
            int wearStruck, int wearTouching, @Nullable ServerPlayer body, @Nullable String section, float sectionLoss, float energyLoss) {
        this.body = body;
        this.section = section;
        this.sectionLoss = Math.max(0f, sectionLoss);
        this.energyLoss = Math.max(0f, energyLoss);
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

    /** The block struck: in the world, or in its ship's own space when {@link #getShip} is set; for a body, the block it is in. */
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

    /** The body struck, for {@link Target#BODY}; null otherwise. */
    @Nullable
    public ServerPlayer getBody() {
        return body;
    }

    /** The socket of the body's section hit, for {@link Target#BODY}; null otherwise, or for a body with no section. */
    @Nullable
    public String getSection() {
        return section;
    }

    /** The share of its condition the body's section hit loses (0.1 by default; less by its wear resistance), never below the last tenth. */
    public float getSectionLoss() {
        return sectionLoss;
    }

    public void setSectionLoss(float sectionLoss) {
        this.sectionLoss = Math.max(0f, sectionLoss);
    }

    /** The share of a full energy store the body struck loses (0.25 by default), never below the last tenth. */
    public float getEnergyLoss() {
        return energyLoss;
    }

    public void setEnergyLoss(float energyLoss) {
        this.energyLoss = Math.max(0f, energyLoss);
    }
}
