package com.voidreclaimer.api.body;

/**
 * Handling stats of the AI's body, part of its {@code BodyStats}. Forces are in blocks/tick² per unit mass, so
 * acceleration = force / mass. A player's current handling, with any burn in progress, is {@code flight.Handling.of(player)}.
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
