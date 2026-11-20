package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A ship's hit is about to break a block, on the game bus and the server side, once for each block. Cancel it and the block stays. A block
 * that wears ({@code api.blockwear.BlockWearStage}) wears instead, through a {@link BlockWearEvent} with the cause {@code
 * void_reclaimer:crash}, and breaks only once worn past failing: {@link #getStages} says by how many stages the hit would wear it, and
 * {@link #isBreak} whether that breaks it, so a listener can tell a wear from a break.
 */
public final class ShipCrashEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final double speed;
    private final int stages;
    private final boolean breaks;

    public ShipCrashEvent(ServerLevel level, BlockPos pos, double speed, int stages, boolean breaks) {
        this.level = level;
        this.pos = pos;
        this.speed = speed;
        this.stages = stages;
        this.breaks = breaks;
    }

    /** A hit of a block that does not wear: no stages, and it breaks. */
    public ShipCrashEvent(ServerLevel level, BlockPos pos, double speed) {
        this(level, pos, speed, 0, true);
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block, on a ship in the ship's own coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    /** How fast it was hit, in blocks a second, along what hit it. */
    public double getSpeed() {
        return speed;
    }

    /**
     * By how many stages the hit would wear the block: none for a block that does not wear (it breaks outright), else at least one, and
     * at most one past {@code BlockWearStage.FAILING}. As the hit works it out, before a {@link BlockWearEvent} listener may change it.
     */
    public int getStages() {
        return stages;
    }

    /** Whether the hit breaks the block: it does not wear, or {@link #getStages} take it past failing. False when it wears and stays. */
    public boolean isBreak() {
        return breaks;
    }
}
