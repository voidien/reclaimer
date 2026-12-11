package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.blackhole.OrbitalComputerUpgrade;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.network.GravimeterPayload;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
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

    /** Whether {@code at} in {@code level} lies in the reach of the black hole whose pull it feels ({@link BlackHolePull#nearest}). */
    public static boolean inReach(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        return hole != null && at.distanceTo(hole.centre()) <= hole.reach();
    }
}
