package com.voidreclaimer.station;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/**
 * A station that a break cuts in two: the heart's part stays the station (the owner's answer of 2026-11-19, {@code t1119d-station-split-heart}).
 * Sable splits a vessel by itself, within a tick of the break, and says nothing of it: the vessel that stays the original keeps the station's
 * user data, and the piece that breaks off has none, whichever part the heart is on (docs/progress/split-pin.md). So a heart can find itself on
 * a piece that is no station while the other part, the station still, has no heart of its id aboard. Nothing else can make that, so this is
 * how a split is known: once in {@link Stations#REFRESH_TICKS}, a heart on a vessel that is no station, whose id a loaded station names as its
 * heart with none of that id aboard, makes its vessel the station ({@link StationAssembly#mark}). The part left behind stays a station an
 * Anchor can hold (the owner's answer of 2026-11-12: any station, whether or not its heart is still aboard); only its mark of whose heart
 * it was assembled by is no longer the only one, and nothing reads that mark but tests.
 */
final class StationSplit {
    private StationSplit() {}

    /**
     * Whether a heart is on a piece cut off from its station: it is aboard a vessel that is no station, and a loaded station names its id as
     * the heart that assembled it with no heart of that id aboard. {@code orphaned} is the ids such stations name.
     */
    static boolean cutOff(boolean aboardAStation, UUID heart, Set<UUID> orphaned) {
        return !aboardAStation && orphaned.contains(heart);
    }

    /**
     * The heart ids that stations name while no heart of that id is aboard the station that names it. {@code named}: each loaded station
     * vessel's id and the heart id it names; {@code aboard}: each vessel's id and the ids of the hearts aboard it.
     */
    static Set<UUID> orphaned(Map<UUID, UUID> named, Map<UUID, Set<UUID>> aboard) {
        Set<UUID> orphaned = new HashSet<>();
        named.forEach((ship, heart) -> {
            if (!aboard.getOrDefault(ship, Set.of()).contains(heart)) {
                orphaned.add(heart);
            }
        });
        return orphaned;
    }

    private static Set<UUID> orphaned(ServerLevel level, Collection<StationHeart> hearts) {
        Map<UUID, Set<UUID>> aboard = new HashMap<>();
        for (StationHeart heart : hearts) {
            ServerSubLevel ship = heart.ship();
            if (ship != null) {
                aboard.computeIfAbsent(ship.getUniqueId(), id -> new HashSet<>()).add(heart.id());
            }
        }
        Map<UUID, UUID> named = new HashMap<>();
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            UUID heart = ship.isRemoved() || !StationAssembly.isStation(ship) ? null : StationAssembly.heartOf(ship);
            if (heart != null) {
                named.put(ship.getUniqueId(), heart);
            }
        }
        return orphaned(named, aboard);
    }

    /** One look at {@code level}'s loaded hearts: each that is on a piece cut off from its station makes the piece the station. */
    static void sweep(ServerLevel level, List<StationHeart> hearts) {
        if (hearts.isEmpty() || SubLevelContainer.getContainer(level) == null) {
            return;
        }
        Set<UUID> orphaned = orphaned(level, hearts);
        if (orphaned.isEmpty()) {
            return;
        }
        for (StationHeart heart : hearts) {
            ServerSubLevel ship = heart.ship();
            if (ship != null && !ship.isRemoved() && cutOff(StationAssembly.isStation(ship), heart.id(), orphaned)) {
                StationAssembly.mark(ship, heart);
                VoidReclaimer.LOGGER.info("Station {}: a break cut it in two, and the part with its heart is the station now (vessel {})",
                        heart.stationName(), ship.getUniqueId());
            }
        }
    }
}
