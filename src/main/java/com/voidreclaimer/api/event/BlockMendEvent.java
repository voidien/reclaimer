package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A worn block ({@code api.blockwear.BlockWearStage}) is about to be mended, on the game bus and the server side: the Nanite Swarm's
 * mend (cause {@code void_reclaimer:swarm}), a helper drone's repair job (cause {@code void_reclaimer:drone}), or an addon's own. Cancel it
 * and the block stays as worn as it is: the Swarm takes nothing for it, and a drone gives back the dust it paid and leaves the block a while; change {@link #setStages} to mend it more or less (0 or less mends nothing; never past whole). A listener that changes
 * the block itself takes over: the mend is then dropped, as if cancelled. A handler that throws is logged once and the block is mended as
 * if no addon had answered.
 */
public final class BlockMendEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockState state;
    private final ResourceLocation cause;
    private int stages;

    public BlockMendEvent(ServerLevel level, BlockPos pos, BlockState state, ResourceLocation cause, int stages) {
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

    /** The block as it is now, before it is mended. */
    public BlockState getState() {
        return state;
    }

    /** What mends it: {@code BlockWearStage.SWARM}, or an addon's own id. */
    public ResourceLocation getCause() {
        return cause;
    }

    /** How many stages it is mended by. */
    public int getStages() {
        return stages;
    }

    public void setStages(int stages) {
        this.stages = stages;
    }
}
