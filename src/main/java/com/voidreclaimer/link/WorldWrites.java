package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.mixin.ChunkMapSaveInvoker;
import com.voidreclaimer.mixin.ChunkStorageAccessor;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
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
     * Writes every loaded vessel of {@code level}; nothing to do without one. Also before a player is saved by itself: what was moved by hand
     * into a vessel's chest since its last save would be in neither file after a crash.
     */
    public static boolean vessels(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || container.getAllSubLevels().isEmpty()) {
            return true;
        }
        try {
            container.getHoldingChunkMap().saveAll();
            return true;
        } catch (RuntimeException e) {
            LOGGER.warn("The vessels of {} were not written", level.dimension().location(), e);
            return false;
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
