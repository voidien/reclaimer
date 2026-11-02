package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Fired on the game bus (server side) once, when the last sector of ruined Earth is restored, right after its
 * {@link SectorRestoredEvent}. It marks the end of the planet's story, for an addon that wants its own ending. The debug
 * command that sets the sector map does not fire it.
 */
public class PlanetRestoredEvent extends Event {
    private final ServerLevel level;

    public PlanetRestoredEvent(ServerLevel level) {
        this.level = level;
    }

    public ServerLevel getLevel() {
        return level;
    }
}
