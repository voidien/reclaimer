package com.voidreclaimer.asteroid;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * An ice cave's frozen-in cache (ice-cave-cache): a share {@code asteroids.iceCacheShare} of the ice caves in hollow giants hold a Relic
 * Locker set into the far wall, its loot from the datapack loot table {@link #LOOT}. Placed as its chunk is decorated, after the rock is
 * filled and the wrecks are written, as a wreck's lockers are: the cache's cell lies in one chunk, which is decorated once, so it is placed
 * once, and saved with the chunk like any block. A second pass over the same chunk finds a block entity in the cell and leaves it.
 */
public final class IceCaches {
    /** What a cache holds: a datapack can replace it. */
    public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, VoidReclaimer.id("asteroid/ice_cave_cache"));

    private IceCaches() {}

    /** Places the cache of every ice cave in {@code field} whose cache cell lies in {@code chunk}, by these shares. Public for tests. */
    public static void place(WorldGenLevel level, ChunkPos chunk, AsteroidField field, double hollowShare, double cacheShare) {
        if (cacheShare <= 0) {
            return;
        }
        int cx = Math.floorDiv(chunk.getMinBlockX(), AsteroidField.CELL);
        int cz = Math.floorDiv(chunk.getMinBlockZ(), AsteroidField.CELL);
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        Set<AsteroidBody> seen = new HashSet<>();
        for (int cy = Math.floorDiv(minY, AsteroidField.CELL); cy <= Math.floorDiv(maxY, AsteroidField.CELL); cy++) {
            for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                AsteroidHollows.Cache cache = seen.add(body) ? cacheOf(body, hollowShare, cacheShare) : null;
                if (cache != null && new ChunkPos(cache.at()).equals(chunk) && cache.at().getY() >= minY && cache.at().getY() <= maxY) {
                    placeAt(level, cache);
                }
            }
        }
    }

    /** {@code body}'s cache, if it is an ice cave that holds one by these shares. */
    @Nullable
    public static AsteroidHollows.Cache cacheOf(AsteroidBody body, double hollowShare, double cacheShare) {
        AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, hollowShare);
        if (hollow == null || !hollow.iceCave() || !AsteroidHollows.holdsCache(body, cacheShare)) {
            return null;
        }
        return hollow.cacheAt(body);
    }

    /**
     * Sets the locker into its cell and gives it the cache's loot, unless the cell is open (a wreck's room written over it) or already holds
     * a block entity (a wreck's, or this cache from an earlier pass): so it is never placed twice. A cluster grown in front of it is cleared,
     * so its face stays open to the cavern.
     */
    private static void placeAt(WorldGenLevel level, AsteroidHollows.Cache cache) {
        BlockState there = level.getBlockState(cache.at());
        if (there.isAir() || there.hasBlockEntity()) {
            return;
        }
        level.setBlock(cache.at(), ModBlocks.RELIC_LOCKER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), cache.at(), LOOT);
        BlockPos front = cache.at().relative(cache.open());
        if (level.ensureCanWrite(front) && level.getBlockState(front).getBlock() instanceof AsteroidCrystalBlock) {
            level.setBlock(front, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
