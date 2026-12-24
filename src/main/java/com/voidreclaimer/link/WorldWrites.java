package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.mixin.ChunkMapSaveInvoker;
import com.voidreclaimer.mixin.ChunkStorageAccessor;
import com.voidreclaimer.mixin.DimensionDataStorageAccessor;
import com.voidreclaimer.mixin.EntitySectionManagerAccessor;
import com.voidreclaimer.mixin.ServerLevelEntitiesAccessor;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelOccupancySavedData;
import dev.ryanhcode.sable.sublevel.storage.SubLevelTicketsSavedData;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.IOUtilities;
import org.slf4j.Logger;

/**
 * Puts a part of the world on the disk now, for what moves between it and a player: a chunk is written within ten seconds of a change, a
 * vessel at the world's save and a player's file every five minutes ({@link Links#saveNow}), so a crash between them would double or lose
 * what moved. The one that must be there first is written first, and only once it is there the other.
 */
public final class WorldWrites {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The longest the server waits for the chunk thread, in milliseconds: past it, the write still comes, but nothing may count on it yet. */
    private static final long WAIT_MS = 250;
    /** {@link #WAIT_MS}, but on the GameTest server ({@code GameTestPack}), whose disk may be slow and whose tests are not about that. */
    public static volatile long waitMs = WAIT_MS;

    private WorldWrites() {}

    /** Writes {@code chunks}, and waits for them. Whether all of them are on the disk now; false for one that is not loaded. */
    public static boolean chunks(ServerLevel level, Collection<ChunkPos> chunks) {
        ServerChunkCache source = level.getChunkSource();
        for (ChunkPos pos : chunks) {
            LevelChunk chunk = source.getChunkNow(pos.x, pos.z);
            if (chunk == null) {
                return false;
            }
            // It has changed, whether or not its container said so: a save that then does nothing has failed.
            chunk.setUnsaved(true);
            if (!((ChunkMapSaveInvoker) source.chunkMap).void_reclaimer$save(chunk)) {
                return false;
            }
        }
        return chunks.isEmpty() || waitForWrites(source);
    }

    /** Writes the block at {@code pos}: its chunk, or every loaded vessel of the level for one aboard a vessel, as Sable saves them together. */
    public static boolean block(ServerLevel level, BlockPos pos) {
        if (!Ships.inPlots(level, pos)) {
            return chunks(level, List.of(new ChunkPos(pos)));
        }
        return Ships.shipAt(level, pos) != null && vessels(level);
    }

    /**
     * Writes every loaded vessel of {@code level} with the entities in its plot, and takes out of the file those removed. Also before a player is
     * saved by itself: what was moved by hand into a vessel's chest since its last save would be in neither file after a crash.
     */
    public static boolean vessels(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return true;
        }
        try {
            // A running contraption is blocks of the vessel that are an entity now: a vessel written without it would have lost them.
            entities(level, plotChunks(level));
            file(level, SubLevelOccupancySavedData.getOrLoad(level), SubLevelOccupancySavedData.FILE_ID);
            // Without a vessel loaded too: one removed since the last save is still in the file.
            container.getHoldingChunkMap().saveAll();
            // Both say where in the vessels' files one is, and that write may have moved it.
            file(level, SubLevelTicketsSavedData.getOrLoad(level), SubLevelTicketsSavedData.FILE_ID);
            file(level, SubLevelTrackingPointSavedData.getOrLoad(level), SubLevelTrackingPointSavedData.FILE_ID);
            return true;
        } catch (RuntimeException e) {
            LOGGER.warn("The vessels of {} were not written", level.dimension().location(), e);
            return false;
        }
    }

    /** The plot chunks of every loaded vessel of {@code level}. */
    static Set<ChunkPos> plotChunks(ServerLevel level) {
        Set<ChunkPos> chunks = new HashSet<>();
        for (ServerSubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (!ship.isRemoved()) {
                chunks.addAll(plotChunks(ship));
            }
        }
        return chunks;
    }

    static List<ChunkPos> plotChunks(ServerSubLevel ship) {
        return ship.getPlot().getLoadedChunks().stream().map(PlotChunkHolder::getPos).toList();
    }

    /**
     * Whether the entities in {@code chunks} can be written now. Those of a chunk nobody stood near since it was made can't until the game has
     * looked for saved ones, which takes a tick or two: this asks for that.
     */
    static boolean entitiesReady(ServerLevel level, Collection<ChunkPos> chunks) {
        var manager = ((ServerLevelEntitiesAccessor) level).void_reclaimer$entityManager();
        var access = (EntitySectionManagerAccessor) manager;
        boolean ready = true;
        for (ChunkPos pos : chunks) {
            if (!manager.areEntitiesLoaded(pos.toLong())
                    && access.void_reclaimer$sectionStorage().getExistingSectionsInChunk(pos.toLong()).anyMatch(section -> !section.isEmpty())) {
                access.void_reclaimer$store(pos.toLong(), each -> {});
                ready = false;
            }
        }
        return ready;
    }

    /** Writes the entities in {@code chunks} and waits for them; none where none are now, so that one that left is not there twice. */
    static void entities(ServerLevel level, Collection<ChunkPos> chunks) {
        if (chunks.isEmpty()) {
            return;
        }
        var access = (EntitySectionManagerAccessor) ((ServerLevelEntitiesAccessor) level).void_reclaimer$entityManager();
        chunks.forEach(pos -> access.void_reclaimer$store(pos.toLong(), each -> {}));
        access.void_reclaimer$permanentStorage().flush(false);
    }

    /** As {@link #chunks}, but of {@code chunks} only those that are loaded and changed. False also while one that was unloaded is still to be written. */
    static boolean unsaved(ServerLevel level, Collection<ChunkPos> chunks) {
        if (chunks.isEmpty()) {
            return true;
        }
        ServerChunkCache source = level.getChunkSource();
        var leaving = ((ChunkMapSaveInvoker) source.chunkMap).void_reclaimer$pendingUnloads();
        if (chunks.stream().anyMatch(pos -> leaving.containsKey(pos.toLong()))) {
            return false;
        }
        return chunks(level, chunks.stream().filter(pos -> {
            LevelChunk chunk = source.getChunkNow(pos.x, pos.z);
            return chunk != null && chunk.isUnsaved();
            // An unchanged one may be with the chunk thread and not on the disk yet.
        }).toList()) && waitForWrites(source);
    }

    /**
     * Writes {@code data} alone, if it changed since the last save. Which plots are taken goes before the vessels: one on the disk whose plot
     * reads as free would have it given to the next one made while it is unloaded, and then could not load.
     */
    private static void file(ServerLevel level, SavedData data, String id) {
        if (data.isDirty()) {
            data.save(((DimensionDataStorageAccessor) level.getDataStorage()).void_reclaimer$dataFile(id), level.registryAccess());
            IOUtilities.waitUntilIOWorkerComplete();
        }
    }

    private static boolean waitForWrites(ServerChunkCache source) {
        try {
            ((ChunkStorageAccessor) source.chunkMap).void_reclaimer$worker().synchronize(false).get(waitMs, TimeUnit.MILLISECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException e) {
            LOGGER.warn("Chunks were not on the disk after {} ms: {}", waitMs, e.toString());
        }
        return false;
    }
}
