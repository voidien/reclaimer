package com.voidreclaimer.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * The dust stores a Replicator pays from after the body's own store (row {@code n1221b-tank-to-replicator}): every block within
 * {@code replicator.tankRange} of the body that offers {@link DustSources#BLOCK}, a Dust Tank or an addon's store, as a Fabricator draws from
 * any of them. Only loaded chunks are read, and none is loaded for this. Blocks aboard a ship are not looked at.
 */
public final class NearbyDust {
    private NearbyDust() {}

    /** A store and where it stands. */
    public record Store(BlockPos at, DustSource source) {}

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
                if (!(level.getChunkSource().getChunkNow(cx, cz) instanceof LevelChunk chunk)) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    BlockPos pos = entity.getBlockPos();
                    if (entity.isRemoved() || Vec3.atCenterOf(pos).distanceToSqr(at) > rangeSq) {
                        continue;
                    }
                    DustSource source = level.getCapability(DustSources.BLOCK, pos, entity.getBlockState(), entity, null);
                    if (source != null) {
                        found.add(new Store(pos.immutable(), source));
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble((Store store) -> Vec3.atCenterOf(store.at()).distanceToSqr(at))
                .thenComparing(Store::at));
        return found;
    }
}
