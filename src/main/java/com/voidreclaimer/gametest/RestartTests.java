package com.voidreclaimer.gametest;

import com.voidreclaimer.mixin.ChunkMapAccessor;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.mixin.EntitySectionManagerAccessor;
import com.voidreclaimer.mixin.ServerLevelEntitiesAccessor;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** For GameTests that span a restart: see {@code tools/restart-test.sh}. */
public final class RestartTests {
    /** What {@code tools/restart-test.sh} looks for in the log. */
    private static final String CRASHED = "VR_RESTART_CRASHED";

    /**
     * How far round the chunk {@link #unloadOnly} lets forced chunks go, in chunks: a forced chunk's ticket (level 31) keeps a holder on every
     * chunk whose level stays within {@link ChunkLevel#MAX_LEVEL}, and a chunk whose holder stays is never written by an unload.
     */
    static final int RELEASE_RADIUS = ChunkLevel.MAX_LEVEL - 31;

    private RestartTests() {}

    /**
     * Ends the JVM on the spot, with nothing saved and no shutdown hook run: what a power cut or a JVM crash does. Unlike
     * {@link TestPlayers#rejoin}, which is a clean logout.
     */
    public static void crash() {
        System.out.println(CRASHED);
        System.out.flush();
        Runtime.getRuntime().halt(42);
    }

    /**
     * Adds to {@code steps} the window a real chunk unload opens, then {@link #crash()}: the chunk at {@code chunk} and its entities are
     * written by the server's own unload path, and nothing else is, the level's saved data included (a full {@code level.save}, which every
     * other way to save in a test is, writes that data too). It lets go of every forced chunk within {@link #RELEASE_RADIUS} of it, waits
     * until the chunk map has written the chunk and dropped its holder and the entity manager has written its entities, waits for both
     * writes to reach the region files (the unload hands them to the storage threads, which a crash at once could beat), and crashes.
     * Any other ticket on the chunk (a ship's, a relay's) keeps it, and the test times out saying so. A first half that calls this ends
     * the JVM, so it is not batched ({@code RestartListedTest}).
     */
    public static GameTestSequence unloadOnly(GameTestHelper helper, GameTestSequence steps, ServerLevel level, ChunkPos chunk) {
        return steps
                .thenExecute(() -> releaseAround(level, chunk))
                .thenWaitUntil(() -> helper.assertTrue(unloaded(level, chunk), "chunk " + chunk + " of " + level.dimension().location()
                        + " hasn't been unloaded and written: " + heldBy(level, chunk)))
                .thenExecute(() -> {
                    level.getChunkSource().chunkMap.flushWorker();
                    var entities = ((ServerLevelEntitiesAccessor) level).void_reclaimer$entityManager();
                    ((EntitySectionManagerAccessor) entities).void_reclaimer$permanentStorage().flush(true);
                    crash();
                });
    }

    private static void releaseAround(ServerLevel level, ChunkPos chunk) {
        for (long forced : level.getForcedChunks().toLongArray()) {
            ChunkPos at = new ChunkPos(forced);
            if (at.getChessboardDistance(chunk) <= RELEASE_RADIUS) {
                level.setChunkForced(at.x, at.z, false);
            }
        }
    }

    /** Whether the chunk's last unload is done: its holder gone, its write handed over, its entities stored. */
    static boolean unloaded(ServerLevel level, ChunkPos chunk) {
        ChunkMap map = level.getChunkSource().chunkMap;
        return map.getVisibleChunkIfPresent(chunk.toLong()) == null
                && !((ChunkMapAccessor) map).void_reclaimer$pendingUnloads().containsKey(chunk.toLong())
                && !level.areEntitiesLoaded(chunk.toLong());
    }

    private static String heldBy(ServerLevel level, ChunkPos chunk) {
        var tickets = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets().get(chunk.toLong());
        return "its own tickets " + (tickets == null ? "none" : tickets.toString()) + ", entities loaded " + level.areEntitiesLoaded(chunk.toLong());
    }
}
