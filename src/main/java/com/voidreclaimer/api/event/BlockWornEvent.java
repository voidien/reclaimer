package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;

/**
 * A block that wears ({@code api.blockwear.BlockWearStage}) has worn, on the game bus and the server side, told only: what came of the
 * {@link BlockWearEvent} that asked. It is told for a wear that changed the block, to a worse stage or to {@link #isBroken broken}, and
 * for nothing else: not for a wear an addon cancelled, one of no stages, a block that does not wear, or a block an addon changed itself.
 * It comes after the block has changed, so a listener reads the new state from the level. A handler that throws is logged once and the
 * wear goes on.
 */
public final class BlockWornEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;
    private final BlockState state;
    private final ResourceLocation cause;
    @Nullable
    private final UUID ship;
    private final int from;
    private final int to;

    public BlockWornEvent(ServerLevel level, BlockPos pos, BlockState state, ResourceLocation cause, @Nullable UUID ship, int from, int to) {
        this.level = level;
        this.pos = pos;
        this.state = state;
        this.cause = cause;
        this.ship = ship;
        this.from = from;
        this.to = to;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The block; on a vessel, in the vessel's own coordinates. */
    public BlockPos getPos() {
        return pos;
    }

    /** The block as it was before it wore. */
    public BlockState getState() {
        return state;
    }

    /** What wore it: one of {@code BlockWearStage}'s causes, or an addon's own id. */
    public ResourceLocation getCause() {
        return cause;
    }

    /** The vessel the block is on, by Sable's id for it, or null when it is in the normal world. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** The stage it was at: {@code BlockWearStage.WHOLE} to {@code FAILING}. */
    public int getFrom() {
        return from;
    }

    /** The stage it is at now: worse than {@link #getFrom}, or {@code BlockWearStage.BROKEN} when it was worn past failing and broke. */
    public int getTo() {
        return to;
    }

    /** Whether it broke: it was worn past failing, and left its ghost if it was aboard a vessel. */
    public boolean isBroken() {
        return to == com.voidreclaimer.api.blockwear.BlockWearStage.BROKEN;
    }
}
