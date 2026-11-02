package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Fired on the game bus (server side) once, when the last block of a Data Monolith's shape goes in and it starts to call villagers. */
public class MonolithRaisedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;

    public MonolithRaisedEvent(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
    }

    public ServerLevel getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }
}
