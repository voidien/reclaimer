package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** A Probe Launcher is about to fire. Cancel it and nothing is spent, and the launcher reports {@code refused}. */
public class ProbeFiredEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos launcher;
    private final ItemStack payload;
    private final BlockPos target;

    public ProbeFiredEvent(ServerLevel level, BlockPos launcher, ItemStack payload, BlockPos target) {
        this.level = level;
        this.launcher = launcher;
        this.payload = payload;
        this.target = target;
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos launcher() {
        return launcher;
    }

    /** What it is about to send. A copy: changing it changes nothing. */
    public ItemStack payload() {
        return payload;
    }

    public BlockPos target() {
        return target;
    }
}
