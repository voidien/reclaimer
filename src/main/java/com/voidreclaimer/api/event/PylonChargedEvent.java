package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Fired on the game bus (server side) once, when a Climate Shield pylon is fully charged. When the fourth is, the Shield goes up. */
public class PylonChargedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos pos;

    public PylonChargedEvent(ServerLevel level, BlockPos pos) {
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
