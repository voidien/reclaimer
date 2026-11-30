package com.voidreclaimer.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Something crossed a black hole's edge, on the game bus and the server side, before the edge takes it: a body (the main one or a shell
 * being flown) is then killed by {@code void_reclaimer:black_hole}, which leaves no wreck ({@code #void_reclaimer:leaves_no_wreck}); so
 * is a loose living thing (a mob, a parked shell, a wreck), which then drops nothing, no loot and no XP, and any other loose thing (an
 * item, XP, a helper drone, an addon's entity) is removed with all it holds. What {@code #void_reclaimer:black_hole_ignores} names fires
 * none.
 * Fired each tick the entity is inside the edge, as well as the tick its path crosses it. Cancel it and the edge leaves it alone this
 * tick (an addon's shield, a scripted rescue); nothing else changes, so it is asked again the next tick while it is still inside. Also
 * fired for each player and each other thing aboard a vessel the edge takes ({@link ShipCrossedBlackHoleEvent}), wherever they are,
 * once they are off it: cancelled, they are left where they were, with no ship. Nothing aboard a vessel (seated, standing, riding or held
 * in its frame) fires one for its own crossing: the vessel's decides. Fired too, once and away from the edge, for a player back at login
 * whose vessel the edge took while they were logged out aboard it ({@code blackhole/CrewAway}), with the black hole as it was then: that
 * one is not asked again, as their line is gone before it is asked, so a cancel leaves them alive where they logged in, with no ship.
 */
public final class BlackHoleCrossedEvent extends Event implements ICancellableEvent {
    private final Entity entity;
    private final ResourceLocation kind;
    private final Vec3 centre;
    private final double edge;

    public BlackHoleCrossedEvent(Entity entity, ResourceLocation kind, Vec3 centre, double edge) {
        this.entity = entity;
        this.kind = kind;
        this.centre = centre;
        this.edge = edge;
    }

    /** What crossed: a player's body (the main one or a shell they fly), or any other entity in deep space, loose or aboard a vessel the edge took. */
    public Entity getEntity() {
        return entity;
    }

    /** The black hole's kind, an id of the {@code void_reclaimer:black_hole_kind} registry. */
    public ResourceLocation getKind() {
        return kind;
    }

    /** The black hole's middle, in world coordinates. */
    public Vec3 getCentre() {
        return centre;
    }

    /** The edge's radius in blocks, which grows and shrinks with the black hole's mass. */
    public double getEdge() {
        return edge;
    }
}
