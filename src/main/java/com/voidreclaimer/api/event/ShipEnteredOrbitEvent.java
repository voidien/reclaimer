package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A vessel came into orbit round a black hole, on the game bus and the server side: the server's standing for it
 * ({@link com.voidreclaimer.api.blackhole.VesselStanding}) turned to in orbit, after {@code blackHoles.orbitEnterSeconds} of looks a second
 * in a row judged it bound, its closest pass outside the black hole's inner band and its farthest inside its reach (black holes Phase 5).
 * Told only: it cannot be cancelled, and the standing is the server's whatever a handler does. The orbit's numbers are those of the look
 * that counted it in. The vessel is named by Sable's id for it, so no Sable type is needed. Each one is followed by a
 * {@link ShipLeftOrbitEvent} when the standing leaves orbit, the vessel is removed or unloaded, or the server's black holes are switched
 * off. Not on a server's stop: a vessel still in orbit then is told of no leaving, and is told it entered again about
 * {@code orbitEnterSeconds} after the next start, as it is after an unload; count a vessel's first orbit, not how often it entered. The
 * pairing is the bus's: a handler that throws stops the handlers after it from hearing that one event. Both events are told after the look
 * that made them has walked its vessels, so a handler may remove or make a vessel.
 */
public final class ShipEnteredOrbitEvent extends Event {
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

    public ShipEnteredOrbitEvent(ServerLevel level, UUID ship, @Nullable String name, ResourceLocation kind, Vec3 centre, double edge, double periapsis, double apoapsis,
            double period, double eccentricity) {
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
}
