package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.mixin.LevelChunkInvoker;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Waits for a new ship's plot to tick before a test asks what its block entities did. A block entity ticks only while
 * {@code LevelChunk.isTicking} says so, which needs its chunk at block-ticking status and the chunk's entities loaded; a new ship's plot
 * chunk loads its entities on the IO worker, in real time, while the GameTest server ticks unthrottled (101 ticks in 284 ms on CI), so a
 * new ship's plot can take more of a test's ticks than its timeout (the tug-clamp red main on c3dd68c5f, 2026-12-11). Every check here that
 * finds a plot not yet ticking holds the server thread {@link #PACE_MILLIS}, so the wait is paced in real time, as
 * {@code CCRealComputerGameTests.pace} paces a computer. {@code tools/gametest.sh --chunk-delay N} holds plot chunks back N ticks
 * ({@code GameTestPlotDelayMixin}, through the same {@code isTicking}), which shows a test that does not wait. Moved here from
 * {@code AsteroidTugGameTests} and {@code AeronauticsGameTests} (plot-ticks-harness, 2026-12-11).
 */
public final class PlotTicks {
    private PlotTicks() {}

    /** How long each check holds the server thread while a plot does not tick yet. */
    static final long PACE_MILLIS = 10;

    /** After this many ticks of waiting, {@link #whenAboardTicks} logs which chunk holds it up, once, so a timeout names it. */
    private static final int SAY_AFTER = 60;

    /** Whether the block entity at {@code pos} (in a ship's plot, or anywhere) ticks now; paced while it does not. */
    public static boolean ticks(ServerLevel level, BlockPos pos) {
        boolean ticks = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) instanceof LevelChunk loaded
                && ((LevelChunkInvoker) loaded).void_reclaimer$isTicking(pos);
        if (!ticks) {
            pace();
        }
        return ticks;
    }

    /**
     * For a {@code thenWaitUntil}: fails, naming why, until every one of {@code blocks} ticks. {@code what} names them in the message
     * ("the tug and the clamp"); the last message is the test's failure if its timeout comes first.
     */
    public static void assertTicks(GameTestHelper helper, ServerLevel level, String what, BlockPos... blocks) {
        for (BlockPos pos : blocks) {
            if (!ticks(level, pos)) {
                helper.fail("the new ship's plot under " + what + " doesn't tick yet, so no block entity aboard has run: " + pos.toShortString()
                        + " is " + state(level, pos) + " (PlotTicks)");
            }
        }
    }

    /** Why {@link #ticks} says no, for a failure's message. */
    public static String state(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? "in a chunk not loaded" : "in a chunk at status " + chunk.getFullStatus() + ", entities "
                + (level.areEntitiesLoaded(ChunkPos.asLong(pos)) ? "loaded" : "not loaded");
    }

    /** Whether every plot chunk of {@code ship} that holds a block entity ticks now; paced while one does not. */
    public static boolean aboard(ServerSubLevel ship) {
        if (notTicking(ship) != null) {
            pace();
            return false;
        }
        return true;
    }

    /** For a {@code thenWaitUntil}: fails, naming the chunk that holds it up, until every block entity aboard {@code ship} ticks. */
    public static void assertAboard(GameTestHelper helper, ServerSubLevel ship, String what) {
        if (!aboard(ship)) {
            LevelChunk late = notTicking(ship);
            helper.fail("the new ship's plot under " + what + " doesn't tick yet, so no block entity aboard has run: chunk "
                    + (late == null ? "?" : late.getPos() + " is " + state((ServerLevel) late.getLevel(), late.getPos().getWorldPosition())) + " (PlotTicks)");
        }
    }

    /**
     * Runs {@code then} {@code ticks} after every block entity of {@code ship} is ticking, however long that takes: the test's own timeout ends
     * the wait. With no ship there is nothing to wait for, and the test says what it found.
     */
    public static void whenAboardTicks(GameTestHelper helper, Supplier<ServerSubLevel> ship, int ticks, Runnable then) {
        whenAboardTicks(helper, ship, ticks, then, 0);
    }

    private static void whenAboardTicks(GameTestHelper helper, Supplier<ServerSubLevel> ship, int ticks, Runnable then, int waited) {
        ServerSubLevel found = ship.get();
        if (found != null && !aboard(found)) {
            if (waited == SAY_AFTER) {
                LevelChunk late = notTicking(found);
                VoidReclaimer.LOGGER.warn("PlotTicks: ship {}'s plot still doesn't tick {} ticks in: chunk {} is {}", found.getUniqueId(), waited,
                        late == null ? "?" : late.getPos(), late == null ? "?" : state((ServerLevel) late.getLevel(), late.getPos().getWorldPosition()));
            }
            helper.runAfterDelay(1, () -> whenAboardTicks(helper, ship, ticks, then, waited + 1));
        } else if (ticks > 0) {
            helper.runAfterDelay(ticks, then);
        } else {
            then.run();
        }
    }

    /** The first of {@code ship}'s plot chunks that holds a block entity and does not tick, or null. */
    private static LevelChunk notTicking(ServerSubLevel ship) {
        for (var holder : ship.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk != null && !chunk.getBlockEntities().isEmpty()
                    && !((LevelChunkInvoker) chunk).void_reclaimer$isTicking(chunk.getPos().getWorldPosition())) {
                return chunk;
            }
        }
        return null;
    }

    private static void pace() {
        try {
            Thread.sleep(PACE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
