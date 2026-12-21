package com.voidreclaimer.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/**
 * The chunk areas a GameTest works in: force the chunk (or its 3 x 3), wait for it to tick, clear a cube round the spot and run the test
 * body. Moved here from {@code NaniteGameTests} (gametest-test-areas, 2026-12-04), where nearly every other class reached for them, so a
 * class in an area folder ({@code gametest/cc/}) imports a root harness class rather than the replicator's tests; {@code NaniteGameTests}
 * keeps one-line delegates until the last move batch rewrites its callers. {@code GameTestSpotsTest} reads every call to
 * {@code inLoadedArea} and {@code inEntityTickingArea} by the method's name, whichever class it is called through.
 */
public final class TestAreas {
    private TestAreas() {}

    /** Force-loads the chunk at {@code pos}, waits for it to tick entities, then runs the test body with a fresh area. */
    public static void inLoadedArea(GameTestHelper helper, BlockPos pos, int radius, Runnable body) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        WaitSpots.holds(helper, space, pos, "loaded area");
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        // Scheduled ticks set before this are dropped, so wait a few ticks; then wait for the chunk to really tick, which on a
        // slow machine (CI) or a fresh world takes longer than a fixed delay. A chunk that never ticks gives up after 100 ticks:
        // block tests do not need entity ticking. Tests that look up entities use inEntityTickingArea. Then it waits, however long, for the
        // chunk's block entities to tick (whenBlocksTick).
        helper.runAfterDelay(5, () -> waitTicking(helper, space, pos, 0, () -> whenBlocksTick(helper, space, pos, () -> {
            BlockPos.betweenClosed(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))
                    .forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            body.run();
        })));
    }

    /**
     * Like {@link #inLoadedArea}, but never starts before the chunk ticks entities, however long that takes (the test's own
     * timeout ends the wait): entities in a chunk that does not tick them neither move nor appear in lookups.
     */
    public static void inEntityTickingArea(GameTestHelper helper, BlockPos pos, int radius, Runnable body) {
        inEntityTickingArea(helper, TestPlayers.deepSpace(helper), pos, radius, body);
    }

    /** The same on any level. */
    public static void inEntityTickingArea(GameTestHelper helper, ServerLevel space, BlockPos pos, int radius, Runnable body) {
        WaitSpots.holds(helper, space, pos, "entity-ticking area");
        // A chunk ticks entities once its 5 x 5 is at full status. Forcing the eight neighbours loads them on the spot, so
        // only the outer ring is left to wait for.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz, true);
            }
        }
        // The outer ring is loaded here and now too, on this thread, which waits for its generation. Left to the forced tickets it loads
        // off-thread in wall time, while the GameTest server runs its ticks back to back: on the GitHub runner a test spent its whole
        // 400 ticks (363 ms) waiting for it and timed out (aHeldPigStandsStillOnTheWorldsFloorBesideItsShip, run 48352892620). Loaded,
        // the ring is kept by the forced neighbours' tickets, and the chunk ticks entities a tick or two later.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                space.getChunk((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz);
            }
        }
        helper.runAfterDelay(5, () -> whenEntitiesTick(helper, space, pos, () -> whenBlocksTick(helper, space, pos, () -> {
            BlockPos.betweenClosed(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))
                    .forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            body.run();
        })));
    }

    /** Runs {@code then} once the chunk at {@code pos} ticks entities, however long that takes: the test's own timeout ends the wait. */
    public static void whenEntitiesTick(GameTestHelper helper, ServerLevel level, BlockPos pos, Runnable then) {
        waitTicking(helper, level, pos, -100_000, then);
    }

    /**
     * Runs {@code then} once the block entities at {@code pos} tick ({@link PlotTicks#ticks}: the chunk at block-ticking status and its
     * entities loaded), however long that takes, paced in real time: the test's own timeout ends the wait. The level calls a forced chunk
     * entity-ticking as soon as its tickets say so, while its entities still load on the IO worker, and until they have, no block entity
     * in it ticks: on the GitHub runner an Anchor's never ticked in the 120 ticks its test gave it (the red main of 7e7bd588c, run
     * 50845736063). {@code tools/gametest.sh --entity-delay N} shows it.
     */
    public static void whenBlocksTick(GameTestHelper helper, ServerLevel level, BlockPos pos, Runnable then) {
        if (PlotTicks.ticks(level, pos)) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> whenBlocksTick(helper, level, pos, then));
        }
    }

    public static void waitTicking(GameTestHelper helper, ServerLevel space, BlockPos pos, int waited, Runnable then) {
        if (space.isPositionEntityTicking(pos) || waited >= 100) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> waitTicking(helper, space, pos, waited + 1, then));
        }
    }
}
