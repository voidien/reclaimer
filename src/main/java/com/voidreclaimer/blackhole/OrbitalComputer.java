package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.blackhole.OrbitalComputerUpgrade;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.network.GravimeterPayload;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.NaturalFields;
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
     * The orbit of the vessel {@code player} is aboard ({@link BlackHoleShips#vesselOf}: the Helm's seat, a seat or a deck, a frame), as
     * {@link BlackHoleOrbits#plot} last judged it; none while aboard none, or the vessel is in no black hole's reach or not judged yet.
     */
    public static Optional<GravimeterPayload.Vessel> vessel(ServerPlayer player) {
        if (!(BlackHoleShips.vesselOf(player) instanceof ServerSubLevel ship) || ship.isRemoved()) {
            return Optional.empty();
        }
        BlackHoleOrbits.Plot plot = BlackHoleOrbits.plot(player.serverLevel(), ship.getUniqueId());
        return plot == null ? Optional.empty() : Optional.of(new GravimeterPayload.Vessel(plot.hole(), plot.at(), plot.velocity()));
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
