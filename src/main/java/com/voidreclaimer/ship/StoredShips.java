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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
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
        each(level, box, (one, others) -> found.add(box(one)));
        return found;
    }

    /**
     * The boxes whose chunks must all tick before the vessels {@link #touching} finds come back: their own, and those of every vessel put away
     * with them. Sable keeps vessels that are roped or joined, or whose boxes overlap, together, and loads none of them until each one can.
     */
    public static Set<AABB> comeBackWith(ServerLevel level, AABB box) {
        Set<AABB> found = new LinkedHashSet<>();
        each(level, box, (one, others) -> {
            found.add(box(one));
            for (UUID joined : one.dependencies()) {
                SubLevelData other = others.apply(joined);
                if (other != null) {
                    found.add(box(other));
                }
            }
        });
        return found;
    }

    /** Gives each vessel put away that touches {@code box}, with a way to ask for those put away beside it by their ids (null for one that is not). */
    private static void each(ServerLevel level, AABB box, BiConsumer<SubLevelData, Function<UUID, SubLevelData>> found) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        SubLevelHoldingChunkMap map = container.getHoldingChunkMap();
        SableHoldingChunkMapAccessor held = (SableHoldingChunkMapAccessor) map;
        for (HoldingSubLevel one : held.void_reclaimer$held().values()) {
            if (touches(container, one.data(), box)) {
                found.accept(one.data(), id -> {
                    HoldingSubLevel other = held.void_reclaimer$held().get(id);
                    return other == null ? null : other.data();
                });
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
                // Joined vessels are written under one chunk, whichever of theirs stopped ticking first.
                Map<UUID, SubLevelData> together = new LinkedHashMap<>();
                for (SavedSubLevelPointer pointer : saved.getSubLevelPointers()) {
                    SubLevelData data = map.getStorage().attemptLoadSubLevel(at, pointer);
                    if (data != null) {
                        together.put(data.uuid(), data);
                    }
                }
                for (SubLevelData data : together.values()) {
                    if (touches(container, data, box)) {
                        found.accept(data, together::get);
                    }
                }
            }
        }
    }

    private static boolean touches(ServerSubLevelContainer container, @Nullable SubLevelData data, AABB box) {
        return data != null && container.getSubLevel(data.uuid()) == null && box(data).intersects(box);
    }

    private static AABB box(SubLevelData data) {
        var was = data.bounds();
        return new AABB(was.minX(), was.minY(), was.minZ(), was.maxX(), was.maxY(), was.maxZ());
    }
}
