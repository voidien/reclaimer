package com.voidreclaimer.gametest;

import com.voidreclaimer.mixin.ChunkMapAccessor;
import com.voidreclaimer.mixin.DimensionDataStorageAccessor;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.mixin.EntitySectionManagerAccessor;
import com.voidreclaimer.mixin.ServerLevelEntitiesAccessor;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.IOUtilities;

/** For GameTests that span a restart: see {@code tools/restart-test.sh}. */
public final class RestartTests {
    /** What {@code tools/restart-test.sh} looks for in the log. */
    private static final String CRASHED = "VR_RESTART_CRASHED";

    /**
     * How far round the chunk {@link #unloadOnly} lets forced chunks go, in chunks: a forced chunk's ticket (level 31) keeps a holder on every
     * chunk whose level stays within {@link ChunkLevel#MAX_LEVEL}, and a chunk whose holder stays is never written by an unload.
     */
    public static final int RELEASE_RADIUS = ChunkLevel.MAX_LEVEL - 31;

    /** What the first test to fail in this JVM failed with. */
    @Nullable
    private static volatile Throwable failed;

    static {
        WarmRuns.onBegin(() -> failed = null);
    }

    private RestartTests() {}

    /** A test has failed ({@code GameTestTimeMixin}). */
    public static void noteFailure(Throwable error) {
        if (failed == null) {
            failed = error;
        }
    }

    /**
     * Ends the JVM on the spot, with nothing saved and no shutdown hook run: what a power cut or a JVM crash does. Unlike
     * {@link TestPlayers#rejoin}, which is a clean logout.
     *
     * <p>Not after a check of the first half has failed: vanilla's sequence notes the failure and goes on to its next step, and a JVM ended
     * there never says so, so the pair passed with a first half that had shown nothing (found 2026-12-23 in {@code ShipCrashSaveGameTests}).
     */
    public static void crash() {
        if (failed != null) {
            throw new IllegalStateException("no crash: a check before it failed: " + failed.getMessage());
        }
        System.out.println(CRASHED);
        System.out.flush();
        Runtime.getRuntime().halt(42);
    }

    /**
     * Writes {@code level}'s saved data and waits until it is on the disk, then checks that it is: each file the save wrote holds what its
     * data says now. {@code getDataStorage().save()} alone only hands the writes to NeoForge's save thread ({@code IOUtilities.withIOWorker}),
     * which a {@link #crash()} at once can beat; {@code level.save(null, true, false)} and a {@code saveEverything} with flush wait too,
     * {@code level.save(null, false, false)} does not. A first half that saves the level's data on its own, before a crash, calls this.
     */
    public static void saveLevelData(ServerLevel level) {
        DimensionDataStorageAccessor storage = (DimensionDataStorageAccessor) level.getDataStorage();
        Map<String, SavedData> dirty = new LinkedHashMap<>();
        storage.void_reclaimer$cache().forEach((name, data) -> {
            if (data != null && data.isDirty()) {
                dirty.put(name, data);
            }
        });
        level.getDataStorage().save();
        IOUtilities.waitUntilIOWorkerComplete();
        dirty.forEach((name, data) -> {
            File file = storage.void_reclaimer$dataFile(name);
            CompoundTag written;
            try {
                written = NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap()).getCompound("data");
            } catch (IOException e) {
                throw new GameTestAssertException("the level's saved data " + name + " isn't on the disk after the save: " + e);
            }
            CompoundTag now = data.save(new CompoundTag(), level.registryAccess());
            if (!written.equals(now)) {
                throw new GameTestAssertException("the disk's " + file + " doesn't hold the level's saved data " + name + " as saved");
            }
        });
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
    public static boolean unloaded(ServerLevel level, ChunkPos chunk) {
        ChunkMap map = level.getChunkSource().chunkMap;
        return map.getVisibleChunkIfPresent(chunk.toLong()) == null
                && !((ChunkMapAccessor) map).void_reclaimer$pendingUnloads().containsKey(chunk.toLong())
                && !level.areEntitiesLoaded(chunk.toLong());
    }

    public static String heldBy(ServerLevel level, ChunkPos chunk) {
        var tickets = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets().get(chunk.toLong());
        return "its own tickets " + (tickets == null ? "none" : tickets.toString()) + ", entities loaded " + level.areEntitiesLoaded(chunk.toLong());
    }
}
