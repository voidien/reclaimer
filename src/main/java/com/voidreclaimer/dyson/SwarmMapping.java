package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.RelicsCleared;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * What the swarm's mapping satellites show on the Signal Map (swarm-mapping-marks; the swarm plan's "Watching the sky", row
 * n1206f-swarm-mapping-reach): the wrecks, in their beacon's signal kind, and the black holes within reach of the body, the reach
 * {@code dyson.mappingBlocksPerSatellite} (400) blocks for each satellite that maps. Dust clouds stay the Dust Sensor's. Found by walking
 * each field's regions outward in rings from the body's, so a wide reach costs no more than the nearest few need.
 */
public final class SwarmMapping {
    /** The most wrecks marked, nearest first. */
    public static final int MOST_WRECKS = 16;
    /** The most black holes marked, nearest first. */
    public static final int MOST_HOLES = 8;
    /** The widest reach looked at, in blocks: the Signal Map's own widest. */
    public static final int WIDEST = 16_000_000;

    /** One mark: where it lies across the plane, whether it is a black hole rather than a wreck, and a wreck's signal kind. */
    public record Mark(double x, double z, boolean blackHole, Optional<ResourceLocation> signal) {
        public static final StreamCodec<ByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Mark::x,
                ByteBufCodecs.DOUBLE, Mark::z,
                ByteBufCodecs.BOOL, Mark::blackHole,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Mark::signal,
                Mark::new);
    }

    /** A field's cell, by its region's x and z; null when the region holds nothing that counts. */
    @FunctionalInterface
    public interface Cells<S> {
        S in(int regionX, int regionZ);
    }

    private SwarmMapping() {}

    /** How far {@code mapping} satellites see, {@code blocksPerSatellite} each, in blocks: never past {@link #WIDEST}. */
    public static int reach(long mapping, double blocksPerSatellite) {
        if (mapping <= 0 || !(blocksPerSatellite > 0)) {
            return 0;
        }
        return (int) Math.min(WIDEST, Math.floor(mapping * blocksPerSatellite));
    }

    /** The swarm's mapping reach now, from its live mapping satellites. */
    public static int reach(MinecraftServer server) {
        return reach(DysonSphereData.of(server).mappingSatellites(), Config.DYSON_MAPPING_BLOCKS_PER_SATELLITE.get());
    }

    /**
     * The {@code most} nearest cells within {@code reach} of a point in region ({@code centreX}, {@code centreZ}) of a field cut in regions
     * {@code region} blocks wide, nearest first, walking the regions in rings outward: a cell in ring r is at least (r - 1) regions away, so
     * the walk stops once that is past the reach, or past the {@code most}-th found. Pure.
     */
    public static <S> List<S> nearest(int centreX, int centreZ, int region, int reach, int most, Cells<S> cells, ToDoubleFunction<S> distance) {
        List<S> found = new ArrayList<>();
        if (reach <= 0 || most <= 0) {
            return found;
        }
        Comparator<S> byDistance = Comparator.comparingDouble(distance);
        for (int ring = 0; ; ring++) {
            double least = (ring - 1) * (double) region;
            if (least > reach) {
                break;
            }
            if (found.size() >= most) {
                found.sort(byDistance);
                if (distance.applyAsDouble(found.get(most - 1)) <= least) {
                    break;
                }
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    S cell = cells.in(centreX + dx, centreZ + dz);
                    if (cell != null && distance.applyAsDouble(cell) <= reach) {
                        found.add(cell);
                    }
                }
            }
        }
        found.sort(byDistance);
        return found.size() > most ? new ArrayList<>(found.subList(0, most)) : found;
    }

    /** The marks within {@code reach} of ({@code x}, {@code z}) in {@code level}: its wrecks with something left to give, then its black holes. */
    public static List<Mark> marks(ServerLevel level, double x, double z, int reach) {
        List<Mark> marks = new ArrayList<>();
        if (reach <= 0) {
            return marks;
        }
        RelicField wrecks = Relics.fieldOf(level);
        if (wrecks != null) {
            RelicsCleared cleared = level.getData(ModAttachments.RELICS_CLEARED);
            List<Relics.Entry> designs = Relics.designs(level);
            record Wreck(RelicField.Spot spot, Relics.Entry entry) {}
            List<Wreck> near = nearest(wrecks.regionOf((int) Math.floor(x)), wrecks.regionOf((int) Math.floor(z)), wrecks.region(), reach, MOST_WRECKS,
                    (regionX, regionZ) -> {
                        RelicField.Spot spot = cleared.has(regionX, regionZ) ? null : wrecks.in(regionX, regionZ);
                        Relics.Entry entry = spot == null ? null : Relics.designOf(spot, wrecks.distance(spot.at()), designs);
                        return entry == null ? null : new Wreck(spot, entry);
                    },
                    wreck -> Math.hypot(wreck.spot().at().getX() + 0.5 - x, wreck.spot().at().getZ() + 0.5 - z));
            for (Wreck wreck : near) {
                marks.add(new Mark(wreck.spot().at().getX() + 0.5, wreck.spot().at().getZ() + 0.5, false, Optional.of(wreck.entry().design().signal())));
            }
        }
        BlackHoleField holes = BlackHoles.fieldOf(level);
        if (holes != null) {
            List<BlackHoleField.Spot> near = nearest(holes.regionOf(x), holes.regionOf(z), holes.region(), reach, MOST_HOLES,
                    (regionX, regionZ) -> {
                        BlackHoleField.Spot spot = holes.in(regionX, regionZ);
                        return spot == null || BlackHoles.of(level, spot) == null ? null : spot;
                    },
                    spot -> Math.hypot(spot.centre().x - x, spot.centre().z - z));
            for (BlackHoleField.Spot spot : near) {
                marks.add(new Mark(spot.centre().x, spot.centre().z, true, Optional.empty()));
            }
        }
        return marks;
    }
}
