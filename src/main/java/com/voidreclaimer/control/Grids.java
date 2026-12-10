package com.voidreclaimer.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.RockJoints;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.StationHeart;
import com.voidreclaimer.station.Stations;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Which grid the Control Panel lists for a player: the ship or station it is on or seated at, by the one rule flight's frame uses
 * ({@link Aboard#shipOf}). A player driving a linked shell is at the shell, so the shell's ship is its grid (the owner's answer
 * {@code cp-shell-grid}). A player held in the world's own frame on a ship's deck it rides (an airship under world gravity) is on no ship
 * by that rule, which flight keeps, yet its grid is that deck's ship ({@link Holds#vesselOf}; the owner's answer
 * {@code n1203s-grid-world-frame-deck}). A loose rock is no grid ({@code cp-rocks}): a rock the ship holds is listed with the ship's rows instead,
 * and a player on a rock some ship holds now, by an Asteroid Tug or a Mag Clamp of its own, has that ship's grid ({@link #holderOf}; the
 * owner's answer {@code n1203s-grid-towed-rock}), while a rock no ship holds still gives none. A rock a world station holds is not read
 * here yet. A ship that is no rock, held by another ship's Mag Clamp (a shuttle a station's clamp holds; never a station), is listed under
 * the holder's grid ({@link GridCensus#heldShips}), but a player on it keeps its own ship's grid, as flight's rule gives it (row {@code
 * n1203s-grid-clamped-ship-stand}). Off any ship (a loose rock no ship holds counts as none), the grid is the nearest station still
 * standing in the world whose heart is within {@code station.range} blocks ({@code cp-no-ship}); a station assembled as a ship is a grid
 * only by the ship rule.
 */
public final class Grids {
    private Grids() {}

    /**
     * A grid: the level it is in, and either the ship (a station is a ship too) whose blocks it lists or, for a station still standing
     * in the world, its heart, from which {@link GridCensus} walks its blocks, and past them, when the walk met the heart's limit, the
     * carriers they touch and what those carriers reach ({@link CarrierWalk}, Grid part 2a). Exactly one of the two is set.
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
     * removed one or a loose rock), the deck it rides held in the world's frame ({@link Holds#vesselOf}), else, on a loose rock some ship
     * holds now ({@link #rockUnder}), that ship ({@link #holderOf}), else the world station beside it, or null when it has none. Loads
     * nothing.
     */
    @Nullable
    public static GridRef of(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return null;
        }
        SubLevel aboard = Aboard.shipOf(player);
        // Held in the world's frame on a deck it rides: flight's rule says no ship (or Sable names a rock that brushed it), the grid
        // takes the deck (n1203s-grid-world-frame-deck).
        SubLevel deck = isGridShip(aboard) ? null : Holds.vesselOf(player);
        SubLevel on = isGridShip(aboard) ? aboard : deck;
        if (!isGridShip(on)) {
            // On a loose rock: the ship that holds it, if one does (n1203s-grid-towed-rock).
            ServerSubLevel rock = rockOf(aboard, deck);
            on = rock == null ? null : holderOf(level, rock, player.position());
        }
        if (isGridShip(on)) {
            return new GridRef(level, (ServerSubLevel) on);
        }
        StationHeart heart = nearestWorldStation(player);
        return heart == null ? null : new GridRef(level, heart);
    }

    /**
     * The loose rock {@code player} is on when neither {@link Aboard#shipOf} nor the deck it rides held in the world's frame
     * ({@link Holds#vesselOf}) is a ship that can be a grid: the deck when it is a loose rock, else flight's ship when that is one; null
     * otherwise (on a grid ship, on a removed ship, or on none). The rock {@link #of} asks {@link #holderOf} about.
     */
    @Nullable
    public static ServerSubLevel rockUnder(ServerPlayer player) {
        SubLevel aboard = Aboard.shipOf(player);
        if (isGridShip(aboard)) {
            return null;
        }
        SubLevel deck = Holds.vesselOf(player);
        return isGridShip(deck) ? null : rockOf(aboard, deck);
    }

    @Nullable
    private static ServerSubLevel rockOf(@Nullable SubLevel aboard, @Nullable SubLevel deck) {
        ServerSubLevel rock = looseRock(deck);
        return rock != null ? rock : looseRock(aboard);
    }

    @Nullable
    private static ServerSubLevel looseRock(@Nullable SubLevel on) {
        return on instanceof ServerSubLevel ship && !ship.isRemoved() && RockJoints.isRock(ship) ? ship : null;
    }

    /**
     * The ship that holds the loose rock {@code rock} now, found the way the grid lists a held rock under its ship
     * ({@link GridCensus#heldRocks}): a loaded ship that can be a grid ({@link #isGridShip}) with an Asteroid Tug or a Mag Clamp among its
     * block entities, read from its loaded plot chunks ({@link Ships#entitiesOf}), whose joint holds {@code rock} now. When more than one
     * ship holds it, the one whose bounds lie nearest {@code near}, then the lower id; null when none does. The walk over the loaded ships
     * serves every ask in its level for the rest of the game tick, and is taken again as soon as a joint is made or dropped
     * ({@link RockJoints#changes}), so a write sent again and again costs one walk a tick, and a let-go is seen at once. Loads nothing.
     * Server thread only, as the census is.
     */
    @Nullable
    public static ServerSubLevel holderOf(ServerLevel level, ServerSubLevel rock, Vec3 near) {
        SubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships == null) {
            return null;
        }
        ServerSubLevel best = null;
        double bestDistance = Double.MAX_VALUE;
        for (UUID id : holders(level, ships).getOrDefault(rock.getUniqueId(), List.of())) {
            if (!(ships.getSubLevel(id) instanceof ServerSubLevel ship) || !isGridShip(ship)) {
                continue;
            }
            double distance = Aboard.distance(ship.boundingBox(), near);
            if (best == null || distance < bestDistance
                    || (distance == bestDistance && ship.getUniqueId().compareTo(best.getUniqueId()) < 0)) {
                best = ship;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Each level's last walk of who holds which rock: ids only, so a level dropped is not kept alive by its walk. */
    private static final Map<ServerLevel, HolderWalk> WALKS = new WeakHashMap<>();

    /** A walk taken at game tick {@code tick} after {@code changes} joins or drops: each held rock's id, the ids of the grid ships holding it. */
    private record HolderWalk(long tick, int changes, Map<UUID, List<UUID>> holders) {}

    /** How many walks of who holds which rock {@link #holderOf} has taken. */
    private static int walks;

    /** How many walks of who holds which rock {@link #holderOf} has taken since the server started: for the test that one walk serves a tick. */
    public static int holderWalks() {
        return walks;
    }

    private static Map<UUID, List<UUID>> holders(ServerLevel level, SubLevelContainer ships) {
        long now = level.getGameTime();
        int changes = RockJoints.changes();
        HolderWalk walk = WALKS.get(level);
        if (walk == null || walk.tick() != now || walk.changes() != changes) {
            Map<UUID, List<UUID>> holders = new HashMap<>();
            for (SubLevel any : ships.getAllSubLevels()) {
                if (any instanceof ServerSubLevel ship && isGridShip(ship)) {
                    for (ServerSubLevel held : GridCensus.heldRocks(level, ship, Ships.entitiesOf(level, ship))) {
                        holders.computeIfAbsent(held.getUniqueId(), key -> new ArrayList<>()).add(ship.getUniqueId());
                    }
                }
            }
            walk = new HolderWalk(now, changes, holders);
            WALKS.put(level, walk);
            walks++;
        }
        return walk.holders();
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
