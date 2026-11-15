package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.world.entity.player.Player;

/** A player's current handling. Kept here, not on {@link FlightStats}, since the api jar holds that record and none of the game. */
public final class Handling {
    private Handling() {
    }

    /** Current handling for a player, from the assembled body and any burn in progress (both sides; the client has the synced body). */
    public static FlightStats of(Player player) {
        FlightStats stats = Bodies.stats(player).flight();
        float factor = player.getData(ModAttachments.AFTERBURNER).speedFactor();
        return factor > 1f ? new FlightStats(stats.mass(), stats.thrust(), stats.brakeForce(), stats.maxSpeed() * factor, stats.sideBrakeForce(),
                stats.sideThrust()) : stats;
    }
}
