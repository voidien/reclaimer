package com.voidreclaimer.gametest;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * A real unload and reload of a vessel inside one GameTest (n1129h-test-real-reload), for tests of what a vessel keeps when Sable saves it
 * and loads it again, without a restart test's two servers. {@link #reload} adds to a sequence: it lets go of every forced chunk within
 * {@link RestartTests#RELEASE_RADIUS} of the vessel, waits until Sable has dropped the vessel and the chunk it stands in has unloaded,
 * forces those chunks again and waits until Sable has loaded the vessel again, as a new object with the same id, with every block of it
 * loaded. Each wait is on what it waits for, never a count of ticks, so it runs until the test's own timeout. {@link #away} is its
 * first half alone, with a step while the vessel is away, for a test of what happens as it loads.
 *
 * <p>It lets go of the forced chunks round the vessel, other tests' too: a test that calls it gets a batch of its own. Another ticket on
 * the chunk (a ship's, a relay's, a player's) keeps the vessel loaded, and the test times out naming the chunk's tickets. A test that
 * fails between the two waits leaves its vessel unloaded and kept by Sable, so its batch's {@code @AfterBatch} should load its chunk
 * and remove the vessel ({@code VesselReloadGameTests.tidy}).
 */
public final class VesselReloads {
    private VesselReloads() {}

    /** What one reload saw: the vessel before it and, once the sequence has passed the reload, the one Sable loaded again. */
    public static final class Reload {
        private ServerSubLevel before;
        private ServerSubLevel after;
        private UUID id;
        private ChunkPos chunk;
        private final List<ChunkPos> released = new ArrayList<>();

        /** The vessel as it was before the unload. */
        public ServerSubLevel before() {
            return before;
        }

        /** The vessel Sable loaded again; only after the sequence's reload steps have run. */
        public ServerSubLevel after() {
            if (after == null) {
                throw new IllegalStateException("the vessel has not been loaded again yet");
            }
            return after;
        }

        /** The chunk the vessel stood in when it was let go of. */
        public ChunkPos chunk() {
            return chunk;
        }

        /** The forced chunks the reload let go of and forced again. */
        public List<ChunkPos> released() {
            return List.copyOf(released);
        }
    }

    /**
     * Adds to {@code steps} a real unload and reload of the vessel {@code vessel} gives when the steps reach it (it is read then, not
     * now). Read the vessel Sable loaded again from the returned {@link Reload} in a later step.
     */
    public static Reload reload(GameTestHelper helper, GameTestSequence steps, ServerLevel level, Supplier<ServerSubLevel> vessel) {
        Reload reload = away(helper, steps, level, vessel, () -> {});
        steps.thenWaitUntil(() -> {
            ServerSubLevel back = loaded(level, reload.id);
            helper.assertTrue(back != null && back != reload.before, "Sable has not loaded the vessel " + reload.id + " again");
            for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(level, back)) {
                helper.assertTrue(level.isLoaded(p), "the vessel's block at " + p.toShortString() + " is not loaded yet");
            }
            reload.after = back;
        });
        return reload;
    }

    /**
     * The first half of {@link #reload}: adds to {@code steps} the unload of the vessel {@code vessel} gives when the steps reach it, then
     * {@code whileAway} (run while Sable has put it away), then forces its chunks again, with no wait for it to load: for a test of what
     * happens as it loads ({@code RockOrphanGameTests}). {@link Reload#after} is never set.
     */
    public static Reload away(GameTestHelper helper, GameTestSequence steps, ServerLevel level, Supplier<ServerSubLevel> vessel, Runnable whileAway) {
        Reload reload = new Reload();
        steps.thenExecute(() -> {
                    ServerSubLevel ship = vessel.get();
                    helper.assertTrue(ship != null && !ship.isRemoved(), "there is no loaded vessel to reload");
                    reload.before = ship;
                    reload.id = ship.getUniqueId();
                    var at = ship.logicalPose().position();
                    reload.chunk = new ChunkPos(BlockPos.containing(at.x, at.y, at.z));
                    for (long forced : level.getForcedChunks().toLongArray()) {
                        ChunkPos one = new ChunkPos(forced);
                        if (one.getChessboardDistance(reload.chunk) <= RestartTests.RELEASE_RADIUS) {
                            reload.released.add(one);
                            // Saved even on a run that skips saves, so the world blocks the test set in it come back (gametest-reload-world-chunk).
                            GameTestFilter.keepSaving(forced);
                            level.setChunkForced(one.x, one.z, false);
                        }
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(dropped(level, reload.id) && RestartTests.unloaded(level, reload.chunk),
                        "Sable has not dropped the vessel " + reload.id + " (" + (dropped(level, reload.id) ? "dropped" : "still loaded")
                                + ") or chunk " + reload.chunk + " has not unloaded: " + RestartTests.heldBy(level, reload.chunk)))
                .thenExecute(() -> {
                    whileAway.run();
                    for (ChunkPos one : reload.released) {
                        level.setChunkForced(one.x, one.z, true);
                    }
                });
        return reload;
    }

    /** The loaded vessel with this id in {@code level}, or null. */
    public static ServerSubLevel loaded(ServerLevel level, UUID id) {
        return SubLevelContainer.getContainer(level).getSubLevel(id) instanceof ServerSubLevel ship && !ship.isRemoved() ? ship : null;
    }

    private static boolean dropped(ServerLevel level, UUID id) {
        return loaded(level, id) == null;
    }
}
