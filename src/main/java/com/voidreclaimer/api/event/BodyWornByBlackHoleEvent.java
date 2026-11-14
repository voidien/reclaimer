package com.voidreclaimer.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A black hole's inner band is about to wear a player's body, on the game bus and the server side, once a second while the body (the main
 * one or a shell being flown, loose or aboard a vessel) lies between the edge and its kind's {@code inner_band}. The amount is the share of
 * a new part's condition each section and module loses, before a section's wear resistance: {@code blackHoles.bodyWearPerSecond} at the
 * edge, less the shallower the body lies, none at the band's outer side. Change it with {@link #setAmount} (an addon's tidal shielding), or
 * cancel the event and the body is not worn this second. Thruster modules, and the last section that can still move the body, never wear
 * below 1% from it.
 */
public final class BodyWornByBlackHoleEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final ResourceLocation kind;
    private final Vec3 centre;
    private final double edge;
    private final double depth;
    private float amount;

    public BodyWornByBlackHoleEvent(ServerPlayer player, ResourceLocation kind, Vec3 centre, double edge, double depth, float amount) {
        this.player = player;
        this.kind = kind;
        this.centre = centre;
        this.edge = edge;
        this.depth = depth;
        this.amount = amount;
    }

    /** The player whose body is worn. */
    public ServerPlayer getPlayer() {
        return player;
    }

    /** The black hole's kind, an id of the {@code void_reclaimer:black_hole_kind} registry. */
    public ResourceLocation getKind() {
        return kind;
    }

    /** The black hole's middle, in world coordinates. */
    public Vec3 getCentre() {
        return centre;
    }

    /** The edge's radius in blocks. */
    public double getEdge() {
        return edge;
    }

    /** How deep in the band the body lies: 0 at its outer side, 1 at the edge. */
    public double getDepth() {
        return depth;
    }

    /** The wear each section and module takes this second, as a share of a new part's condition. */
    public float getAmount() {
        return amount;
    }

    /** Sets the wear this second; 0 or less wears nothing. */
    public void setAmount(float amount) {
        this.amount = amount;
    }
}
