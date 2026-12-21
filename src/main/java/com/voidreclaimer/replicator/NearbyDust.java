package com.voidreclaimer.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The dust stores a Replicator pays from after the body's own store (row {@code n1221b-tank-to-replicator}): every block within
 * {@code replicator.tankRange} of the body that offers {@link DustSources#BLOCK}, a Dust Tank or an addon's store, as a Fabricator draws from
 * any of them, aboard a ship or not (row {@code n1221f-idea-replicator-ship-tanks}): a ship's store counts by where it is in the world now.
 * Only loaded chunks are read, and none is loaded for this.
 */
public final class NearbyDust {
    private NearbyDust() {}

    /** A store, where its block is (in a ship's plot when aboard one), and where its middle is in the world now. */
    public record Store(BlockPos at, Vec3 world, DustSource source) {}

    /** The stores within range of {@code at}, nearest first. */
    public static List<Store> around(Level level, Vec3 at) {
        double range = Config.REPLICATOR_TANK_RANGE.get();
        List<Store> found = new ArrayList<>();
        if (range <= 0.0) {
            return found;
        }
        double rangeSq = range * range;
        int minX = SectionPos.blockToSectionCoord(at.x - range), maxX = SectionPos.blockToSectionCoord(at.x + range);
        int minZ = SectionPos.blockToSectionCoord(at.z - range), maxZ = SectionPos.blockToSectionCoord(at.z + range);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) instanceof LevelChunk chunk) {
                    scan(level, chunk, at, rangeSq, null, found);
                }
            }
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            AABB box = new AABB(at.x - range, at.y - range, at.z - range, at.x + range, at.y + range, at.z + range);
            for (SubLevel ship : container.queryIntersecting(new BoundingBox3d(box))) {
                if (ship.isRemoved()) {
                    continue;
                }
                Vec3 local = ship.logicalPose().transformPositionInverse(at);
                for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
                    LevelChunk chunk = holder.getChunk();
                    // A plot chunk with any part within range of where the body is in the ship's own coordinates.
                    if (chunk != null && nearChunk(chunk.getPos(), local, range)) {
                        scan(level, chunk, at, rangeSq, ship, found);
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble((Store store) -> store.world().distanceToSqr(at)).thenComparing(Store::at));
        return found;
    }

    /** Whether any part of {@code chunk}'s columns is within {@code range} of {@code at}, across (the height is not looked at). */
    static boolean nearChunk(ChunkPos chunk, Vec3 at, double range) {
        double x = Math.clamp(at.x, chunk.getMinBlockX(), chunk.getMaxBlockX() + 1.0);
        double z = Math.clamp(at.z, chunk.getMinBlockZ(), chunk.getMaxBlockZ() + 1.0);
        double dx = x - at.x, dz = z - at.z;
        return dx * dx + dz * dz <= range * range;
    }

    /**
     * Adds the stores in {@code chunk}, in the world or in {@code ship}'s plot, whose middle is within range of {@code at} in the world now
     * (through the ship's pose when aboard one).
     */
    private static void scan(Level level, LevelChunk chunk, Vec3 at, double rangeSq, @Nullable SubLevel ship, List<Store> found) {
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            BlockPos pos = entity.getBlockPos();
            Vec3 world = ship == null ? Vec3.atCenterOf(pos) : ship.logicalPose().transformPosition(Vec3.atCenterOf(pos));
            if (entity.isRemoved() || world.distanceToSqr(at) > rangeSq) {
                continue;
            }
            DustSource source = level.getCapability(DustSources.BLOCK, pos, entity.getBlockState(), entity, null);
            if (source != null) {
                found.add(new Store(pos.immutable(), world, source));
            }
        }
    }
}
