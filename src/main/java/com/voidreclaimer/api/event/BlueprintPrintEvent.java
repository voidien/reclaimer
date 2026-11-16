package com.voidreclaimer.api.event;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * One cell of a deployed schematic (a blueprint, or any Create schematic) is about to be printed, by a Blueprint Printer or by a player's
 * Nanite Swarm. Cancel it and that cell is left as it is and nothing is paid for it; the printer or the Swarm goes on to the next cell. NeoForge's
 * own block place event follows for a cell that is printed, so a protection mod stops it there too.
 */
public class BlueprintPrintEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos at;
    private final BlockState state;
    @Nullable
    private final BlockPos printer;
    @Nullable
    private final ServerPlayer player;

    public BlueprintPrintEvent(ServerLevel level, BlockPos at, BlockState state, @Nullable BlockPos printer, @Nullable ServerPlayer player) {
        this.level = level;
        this.at = at;
        this.state = state;
        this.printer = printer;
        this.player = player;
    }

    public ServerLevel level() {
        return level;
    }

    /** Where the cell is, in the world. */
    public BlockPos at() {
        return at;
    }

    /** The block the schematic wants there, already turned and mirrored as it was deployed. */
    public BlockState state() {
        return state;
    }

    /** The Blueprint Printer printing it, or null when a player's Nanite Swarm is. */
    @Nullable
    public BlockPos printer() {
        return printer;
    }

    /** The player whose Nanite Swarm is printing it, or null when a Blueprint Printer is. */
    @Nullable
    public ServerPlayer player() {
        return player;
    }
}
