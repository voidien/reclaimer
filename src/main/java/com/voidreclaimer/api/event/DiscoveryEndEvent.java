package com.voidreclaimer.api.event;

import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** A discovery's run has ended, at its end tick or by command, on the game bus and the server side, after its type's own end. */
public class DiscoveryEndEvent extends Event {
    private final ServerLevel level;
    private final DiscoveryRun run;
    private final Discovery entry;

    public DiscoveryEndEvent(ServerLevel level, DiscoveryRun run, Discovery entry) {
        this.level = level;
        this.run = run;
        this.entry = entry;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The run as it ended: its entry's id, times, spot, seed and state. */
    public DiscoveryRun getRun() {
        return run;
    }

    public Discovery getEntry() {
        return entry;
    }
}
