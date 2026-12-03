package com.voidreclaimer.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.StationHeart;
import com.voidreclaimer.station.Stations;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Which grid the Control Panel lists for a player: the ship or station it is on or seated at, by the one rule flight's frame uses
 * ({@link Aboard#shipOf}). A player driving a linked shell is at the shell, so the shell's ship is its grid (the owner's answer
 * {@code cp-shell-grid}). A player held in the world's own frame on a ship's deck it rides (an airship under world gravity) is on no ship
 * by that rule, which flight keeps, yet its grid is that deck's ship ({@link Holds#vesselOf}; the owner's answer
 * {@code n1203s-grid-world-frame-deck}). A loose rock is no grid ({@code cp-rocks}): a rock the ship holds is listed with the ship's rows instead. Off any
 * ship (a loose rock counts as none), the grid is the nearest station still standing in the world whose heart is within
 * {@code station.range} blocks ({@code cp-no-ship}); a station assembled as a ship is a grid only by the ship rule.
 */
public final class Grids {
    private Grids() {}

    /**
     * A grid: the level it is in, and either the ship (a station is a ship too) whose blocks it lists or, for a station still standing
     * in the world, its heart, from which {@link GridCensus} walks its blocks. Exactly one of the two is set.
     */
    public record GridRef(ServerLevel level, @Nullable ServerSubLevel ship, @Nullable StationHeart heart) {
        public GridRef {
            if ((ship == null) == (heart == null)) {
                throw new IllegalArgumentException("a grid is a ship or a world station's heart, not both or neither");
            }
        }

        /** A ship's grid. */
        public GridRef(ServerLevel level, ServerSubLevel ship) {
            this(level, ship, null);
        }

        /** A world-standing station's grid. */
        public GridRef(ServerLevel level, StationHeart heart) {
            this(level, null, heart);
        }
    }

    /**
     * The grid {@code player} is on or seated at ({@link Aboard#shipOf}), else, when that gives no ship that can be a grid (none, a
     * removed one or a loose rock), the deck it rides held in the world's frame ({@link Holds#vesselOf}), else the world station beside
     * it, or null when it has none. Loads nothing.
     */
    @Nullable
    public static GridRef of(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return null;
        }
        SubLevel on = Aboard.shipOf(player);
        if (!isGridShip(on)) {
            // Held in the world's frame on a deck it rides: flight's rule says no ship (or Sable names a rock that brushed it), the grid
            // takes the deck (n1203s-grid-world-frame-deck).
            on = Holds.vesselOf(player);
        }
        if (isGridShip(on)) {
            return new GridRef(level, (ServerSubLevel) on);
        }
        StationHeart heart = nearestWorldStation(player);
        return heart == null ? null : new GridRef(level, heart);
    }

    /** Whether {@code on} can be a grid: a server ship, not removed and not a loose rock ({@link RockJoints#isRock}). */
    public static boolean isGridShip(@Nullable SubLevel on) {
        return on instanceof ServerSubLevel ship && !ship.isRemoved() && !RockJoints.isRock(ship);
    }

    /**
     * The loaded heart nearest {@code player} of a station still standing in the world (not assembled), in its level and within
     * {@code station.range} blocks of its block's centre, or null for none; on a tie of distance, the lower block position. Reads only
     * the hearts already loaded ({@link Stations#hearts}).
     */
    @Nullable
    public static StationHeart nearestWorldStation(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return null;
        }
        double range = Config.STATION_RANGE.get();
        return Stations.hearts(level).stream()
                .filter(heart -> heart.ship() == null && heart.worldSpot().distanceToSqr(player.position()) <= range * range)
                .min(Comparator.<StationHeart>comparingDouble(heart -> heart.worldSpot().distanceToSqr(player.position()))
                        .thenComparing(StationHeart::getBlockPos))
                .orElse(null);
    }
}
