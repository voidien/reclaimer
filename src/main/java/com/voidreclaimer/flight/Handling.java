package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.world.entity.player.Player;

/** A player's current handling. Kept here, not on {@link FlightStats}, since the api jar holds that record and none of the game. */
public final class Handling {
    private Handling() {
    }

    /**
     * Current handling for a player, from the assembled body and any burn in progress (both sides; the client has the synced body). A flown
     * drone's body goes no faster than the drone itself ({@link DroneSpeed}), burn or not.
     */
    public static FlightStats of(Player player) {
        FlightStats stats = Bodies.stats(player).flight();
        float factor = player.getData(ModAttachments.AFTERBURNER).speedFactor();
        FlightStats burned = factor > 1f ? new FlightStats(stats.mass(), stats.thrust(), stats.brakeForce(), stats.maxSpeed() * factor,
                stats.sideBrakeForce(), stats.sideThrust()) : stats;
        return BodyRules.droneBody(Bodies.data(player)) ? FlightPhysics.capTopSpeed(burned, DroneSpeed.of(player)) : burned;
    }

    /** The body's own handling with no burn, as the body panel shows it: a flown drone's body still capped at the drone's speed, as in {@link #of}. */
    public static FlightStats unburned(Player player) {
        FlightStats stats = Bodies.stats(player).flight();
        return BodyRules.droneBody(Bodies.data(player)) ? FlightPhysics.capTopSpeed(stats, DroneSpeed.of(player)) : stats;
    }
}
