package com.voidreclaimer.ship;

import com.voidreclaimer.mixin.SableHoldingChunkMapAccessor;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

/**
 * The vessels Sable has put away with their chunks, which are on no level's list of vessels: in memory until the next save, and on the
 * disk after it. Asked where a vessel is about to be set down in chunks nobody was near (portal-ship-in-the-way): one lying there comes
 * back only once its chunks tick, some ticks after the newcomer would have been put together inside it.
 */
public final class StoredShips {
    /** How far round a box, in chunks, a put-away vessel's own chunk is looked for: a long hull reaches out of the chunk it is kept under. */
    private static final int REACH = 4;

    private StoredShips() {}

    /**
     * Whether a vessel put away in {@code level} touches {@code box}, by the box it had when it was put away. Reads and changes nothing. A
     * vessel that is loaded is not asked: what is stored of it is old.
     */
    public static boolean touching(ServerLevel level, AABB box) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return false;
        }
        SubLevelHoldingChunkMap map = container.getHoldingChunkMap();
        SableHoldingChunkMapAccessor held = (SableHoldingChunkMapAccessor) map;
        for (HoldingSubLevel one : held.void_reclaimer$held().values()) {
            if (touches(container, one.data(), box)) {
                return true;
            }
        }
        for (int x = SectionPos.blockToSectionCoord(box.minX) - REACH; x <= SectionPos.blockToSectionCoord(box.maxX) + REACH; x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ) - REACH; z <= SectionPos.blockToSectionCoord(box.maxZ) + REACH; z++) {
                if (held.void_reclaimer$chunks().containsKey(ChunkPos.asLong(x, z))) {
                    continue; // Its vessels were asked above, and the disk's list of them may be old.
                }
                ChunkPos at = new ChunkPos(x, z);
                SubLevelHoldingChunk saved = map.getStorage().attemptLoadHoldingChunk(at);
                if (saved == null) {
                    continue;
                }
                for (SavedSubLevelPointer pointer : saved.getSubLevelPointers()) {
                    if (touches(container, map.getStorage().attemptLoadSubLevel(at, pointer), box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean touches(ServerSubLevelContainer container, SubLevelData data, AABB box) {
        if (data == null || container.getSubLevel(data.uuid()) != null) {
            return false;
        }
        var was = data.bounds();
        return was.minX() < box.maxX && was.maxX() > box.minX && was.minY() < box.maxY && was.maxY() > box.minY
                && was.minZ() < box.maxZ && was.maxZ() > box.minZ;
    }
}
