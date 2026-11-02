package com.voidreclaimer.helper;

import com.voidreclaimer.registry.ModAttachments;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The Charging Pads of a level that can charge a drone now, for a low drone looking for one. Each says so when it looks for drones, so one that runs
 * dry, unloads or is broken drops out by itself. Nothing here is saved: pads say so again within a second of loading.
 */
public final class ChargingPads {
    /** Ticks after which a pad that has said nothing is forgotten: two of its looks. */
    private static final long FORGOTTEN_AFTER = 40L;

    /** A pad, where it is in the world, and when it last spoke. */
    public record Seen(Vec3 place, long at) {}

    private ChargingPads() {}

    static void seen(ServerLevel level, BlockPos pad, Vec3 place) {
        level.getData(ModAttachments.CHARGING_PADS).put(pad.immutable(), new Seen(place, level.getGameTime()));
    }

    /** Where the nearest pad with power within {@code range} of {@code from} is. */
    public static Optional<Vec3> nearest(ServerLevel level, Vec3 from, double range) {
        Map<BlockPos, Seen> pads = level.getData(ModAttachments.CHARGING_PADS);
        long now = level.getGameTime();
        pads.values().removeIf(pad -> now - pad.at() > FORGOTTEN_AFTER);
        return pads.values().stream().map(Seen::place).filter(place -> place.distanceToSqr(from) <= range * range)
                .min(Comparator.comparingDouble(place -> place.distanceToSqr(from)));
    }
}
