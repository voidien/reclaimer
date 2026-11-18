package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A block that wears ({@code api.blockwear.BlockWearStage}) is about to wear, on the game bus and the server side. Cancel it and the block
 * stays as it is; change {@link #setStages} to wear it more or less (0 or less wears nothing). Worn past failing, it breaks. A listener
 * that changes the block itself (breaks it, swaps it) takes over: the wear is then dropped, as if cancelled. A handler that throws is
 * logged once and the block wears as if no addon had answered.
 */
public final class BlockWearEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockState state;
    private final ResourceLocation cause;
    private int stages;

    public BlockWearEvent(ServerLevel level, BlockPos pos, BlockState state, ResourceLocation cause, int stages) {
        this.level = level;
        this.pos = pos;
        this.state = state;
        this.cause = cause;
        this.stages = stages;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block; on a vessel, in the vessel's own coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    /** The block as it is now, before it wears. */
    public BlockState getState() {
        return state;
    }

    /** What wears it: one of {@code BlockWearStage}'s causes, or an addon's own id. */
    public ResourceLocation getCause() {
        return cause;
    }

    /** How many stages it wears by. */
    public int getStages() {
        return stages;
    }

    public void setStages(int stages) {
        this.stages = stages;
    }
}
