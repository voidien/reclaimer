package com.voidreclaimer.station;

import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The Vessel Sensor's rangefinder (the owner's answer of 2026-12-13): one ray from the sensor along a world direction, to the first block
 * with a collision shape, the world's or another vessel's or station's. Sable's own level clip takes in the vessels' blocks (it clips each
 * vessel the ray's box crosses in the vessel's own coordinates and keeps the nearest hit); the vessel the sensor is built into is left out
 * through the clip's ignored sub-level, as {@link VesselContacts#inReach} leaves it out of a scan. The ray reads loaded chunks only: it
 * stops where it would enter a chunk that is not loaded. No CC class, so the sums are unit tested ({@code SensorRayTest}). Server thread only.
 */
public final class SensorRay {
    /** What a ray met: how far from the sensor's centre, the world point, the block's id, and the vessel's name (null for a world block). */
    public record Hit(double distance, Vec3 at, String block, @Nullable String vessel) {}

    private SensorRay() {}

    /** {@code (dx, dy, dz)} made a unit vector, or null when it has no length (or is not a number). */
    @Nullable
    public static Vec3 direction(double dx, double dy, double dz) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(length > 1.0E-9) || !Double.isFinite(length)) {
            return null;
        }
        return new Vec3(dx / length, dy / length, dz / length);
    }

    /**
     * How far a ray reaches: {@code asked} (none: as far as it can), never past the ray's range, and that never past the scan's range.
     * Null when {@code asked} is not above 0.
     */
    @Nullable
    public static Double reach(@Nullable Double asked, int rayRange, int scanRange) {
        double most = Math.min(rayRange, scanRange);
        if (asked == null) {
            return most;
        }
        if (!(asked > 0)) {
            return null;
        }
        return Math.min(asked, most);
    }

    /** How far along the unit vector {@code dir} from a block's centre the ray leaves that block's cube. */
    public static double leavesBlock(Vec3 dir) {
        return 0.5 / Math.max(Math.abs(dir.x), Math.max(Math.abs(dir.y), Math.abs(dir.z)));
    }

    /**
     * How far short of a chunk column that is not loaded {@link #loadedReach} stops the ray: vanilla's block walk runs its segment on past
     * its end by a ten-millionth of its length and reads every block column it touches, so an end right on the boundary would read, and so
     * load or generate, the first column of that chunk.
     */
    public static double margin(double reach) {
        return Math.max(1.0E-3, reach * 1.0E-6);
    }

    /**
     * How far the ray from {@code from} along the unit vector {@code dir} goes, up to {@code reach}, staying {@link #margin} short of the
     * first chunk column that {@code loaded} (chunk x, chunk z) says is not loaded: 0 when it starts in one. Where the ray crosses a chunk
     * corner exactly, both chunks beside the corner are tested as well as the one across it, since a block walk steps through one of them.
     */
    public static double loadedReach(Vec3 from, Vec3 dir, double reach, BiPredicate<Integer, Integer> loaded) {
        int cx = SectionPos.blockToSectionCoord(from.x);
        int cz = SectionPos.blockToSectionCoord(from.z);
        if (!loaded.test(cx, cz)) {
            return 0.0;
        }
        double margin = margin(reach);
        int stepX = dir.x > 0 ? 1 : -1;
        int stepZ = dir.z > 0 ? 1 : -1;
        double nextX = Math.abs(dir.x) < 1.0E-12 ? Double.POSITIVE_INFINITY
                : ((stepX > 0 ? (cx + 1) * 16.0 : cx * 16.0) - from.x) / dir.x;
        double nextZ = Math.abs(dir.z) < 1.0E-12 ? Double.POSITIVE_INFINITY
                : ((stepZ > 0 ? (cz + 1) * 16.0 : cz * 16.0) - from.z) / dir.z;
        double perX = Math.abs(dir.x) < 1.0E-12 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(dir.x);
        double perZ = Math.abs(dir.z) < 1.0E-12 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(dir.z);
        while (true) {
            double t = Math.min(nextX, nextZ);
            // A boundary within the margin past the reach is still read by the walk's overrun, so it is tested too.
            if (t > reach + margin) {
                return reach;
            }
            boolean ok;
            if (Math.abs(nextX - nextZ) <= 1.0E-9) {
                ok = loaded.test(cx + stepX, cz) && loaded.test(cx, cz + stepZ) && loaded.test(cx + stepX, cz + stepZ);
                cx += stepX;
                cz += stepZ;
                nextX += perX;
                nextZ += perZ;
            } else if (nextX < nextZ) {
                cx += stepX;
                nextX += perX;
                ok = loaded.test(cx, cz);
            } else {
                cz += stepZ;
                nextZ += perZ;
                ok = loaded.test(cx, cz);
            }
            if (!ok) {
                return Math.max(0.0, Math.min(reach, t - margin));
            }
        }
    }

    /**
     * Casts the ray of the sensor at {@code pos} along the unit vector {@code dir}, up to {@code reach} blocks from its centre in the world:
     * the first block it meets, or null when it meets none (or the sensor is in a vessel's plot with no vessel). One clip.
     */
    @Nullable
    public static Hit cast(ServerLevel level, BlockPos pos, Vec3 dir, double reach) {
        Vec3 centre = Ships.worldCentre(level, pos);
        if (centre == null) {
            return null;
        }
        SubLevel own = Ships.shipAt(level, pos);
        // A sensor in the world would meet its own block first: the ray starts where it leaves it. Aboard a vessel, the clip leaves the whole
        // vessel out, the sensor too.
        double start = own == null ? Math.min(reach, leavesBlock(dir) + 1.0E-4) : 0.0;
        double end = loadedReach(centre, dir, reach, (cx, cz) -> level.getChunkSource().hasChunk(cx, cz));
        if (end <= start) {
            return null;
        }
        ClipContext clip = new ClipContext(centre.add(dir.scale(start)), centre.add(dir.scale(end)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty());
        if (own != null) {
            ((ClipContextExtension) (Object) clip).sable$setIgnoredSubLevel(own);
        }
        BlockHitResult hit = level.clip(clip);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos at = hit.getBlockPos();
        SubLevel ship = Ships.shipAt(level, at);
        // A vessel's hit comes back in the vessel's own coordinates, as its block does.
        Vec3 point = ship == null ? hit.getLocation() : ship.logicalPose().transformPosition(hit.getLocation());
        String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String vessel = ship == null ? null : ship.getName() == null ? "" : ship.getName();
        return new Hit(centre.distanceTo(point), point, block, vessel);
    }
}
