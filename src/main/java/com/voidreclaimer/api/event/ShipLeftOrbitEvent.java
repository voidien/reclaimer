package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A vessel in orbit round a black hole left it, on the game bus and the server side: the server's standing for it
 * ({@link com.voidreclaimer.api.blackhole.VesselStanding}) is no longer in orbit (black holes Phase 5). Told only: it cannot be cancelled.
 * Fired once for each {@link ShipEnteredOrbitEvent}, with why ({@link #getReason}). The orbit's numbers are those of the look that let it
 * go; for {@link Reason#REMOVED} and {@link Reason#CROSSED}, and for {@link Reason#LEAVES_REACH} told as it left the reach or came into
 * another black hole's pull, those of the last look that saw it, round the black hole it orbited (its edge as that look saw it). The
 * vessel is named by Sable's id for it. While this is told, {@link com.voidreclaimer.api.blackhole.VesselStanding} no longer says it is in
 * orbit round that black hole.
 */
public final class ShipLeftOrbitEvent extends Event {
    /**
     * Why a vessel left its orbit. A fixed set: the ways the standing's rules let an orbit go (the owner's answers of 2026-11-29,
     * n1129d-bh5-reach and n1129d-bh5-hysteresis).
     */
    public enum Reason {
        /** Going too fast to come round: not bound, judged so {@code blackHoles.orbitLeaveSeconds} in a row. */
        UNBOUND,
        /** Its closest pass dips into the inner band, judged so {@code orbitLeaveSeconds} in a row; at once when it dips under the edge. */
        INNER_BAND,
        /** Its farthest pass lies past the reach, where the pull stops, judged so {@code orbitLeaveSeconds} in a row; or it left the reach, or came into another black hole's. */
        LEAVES_REACH,
        /** A Station Anchor aboard took hold of it. */
        HELD,
        /** It crossed the black hole's edge and was taken. */
        CROSSED,
        /** It was removed or unloaded, or the server's black holes were switched off: it is judged again, from the start, when it is back. */
        REMOVED
    }

    private final ServerLevel level;
    private final UUID ship;
    @Nullable
    private final String name;
    private final ResourceLocation kind;
    private final Vec3 centre;
    private final double edge;
    private final double periapsis;
    private final double apoapsis;
    private final double period;
    private final double eccentricity;
    private final Reason reason;

    public ShipLeftOrbitEvent(ServerLevel level, UUID ship, @Nullable String name, ResourceLocation kind, Vec3 centre, double edge, double periapsis, double apoapsis,
            double period, double eccentricity, Reason reason) {
        this.level = level;
        this.ship = ship;
        this.name = name;
        this.kind = kind;
        this.centre = centre;
        this.edge = edge;
        this.periapsis = periapsis;
        this.apoapsis = apoapsis;
        this.period = period;
        this.eccentricity = eccentricity;
        this.reason = reason;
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

    /** The edge's radius in blocks. */
    public double getEdge() {
        return edge;
    }

    /** The orbit's closest pass to the black hole's middle, in blocks, as it was judged at that look. */
    public double getPeriapsis() {
        return periapsis;
    }

    /** The orbit's farthest pass from the black hole's middle, in blocks; infinite for one not bound. */
    public double getApoapsis() {
        return apoapsis;
    }

    /** The time of one lap, in seconds; infinite for an orbit not bound. */
    public double getPeriod() {
        return period;
    }

    /** The orbit's eccentricity: 0 a circle, under 1 an ellipse, 1 or more not bound. */
    public double getEccentricity() {
        return eccentricity;
    }

    /** Why it left. */
    public Reason getReason() {
        return reason;
    }
}
