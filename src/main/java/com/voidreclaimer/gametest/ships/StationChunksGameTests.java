package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ForcedChunksSavedData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Station Core keeps its station loaded with nobody near (the owner's answer of 2026-12-21, row n1221b-away-loading): a ticking chunk
 * ticket on the chunk it stands in, let go when the core is broken, and let go by the check when its station has gone another way.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationChunksGameTests {
    /** Past the checks that let a missing station go: a check every 100 ticks, three misses in a row. */
    private static final int LET_GO = 100 * 4 + 20;

    private StationChunksGameTests() {}

    /** Whether any mod's saved ticking chunk ticket owned by an id (NeoForge's entity tickets) is on {@code chunk}. */
    private static boolean ticketOn(ServerLevel level, long chunk) {
        ForcedChunksSavedData saved = level.getDataStorage().get(ForcedChunksSavedData.factory(), ForcedChunksSavedData.FILE_ID);
        return saved != null && saved.getEntityForcedChunks().getTickingChunks().values().stream().anyMatch(chunks -> chunks.contains(chunk));
    }

    /**
     * The core's own tick holds its chunk, still holds it after the checks that let a missing station go (so a live core is never taken
     * for a gone one), and breaking it lets go at once.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aStationCoreKeepsItsChunkLoadedUntilItIsBroken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_575_000, 80, 0);
        // Watched every tick from the first hold until the break: a sweep that lets a live core go is taken back at the core's next look,
        // so only a watch that never misses a tick sees the gap.
        UUID[] watched = {null};
        long[] gapAt = {-1L};
        helper.onEachTick(() -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            if (watched[0] != null && gapAt[0] < 0 && StationChunks.held(level, watched[0]).isEmpty()) {
                gapAt[0] = level.getGameTime();
            }
        });
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            long chunk = ChunkPos.asLong(pos);
            space.setBlockAndUpdate(pos, ModBlocks.STATION_CORE.get().defaultBlockState());
            UUID id = ((StationCoreBlockEntity) space.getBlockEntity(pos)).id();
            helper.assertTrue(!ticketOn(space, chunk), "a ticket was on the chunk before the core looked");
            Runnable tidy = () -> {
                space.removeBlock(pos, false);
                StationChunks.keep(space, id, LongSet.of());
            };
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(StationChunks.held(space, id).equals(LongSet.of(chunk)),
                            "the core's tick holds " + StationChunks.held(space, id)))
                    .thenExecute(() -> {
                        helper.assertTrue(ticketOn(space, chunk), "the core's chunk has no ticket");
                        watched[0] = id;
                    })
                    .thenIdle(LET_GO)
                    .thenExecute(() -> {
                        try {
                            watched[0] = null;
                            helper.assertTrue(gapAt[0] < 0, "a live core's chunk was let go in game tick " + gapAt[0]);
                            helper.assertTrue(StationChunks.held(space, id).equals(LongSet.of(chunk)),
                                    "after the checks a live core holds " + StationChunks.held(space, id));
                            helper.assertTrue(ticketOn(space, chunk), "after the checks the live core's ticket is gone");
                            space.removeBlock(pos, false);
                            helper.assertTrue(StationChunks.held(space, id).isEmpty(), "a broken core still holds " + StationChunks.held(space, id));
                            helper.assertTrue(!ticketOn(space, chunk), "a broken core left its ticket");
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /** A station that went without its core's removal being seen (here: none ever stood there) is let go after a few checks. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aHeldStationWithNoCoreIsLetGo(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        UUID gone = UUID.randomUUID();
        long chunk = ChunkPos.asLong(new BlockPos(1_576_000, 80, 0));
        StationChunks.keep(space, gone, LongSet.of(chunk));
        helper.assertTrue(ticketOn(space, chunk), "the ticket was not added");
        helper.runAfterDelay(LET_GO, () -> {
            try {
                helper.assertTrue(StationChunks.held(space, gone).isEmpty(), "a station with no core still holds " + StationChunks.held(space, gone));
                helper.assertTrue(!ticketOn(space, chunk), "a station with no core kept its ticket");
            } finally {
                StationChunks.keep(space, gone, LongSet.of());
            }
            helper.succeed();
        });
    }
}
