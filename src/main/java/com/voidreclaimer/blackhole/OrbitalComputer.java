package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.blackhole.OrbitalComputerUpgrade;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.network.GravimeterPayload;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.OrbitPlot;
import com.voidreclaimer.station.MassPull;
import com.voidreclaimer.station.MassRules;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import javax.annotation.Nullable;
import org.joml.Vector3d;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Orbital Computer, the Gravimeter's upgrade (the owner's answers on the Orbit Instrument Calls page, rows {@code n1211b-orb*}): what
 * the game asks of a body. The upgrade itself is a data component ({@link OrbitalComputerUpgrade}), never the Gravimeter item.
 */
public final class OrbitalComputer {
    private OrbitalComputer() {}

    /** Whether {@code player}'s body has a module carrying the Orbital Computer working (both sides). */
    public static boolean fitted(Player player) {
        return OrbitalComputerUpgrade.fitted(Bodies.data(player));
    }

    /**
     * The orbit of the vessel {@code player} is aboard ({@link BlackHoleShips#vesselOf}: the Helm's seat, a seat or a deck, a frame): round
     * a black hole, as {@link BlackHoleOrbits#plot} last judged it; else, its middle out of every black hole's reach, round the big rock
     * whose natural gravity holds its middle ({@link #rockOf}). None while aboard none, in a black hole's reach but not judged yet, or
     * neither.
     */
    public static Optional<GravimeterPayload.Vessel> vessel(ServerPlayer player) {
        if (!(BlackHoleShips.vesselOf(player) instanceof ServerSubLevel ship) || ship.isRemoved()) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        BlackHoleOrbits.Plot plot = BlackHoleOrbits.plot(level, ship.getUniqueId());
        if (plot != null) {
            return Optional.of(new GravimeterPayload.Vessel(plot.hole(), plot.at(), plot.velocity()));
        }
        Vector3d middle = ship.logicalPose().position();
        Vec3 at = new Vec3(middle.x, middle.y, middle.z);
        if (inReach(level, at)) {
            return Optional.empty();
        }
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        double kilograms = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        OrbitPlot.Rock rock = rockOf(NaturalFields.at(level, at), at, NaturalFields.rules().reach(), MassRules.share(MassPull.pulledKilograms(level, ship), kilograms));
        if (rock == null || handle == null || !handle.isValid()) {
            return Optional.empty();
        }
        Vector3d v = handle.getLinearVelocity(new Vector3d());
        return Optional.of(new GravimeterPayload.Vessel(rock, at, new Vec3(v.x, v.y, v.z)));
    }

    /**
     * The big rock a vessel whose middle is at {@code at} goes round, from the natural fields there ({@link NaturalFields#at}), as the
     * vessel feels it: the one {@link OrbitPlot#nearestRock} picks for a body (its field {@code reach} times the farthest its rock reaches), its pull times {@code share}, since a field pulls a vessel
     * only at its running Artificial Mass blocks ({@code station/MassPull}; {@link MassRules#share}, what they weigh over the vessel's
     * weight). None with no rock there or no share: a vessel without a running mass block is never pulled, so it has no orbit. Pure.
     */
    @Nullable
    public static OrbitPlot.Rock rockOf(List<GravityFields.Field> natural, Vec3 at, double reach, double share) {
        OrbitPlot.Rock rock = share > 0.0 ? OrbitPlot.nearestRock(natural, at, reach) : null;
        return rock == null ? null : rock.pulling(share);
    }

    /**
     * Whether a readout shows for a body whose centre is at {@code at} in {@code level} (the Orbital Computer PR 2, and PR 7's giant
     * rocks): it lies in a black hole's reach ({@link #inReach}), else a big rock's natural gravity holds it ({@link #rockHolds} of
     * {@link NaturalFields#at}). The server's side of {@link #shows}.
     */
    public static boolean readoutShows(ServerLevel level, Vec3 at) {
        boolean hole = inReach(level, at);
        return shows(hole, hole ? List.of() : NaturalFields.at(level, at));
    }

    /**
     * Whether a readout shows, from what is known where the body is (pure, both sides): in a black hole's reach ({@code inHoleReach}),
     * else a big rock's natural gravity holds it ({@link #rockHolds}, of the natural fields there).
     */
    public static boolean shows(boolean inHoleReach, List<GravityFields.Field> natural) {
        return inHoleReach || rockHolds(natural);
    }

    /** Whether one of {@code natural} (a level's natural fields at a spot, {@link NaturalFields#at}) is a big rock's: a point field with no box. */
    public static boolean rockHolds(List<GravityFields.Field> natural) {
        for (GravityFields.Field field : natural) {
            if (field.mode() == GravityMode.POINT && field.box() == null) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code at} in {@code level} lies in the reach of the black hole whose pull it feels ({@link BlackHolePull#nearest}). */
    public static boolean inReach(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        return hole != null && at.distanceTo(hole.centre()) <= hole.reach();
    }
}
