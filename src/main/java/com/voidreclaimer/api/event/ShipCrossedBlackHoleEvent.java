package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A vessel crossed a black hole's edge, on the game bus and the server side, before the edge takes it: a ship, a station or a rock Sable
 * moves, whose middle is inside the edge or passed inside it since the last tick. A vessel found to have crossed while it was unloaded
 * (black holes Phase 5, the orbit catch-up) is asked once as it wakes, where it woke, away from the edge. It is then removed for good with every block and all
 * they hold, and each player aboard is taken as a body that crossed ({@link BlackHoleCrossedEvent}, asked for each). Fired each tick the
 * vessel stays inside, as well as the tick its path crosses. Cancel it and the edge leaves the vessel and its crew alone this tick (an
 * addon's shield, a scripted rescue), even crew inside the edge themselves: aboard, a body's own crossing does not count; it is asked again the next tick while the vessel is still inside. The vessel is named by Sable's id
 * for it, so no Sable type is needed. Its crew are the players aboard and those back from a logout aboard it and not aboard again yet; each
 * player logged out aboard it is taken at their next login instead ({@code blackhole/CrewAway}), unless it is cancelled.
 */
public final class ShipCrossedBlackHoleEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final UUID ship;
    @Nullable
    private final String name;
    private final ResourceLocation kind;
    private final Vec3 centre;
    private final double edge;

    public ShipCrossedBlackHoleEvent(ServerLevel level, UUID ship, @Nullable String name, ResourceLocation kind, Vec3 centre, double edge) {
        this.level = level;
        this.ship = ship;
        this.name = name;
        this.kind = kind;
        this.centre = centre;
        this.edge = edge;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The vessel, by Sable's id for it. */
    public UUID getShip() {
        return ship;
    }

    /** The vessel's name, or null for one never named. */
    @Nullable
    public String getName() {
        return name;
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
