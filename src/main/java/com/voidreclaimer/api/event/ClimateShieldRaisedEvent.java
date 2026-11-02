package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Fired on the game bus (server side) once, when the Climate Shield goes up over Earth: the end of Act III, and the way into what comes after. */
public class ClimateShieldRaisedEvent extends Event {
    private final ServerLevel level;

    public ClimateShieldRaisedEvent(ServerLevel level) {
        this.level = level;
    }

    public ServerLevel getLevel() {
        return level;
    }
}
