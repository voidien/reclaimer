package com.voidreclaimer.ship;

import com.voidreclaimer.mixin.SableHoldingChunkMapAccessor;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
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
    /**
     * How far round a box, in chunks, the chunk a put-away vessel is kept under is looked for: Sable keeps it under whichever of its chunks
     * stopped ticking, which can be a long hull's far end. A chunk with none is told by a header already in memory.
     */
    private static final int REACH = 8;

    private StoredShips() {}

    /**
     * The boxes of the vessels put away in {@code level} that touch {@code box}, as they were when they were put away. Reads the disk, and
     * changes nothing. A vessel that is loaded is not asked: what is stored of it is old.
     */
    public static List<AABB> touching(ServerLevel level, AABB box) {
        List<AABB> found = new ArrayList<>();
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return found;
        }
        SubLevelHoldingChunkMap map = container.getHoldingChunkMap();
        SableHoldingChunkMapAccessor held = (SableHoldingChunkMapAccessor) map;
        for (HoldingSubLevel one : held.void_reclaimer$held().values()) {
            AABB lies = touches(container, one.data(), box);
            if (lies != null) {
                found.add(lies);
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
                    AABB lies = touches(container, map.getStorage().attemptLoadSubLevel(at, pointer), box);
                    if (lies != null) {
                        found.add(lies);
                    }
                }
            }
        }
        return found;
    }

    @Nullable
    private static AABB touches(ServerSubLevelContainer container, SubLevelData data, AABB box) {
        if (data == null || container.getSubLevel(data.uuid()) != null) {
            return null;
        }
        var was = data.bounds();
        AABB lay = new AABB(was.minX(), was.minY(), was.minZ(), was.maxX(), was.maxY(), was.maxZ());
        return lay.intersects(box) ? lay : null;
    }
}
