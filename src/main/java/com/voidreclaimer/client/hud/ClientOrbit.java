package com.voidreclaimer.client.hud;

import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitPlot;
import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the Orbital Computer reads for the body this tick (docs/design/plans.md, "The Orbital Computer"), shared by its panel
 * ({@link OrbitalComputerHudLine}), its dotted path and its burn mark: shown while a module carrying the upgrade works in the body
 * ({@link OrbitalComputer#fitted}) and the body flies in a black hole's reach in deep space ({@link ClientBlackHole}). The body's
 * own orbit, worked out here as its flight is; not at a Helm, where a ship's orbit waits on the server's word (PR (2)). Worked out once a
 * client tick.
 */
public final class ClientOrbit {
    /** The body's orbit: the hole as the computer sees it, where the body is, its velocity in blocks a second and its readout. */
    public record Reading(OrbitPlot.Hole hole, Vec3 at, Vec3 velocity, OrbitPlot.Readout readout) {
        /** Whether its path, if it does not come round, falls in to the edge rather than leaving the reach ({@link OrbitalComputerLines#fallsIn}). */
        public boolean fallsIn() {
            boolean outbound = velocity.dot(at.subtract(hole.centre())) > 0.0;
            return OrbitalComputerLines.fallsIn(readout, outbound, hole.reach() - hole.edge());
        }
    }

    private static final PerTick<Reading> READING = new PerTick<>();

    private ClientOrbit() {}

    /** This tick's reading for {@code player}, or none while the computer shows nothing. */
    @Nullable
    public static Reading get(Player player) {
        return READING.get(player, () -> read(player));
    }

    @Nullable
    private static Reading read(Player player) {
        if (!ModDimensions.isDeepSpace(player.level()) || player instanceof LocalPlayer local && ClientPilotController.isPiloting(local)) {
            return null;
        }
        BlackHoleNearPayload near = ClientBlackHole.get();
        Vec3 centre = new Vec3(near.x(), near.y(), near.z());
        Vec3 at = player.getBoundingBox().getCenter();
        if (!shows(near.edge(), near.reach(), at.distanceTo(centre)) || !OrbitalComputer.fitted(player)) {
            return null;
        }
        double perSecond = FlightStats.TICKS_PER_SECOND;
        OrbitPlot.Hole hole = new OrbitPlot.Hole(centre, near.strength(), near.edge(), near.reach());
        Vec3 velocity = player.getDeltaMovement().scale(perSecond);
        return new Reading(hole, at, velocity, OrbitPlot.readout(hole, at, velocity, Handling.of(player).acceleration() * perSecond * perSecond));
    }

    /** Whether the computer shows for a body {@code distance} blocks from a black hole's middle: in its reach, and a hole near at all. */
    static boolean shows(double edge, double reach, double distance) {
        return edge > 0.0 && distance <= reach;
    }
}
