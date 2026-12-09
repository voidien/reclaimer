package com.voidreclaimer.api.event;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Swarm satellites have worn out (the config {@code dyson.satelliteLifeTicks} after their launch), on the game bus and the server side,
 * told only: once for each launch that wore, oldest first, the satellites a launch line sent up within the same minute counting as one.
 * It comes after the Dyson Sphere has changed, so {@code DysonSphereData.of(level)} reads the live count without them. Wearing out
 * lowers the live count and never the tier reached: the tier, and every unlock it gave, stays.
 */
public class SatellitesWornEvent extends Event {
    private final ServerLevel level;
    private final long launchTick;
    private final long count;
    private final long satellitesLeft;

    public SatellitesWornEvent(ServerLevel level, long launchTick, long count, long satellitesLeft) {
        this.level = level;
        this.launchTick = launchTick;
        this.count = count;
        this.satellitesLeft = satellitesLeft;
    }

    /** The deep space level, which holds the sphere. */
    public ServerLevel getLevel() {
        return level;
    }

    /** The level's game time the launch went up at (the first of its minute). */
    public long getLaunchTick() {
        return launchTick;
    }

    /** How many satellites of the launch wore out: all of them. */
    public long getCount() {
        return count;
    }

    /** The live satellites left in the swarm, after every launch worn at this time is gone. */
    public long getSatellitesLeft() {
        return satellitesLeft;
    }
}
