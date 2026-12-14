package com.voidreclaimer.station;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A block entity that makes the hull it is built into a station: the Station Core, and the smaller Station Anchor.
 * {@link StationAssembly} assembles and sets down round it, and {@link Stations} lists it for the HUD markers and the
 * station perks. Each heart has its own limits: how many blocks it assembles, how fast a Replicator works near it, and how
 * much of a Station Core's other perks it gives.
 * The {@code BlockEntity} methods named here are the block entity's own.
 */
public interface StationHeart {
    /** A stable id for the station list and the HUD, kept across assembly and disassembly. */
    UUID id();

    /** The station's name as shown in lists and on the HUD. */
    String stationName();

    /** The player who placed this heart; null for an older one or one a machine placed. Only they, and the players they shared it with, see its HUD marker. */
    @Nullable
    default UUID owner() {
        return null;
    }

    /** The players its owner shared its HUD marker with ({@link StationShares}); none for a heart with no owner. */
    default java.util.List<UUID> sharedWith() {
        return java.util.List.of();
    }

    /**
     * Puts {@code player} on the list of players shown its HUD marker ({@code on}) or takes them off. A heart with no owner has no list
     * and refuses. Returns whether the list changed. Who may ask is checked by the caller ({@link StationShares#mayEdit}).
     */
    default boolean share(UUID player, boolean on) {
        return false;
    }

    /** Most blocks this heart assembles into one station. */
    int maxBlocks();

    /** Replicator progress per tick near this station, 1 or more (1 = no bonus); a fraction is spread over ticks. */
    double replicatorSpeed();

    /** The share of a Station Core's Helper Drone charging this heart gives drones nearby, 0 to 1. */
    default double droneChargeShare() {
        return 1.0;
    }

    /** The share of a Station Core's Uplink Seat perks (range, static and charge) a seat near this heart gets, 0 to 1. */
    default double seatShare() {
        return 1.0;
    }

    @Nullable
    Level getLevel();

    BlockPos getBlockPos();

    boolean isRemoved();

    /** The ship this heart is built into, or null while it sits in the world as plain blocks. */
    @Nullable
    default ServerSubLevel ship() {
        return getLevel() instanceof ServerLevel server ? Ships.shipAt(server, getBlockPos()) : null;
    }

    /** Where the heart is in the world right now: its block, or its block carried by its ship. */
    default Vec3 worldSpot() {
        Vec3 centre = Vec3.atCenterOf(getBlockPos());
        ServerSubLevel ship = ship();
        return ship == null ? centre : ship.logicalPose().transformPosition(centre);
    }
}
