package com.voidreclaimer.api.event;

import com.voidreclaimer.api.milestone.Milestone;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** A Monolith has finished decoding a log. Cancel it and the Data Core or shards stay, and the decode starts again. */
public class RelicLogDecodedEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos monolith;
    private final ResourceLocation kind;
    private final ResourceKey<Milestone> log;

    public RelicLogDecodedEvent(ServerLevel level, BlockPos monolith, ResourceLocation kind, ResourceKey<Milestone> log) {
        this.level = level;
        this.monolith = monolith;
        this.kind = kind;
        this.log = log;
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos monolith() {
        return monolith;
    }

    public ResourceLocation kind() {
        return kind;
    }

    /** The milestone that holds the log. */
    public ResourceKey<Milestone> log() {
        return log;
    }
}
