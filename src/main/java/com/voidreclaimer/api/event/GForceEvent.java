package com.voidreclaimer.api.event;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * G-force is about to harm something (G-force, step 3; docs/design/plans.md, "G-force"), on the game bus and the server side, once a
 * tick while its held load is over the held limit or its reading over the instant limit. The harm is a share of a player's body's health
 * under its plating, or of a mob's most health (an entity with no health, such as a helper drone, counts as one point and breaks when
 * harmed); for a body, its frame wears first, then its other sections and its modules in a random order each tick, each down to half
 * its condition, then its health. Cancel it and this tick's harm is
 * dropped (health still owed from earlier ticks is taken as it comes due); {@link #setHarm change the harm} for a part or a seat that
 * softens G-force, using {@link #getHeldHarm} and {@link #getInstantHarm} to soften one kind and not the other.
 */
public final class GForceEvent extends Event implements ICancellableEvent {
    private final Entity entity;
    private final double reading;
    private final double load;
    private final double heldHarm;
    private final double instantHarm;
    private double harm;

    public GForceEvent(Entity entity, double reading, double load, double heldHarm, double instantHarm) {
        this.entity = entity;
        this.reading = reading;
        this.load = load;
        this.heldHarm = heldHarm;
        this.instantHarm = instantHarm;
        setHarm(heldHarm + instantHarm);
    }

    /** What feels it: a player's body, a mob, or an entity in {@code #void_reclaimer:feels_g_force} (helper drones). */
    public Entity getEntity() {
        return entity;
    }

    /** This tick's reading, in g, crashes included. */
    public double getReading() {
        return reading;
    }

    /** The held load, in g. */
    public double getLoad() {
        return load;
    }

    /** The share of the harm the rules gave for the held load over the held limit, whatever {@link #setHarm} has made of the total. */
    public double getHeldHarm() {
        return heldHarm;
    }

    /**
     * The share of the harm the rules gave for how the body moved this tick over the instant limit, whatever {@link #setHarm} has made of
     * the total. A body's crash is not in it: it is harmed once, through {@code BodyCrashEvent}, which wears the body the same way; nor is
     * a mob's landing, vanilla's fall to charge.
     */
    public double getInstantHarm() {
        return instantHarm;
    }

    /** The harm this tick, as a share of the health under the plating (a mob's most health): 1 is all of it. At first the held and the instant harm together. */
    public double getHarm() {
        return harm;
    }

    /** Sets the harm this tick; a value below 0, or that is not a number, is 0, and one past every double is the largest. */
    public void setHarm(double harm) {
        this.harm = harm > 0.0 ? Math.min(harm, Double.MAX_VALUE) : 0.0;
    }
}
