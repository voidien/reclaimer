package com.voidreclaimer.mixin;

import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The vessels Sable has put away and still holds in memory, read by {@code ship.StoredShips}; it gives them by id alone. Read, never changed. */
@Mixin(value = SubLevelHoldingChunkMap.class, remap = false)
public interface SableHoldingChunkMapAccessor {
    @Accessor("allHoldingSubLevels")
    Object2ObjectMap<UUID, HoldingSubLevel> void_reclaimer$held();

    /** The chunks whose list of put-away vessels is in memory: newer than the one on the disk. */
    @Accessor("loadedHoldingChunks")
    Long2ObjectMap<SubLevelHoldingChunk> void_reclaimer$chunks();
}
