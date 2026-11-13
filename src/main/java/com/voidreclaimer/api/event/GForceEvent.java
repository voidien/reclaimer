package com.voidreclaimer.api.event;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * G-force is about to harm something (G-force, step 3; docs/design/plans.md, "G-force"), on the game bus and the server side, once a
 * tick while its held load is over the held limit or its reading over the instant limit. The harm is a share of the body's health under
 * its plating; for a body, its frame wears first, then its other sections at random, then its health. Cancel it and nothing is harmed
 * this tick; {@link #setHarm change the harm} for a part or a seat that softens G-force.
 */
public final class GForceEvent extends Event implements ICancellableEvent {
    private final Entity entity;
    private final double reading;
    private final double load;
    private double harm;

    public GForceEvent(Entity entity, double reading, double load, double harm) {
        this.entity = entity;
        this.reading = reading;
        this.load = load;
        this.harm = harm;
    }

    /** What feels it: a player's body. */
    public Entity getEntity() {
        return entity;
    }

    /** This tick's reading, in g. */
    public double getReading() {
        return reading;
    }

    /** The held load, in g. */
    public double getLoad() {
        return load;
    }

    /** The harm this tick, as a share of the health under the plating: 1 is all of it. */
    public double getHarm() {
        return harm;
    }

    /** Sets the harm this tick; a value below 0, or that is not a number, is 0. */
    public void setHarm(double harm) {
        this.harm = Double.isFinite(harm) && harm > 0.0 ? harm : 0.0;
    }
}
