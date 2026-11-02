package com.voidreclaimer.flight;

import net.minecraft.world.entity.player.Player;

/**
 * Handling stats of the AI's body. Forces are in blocks/tick² per unit mass, so acceleration = force / mass.
 *
 * @param mass       total body mass
 * @param thrust     combined thruster force
 * @param brakeForce inertial dampener force
 * @param maxSpeed   top speed in blocks per tick
 * @param sideBrakeForce extra dampener force on drift off the nose while thrust is held
 * @param sideThrust     extra force on the side and vertical keys
 */
public record FlightStats(double mass, double thrust, double brakeForce, double maxSpeed, double sideBrakeForce, double sideThrust) {
    public static final double TICKS_PER_SECOND = 20.0;

    public FlightStats(double mass, double thrust, double brakeForce, double maxSpeed) {
        this(mass, thrust, brakeForce, maxSpeed, 0.0, 0.0);
    }

    /** Current handling for a player, from the assembled body and any burn in progress (both sides; the client has the synced body). */
    public static FlightStats of(Player player) {
        FlightStats stats = com.voidreclaimer.body.Bodies.stats(player).flight();
        float factor = player.getData(com.voidreclaimer.registry.ModAttachments.AFTERBURNER).speedFactor();
        return factor > 1f ? new FlightStats(stats.mass, stats.thrust, stats.brakeForce, stats.maxSpeed * factor, stats.sideBrakeForce, stats.sideThrust) : stats;
    }

    public double acceleration() {
        return thrust / mass;
    }

    public double brakeDeceleration() {
        return brakeForce / mass;
    }

    /** What trims drift off the nose while thrust is held: the dampener and whatever adds to it there. */
    public double sideBrakeDeceleration() {
        return (brakeForce + sideBrakeForce) / mass;
    }

    /** What the side and vertical keys get on top of {@link #acceleration()}. */
    public double sideAcceleration() {
        return sideThrust / mass;
    }
}
