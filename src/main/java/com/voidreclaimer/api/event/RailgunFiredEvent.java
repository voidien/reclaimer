package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** A Cargo Railgun is about to fire. Cancel it and nothing is spent, and it reports {@code refused}. */
public class RailgunFiredEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos railgun;
    private final BlockPos catcher;
    private final int stacks;

    public RailgunFiredEvent(ServerLevel level, BlockPos railgun, BlockPos catcher, int stacks) {
        this.level = level;
        this.railgun = railgun;
        this.catcher = catcher;
        this.stacks = stacks;
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos railgun() {
        return railgun;
    }

    public BlockPos catcher() {
        return catcher;
    }

    /** How many stacks it would send. */
    public int stacks() {
        return stacks;
    }
}
