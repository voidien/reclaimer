package com.voidreclaimer.client.hud;

import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitPlot;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the Orbital Computer reads for the body this tick (docs/design/plans.md, "The Orbital Computer"), shared by its panel
 * ({@link OrbitalComputerHudLine}), its dotted path and its burn mark: shown while a module carrying the upgrade works in the body
 * ({@link OrbitalComputer#fitted}) and the body flies in a black hole's reach in deep space ({@link ClientBlackHole}), or, away from one, in a big rock's natural gravity
 * ({@code space/NaturalFields}). It reads the vessel the player rides, a Helm's seat, a seat, a deck or a frame, from the orbit the
 * server last sent ({@link GravimeterLayer#vessel}; the owner's answer {@code n1211b-orbq-whom}), its middle and velocity taken from this
 * game's own copy of the vessel so the path starts where the vessel is (orbit-ship, {@link #moving}), else the body's own orbit, worked
 * out here as its flight is, never at a Helm. Worked out once a client tick.
 */
public final class ClientOrbit {
    /**
     * The body's or the ridden vessel's orbit: the black hole or the big rock it goes round as the computer sees it (one of them, the
     * other null), where it is, its velocity in blocks a second, its readout, and whether it is a vessel's ({@code ship}).
     */
    public record Reading(@Nullable OrbitPlot.Hole hole, @Nullable OrbitPlot.Rock rock, Vec3 at, Vec3 velocity, OrbitPlot.Readout readout,
                          boolean ship) {
        /**
         * Whether its burn hint gives a time: a body's does; a vessel's gives the speed to add and the mark only, its thrust not being
         * modelled (the owner's answer {@code n1211b-orbq-ship-burn}).
         */
        public boolean burnTime() {
            return !ship;
        }

        /** Whether it goes round a rock, whose words say "the rock" where a hole's say "the edge". */
        public boolean aroundRock() {
            return rock != null;
        }

        /** The predicted path: about {@code points} points of a hole's conic, or a rock's run. */
        public OrbitPlot.Path path(int points) {
            return hole != null ? OrbitPlot.path(hole, at, velocity, points) : OrbitPlot.path(rock, at, velocity);
        }

        /** Whether its path, if it does not come round, falls in to the edge or the rock rather than leaving the reach ({@link OrbitalComputerLines#fallsIn}). */
        public boolean fallsIn() {
            Vec3 centre = hole != null ? hole.centre() : rock.centre();
            double reachOff = hole != null ? hole.reach() - hole.edge() : rock.reach() - rock.radius();
            boolean outbound = velocity.dot(at.subtract(centre)) > 0.0;
            return OrbitalComputerLines.fallsIn(readout, outbound, reachOff);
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
        if (!ModDimensions.isDeepSpace(player.level())) {
            return null;
        }
        Optional<GravimeterPayload.Vessel> vessel = GravimeterLayer.vessel();
        if (vessel.isPresent()) {
            return OrbitalComputer.fitted(player) ? ofVessel(live(vessel.get(), player)) : null;
        }
        if (player instanceof LocalPlayer local && ClientPilotController.isPiloting(local)) {
            return null;
        }
        BlackHoleNearPayload near = ClientBlackHole.get();
        Vec3 centre = new Vec3(near.x(), near.y(), near.z());
        Vec3 at = player.getBoundingBox().getCenter();
        boolean nearHole = shows(near.edge(), near.reach(), at.distanceTo(centre));
        OrbitPlot.Rock rock = nearHole ? null : Handling.felt(player);
        if (!nearHole && rock == null || !OrbitalComputer.fitted(player)) {
            return null;
        }
        double perSecond = FlightStats.TICKS_PER_SECOND;
        Vec3 velocity = player.getDeltaMovement().scale(perSecond);
        double thrust = Handling.of(player).acceleration() * perSecond * perSecond;
        if (rock != null) {
            return new Reading(null, rock, at, velocity, OrbitPlot.readout(rock, at, velocity, thrust), false);
        }
        OrbitPlot.Hole hole = new OrbitPlot.Hole(centre, near.strength(), near.edge(), near.reach());
        return new Reading(hole, null, at, velocity, OrbitPlot.readout(hole, at, velocity, thrust), false);
    }

    /**
     * The reading of a ridden vessel's orbit as the server sent it, round a black hole or a big rock. Its thrust is not modelled ({@code n1211b-orbq-ship-burn}), so it is
     * read as boundless: no burn time, and its point of no return at the edge, so its only red row is a path that meets the edge.
     */
    static Reading ofVessel(GravimeterPayload.Vessel vessel) {
        OrbitPlot.Readout readout = vessel.hole() != null
                ? OrbitPlot.readout(vessel.hole(), vessel.at(), vessel.velocity(), Double.POSITIVE_INFINITY)
                : OrbitPlot.readout(vessel.rock(), vessel.at(), vessel.velocity(), Double.POSITIVE_INFINITY);
        return new Reading(vessel.hole(), vessel.rock(), vessel.at(), vessel.velocity(), readout, true);
    }

    /**
     * The sent orbit of the vessel {@code player} rides with its middle and velocity as this game sees it now: the hole or rock is the
     * server's, sent at most once a second, but a fast vessel moves far in that second, so its path would start behind it. The sent
     * motion stays when this game has no copy of the vessel.
     */
    private static GravimeterPayload.Vessel live(GravimeterPayload.Vessel sent, Player player) {
        SubLevel ship = BlackHoleShips.vesselOf(player);
        if (!(ship instanceof ClientSubLevel seen) || seen.isRemoved()) {
            return sent;
        }
        return moving(sent, position(seen.logicalPose()), position(seen.lastPose()));
    }

    private static Vec3 position(Pose3dc pose) {
        return new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
    }

    /**
     * The sent vessel orbit {@code sent} moved to where the vessel's middle is this tick ({@code now}), its velocity in blocks a second
     * from where it was the tick before ({@code then}): the same middle the server reads ({@code logicalPose().position()}). With no
     * {@code now} the sent one stays; a middle that did not move this tick (just loaded, or the server's poses late) keeps the sent
     * velocity rather than reading a stop. Pure.
     */
    static GravimeterPayload.Vessel moving(GravimeterPayload.Vessel sent, @Nullable Vec3 now, @Nullable Vec3 then) {
        if (now == null) {
            return sent;
        }
        Vec3 velocity = then == null || then.equals(now) ? sent.velocity() : now.subtract(then).scale(FlightStats.TICKS_PER_SECOND);
        return new GravimeterPayload.Vessel(sent.hole(), sent.rock(), now, velocity);
    }

    /** Whether the computer shows for a body {@code distance} blocks from a black hole's middle: in its reach, and a hole near at all. */
    static boolean shows(double edge, double reach, double distance) {
        return edge > 0.0 && distance <= reach;
    }
}
