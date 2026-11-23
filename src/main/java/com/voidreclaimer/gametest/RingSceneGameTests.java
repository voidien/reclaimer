package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.RingScene;
import com.voidreclaimer.debug.SweepTrace;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipSweeper;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * The {@code ring} test scene (n1116z-scene-spin-ring) builds what it promises: one ship, the ring, with the four vessels docked to its
 * clamps by the clamps' own {@code dock} (so none is left a ship of its own), turning at the scene's spin, and swept for its turn alone.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RingSceneGameTests {
    private RingSceneGameTests() {}

    /**
     * The scene built twice: one ship named {@value RingScene#NAME}, no vessel of its own, four clamps each holding a vessel, more than 2,400
     * blocks, its spin near {@link RingScene#SPIN} after a second, and fast steps in the sweep's trace for it. Its own batch: a ring this size
     * turning at 35 blocks a second is no neighbour for another ship test.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_ring")
    public static void theRingSceneIsOneSpinningShipWithFourVesselsDockedEvenBuiltTwice(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.RING);
        ServerLevel space = TestPlayers.deepSpace(helper);
        // The ring is 85 blocks across: its seven by seven chunks, not the three by three the helper forces.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                space.setChunkForced((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz, true);
            }
        }
        NaniteGameTests.inEntityTickingArea(helper, space, origin, 2, () -> {
            TestScenes.build(space, TestScenes.Scene.RING, null);
            // Built again once the first ring has docked its vessels and turned: the second takes it away and starts over.
            afterDocking(helper, space, 10, () -> {
                TestScenes.build(space, TestScenes.Scene.RING, null);
                afterDocking(helper, space, 20, () -> read(helper, space));
            });
        });
    }

    /**
     * The scene built where no one is, as the {@code scene} command builds it (the player is moved there after): the ring and its vessels
     * are unloaded the tick after, and nothing docks or turns until someone comes and they are loaded again; then it all does, as it does
     * for a ring built in view (n1122c, found in a client by the Omen: the docking round found no ring, gave up, and the ring never turned).
     * The first clamp docks no sooner than the settle time after the ring is back. Its own batch, for the same reason as the other.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "scene_ring_unloaded")
    public static void aRingBuiltWhereNoOneStandsDocksAndTurnsOnceItIsLoaded(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.RING);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestScenes.build(space, TestScenes.Scene.RING, null);
        // Long enough for the scene's first look (10 ticks) to find the ring gone, and a second or two of nobody there.
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(RingScene.ships(space).isEmpty(), "the ring was still loaded with no one near: " + RingScene.ships(space).stream().map(ship -> String.valueOf(ship.getName())).toList());
            helper.assertTrue(RingScene.docking(space), "the scene gave up waiting for the ring in a second or two");
            // Someone comes: the ring's seven by seven chunks load, and the ring and its vessels come back.
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    space.setChunkForced((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz, true);
                }
            }
            watchFirstDock(helper, space, new long[] {-1L}, () -> afterDocking(helper, space, 20, () -> read(helper, space)));
        });
    }

    /**
     * How many chunks each way round the big ring's middle the test forces. Sable unloads a ship whose bounding box, widened by a block, reaches
     * a chunk that is not loaded, and that box is the ring's turned by its spin: a ring about 90 blocks across the middle (the wall 82 out, a clamp
     * and its vessel past it) has a box 127 blocks out when it has turned an eighth, which is eight chunks, not the six the scene waits for
     * ({@code SceneArrival.BIG_RING_RADIUS}: the player's own chunks are far more). With six, the ring was unloaded sixteen ticks after its last
     * vessel docked, with all of its 169 chunks still loaded.
     */
    private static final int BIG_RING_FORCED = 8;

    /**
     * The {@code bigring} scene (the owner's yes of 2026-11-23, row t1122c-ring-choices): the ring at twice the radius is assembled whole under
     * the raised cap (the old cap of 4,000 blocks would cut it: it has about 5,000), and it docks its four vessels and turns at its own,
     * slower spin, its floor going faster than the ring's. Its own batch, for its size.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "scene_bigring")
    public static void theBigRingSceneIsAssembledWholeUnderTheRaisedCapAndTurnsAtItsOwnSpin(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.BIGRING);
        RingScene.Size size = RingScene.Size.BIG;
        ServerLevel space = TestPlayers.deepSpace(helper);
        forceAround(space, origin, BIG_RING_FORCED, true);
        NaniteGameTests.inEntityTickingArea(helper, space, origin, 2, () -> {
            TestScenes.build(space, TestScenes.Scene.BIGRING, null);
            ServerSubLevel ring = RingScene.ships(space).stream().filter(ship -> RingScene.NAME.equals(ship.getName())).findFirst().orElse(null);
            helper.assertTrue(ring != null, "the big ring was not built");
            int expected = wallCells(size) + RingScene.SIDES.length;
            int has = StationAssembly.blocksOf(space, ring).size();
            helper.assertTrue(expected > RingScene.Size.RING.blocks(), "the big ring's " + expected + " blocks fit the old cap: the scene proves nothing about the cap");
            helper.assertTrue(has == expected, "the big ring was assembled with " + has + " blocks, not the " + expected + " it has: the assembly cap cut it");
            watchBigRing(helper, space, origin, 0, 0, new String[] {"it was never seen"}, () -> {
                // Read first: letting the chunks go unloads the ring, and the read then finds no ship.
                try {
                    read(helper, space, size);
                } finally {
                    forceAround(space, origin, BIG_RING_FORCED, false);
                }
            });
        });
    }

    /**
     * Polls each tick: while the ring is docking nothing is read; {@code 20} ticks after it is done {@code then} runs. A ring that goes away
     * on the way (it was there a tick before) fails at that tick with what was seen the tick before and what is seen now, as the end of the
     * test finding no ship at all says nothing of when or why.
     */
    private static void watchBigRing(GameTestHelper helper, ServerLevel space, BlockPos origin, int tick, int doneFor, String[] last, Runnable then) {
        boolean here = RingScene.ships(space).stream().anyMatch(ship -> RingScene.NAME.equals(ship.getName()));
        if (here) {
            last[0] = "tick " + tick + ": " + sample(space, origin);
        } else if (!last[0].startsWith("it was never")) {
            helper.fail("the big ring went away at tick " + tick + " after the build; the tick before, " + last[0] + "; now, " + sample(space, origin));
            return;
        }
        int done = RingScene.docking(space) ? 0 : doneFor + 1;
        if (done >= 20) {
            VoidReclaimer.LOGGER.info("big ring {} ticks after its last dock, {} ticks after the build: {}", done, tick, sample(space, origin));
            then.run();
        } else if (tick >= 600) {
            helper.fail("the big ring was still docking after " + tick + " ticks: " + last[0]);
        } else {
            helper.runAfterDelay(1, () -> watchBigRing(helper, space, origin, tick + 1, done, last, then));
        }
    }

    /**
     * What the scene's level looks like now, for a failure's message: the ships, the ring's spin and box (the chunks Sable asks to be loaded
     * are the box's, widened by a block), whether it still docks and how many of the chunks forced round it are loaded.
     */
    private static String sample(ServerLevel space, BlockPos origin) {
        List<ServerSubLevel> ships = RingScene.ships(space);
        ServerSubLevel ring = ships.stream().filter(ship -> RingScene.NAME.equals(ship.getName())).findFirst().orElse(null);
        int loaded = 0;
        int all = (2 * BIG_RING_FORCED + 1) * (2 * BIG_RING_FORCED + 1);
        for (int dx = -BIG_RING_FORCED; dx <= BIG_RING_FORCED; dx++) {
            for (int dz = -BIG_RING_FORCED; dz <= BIG_RING_FORCED; dz++) {
                if (space.getChunkSource().getChunkNow((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz) != null) {
                    loaded++;
                }
            }
        }
        String spin = "no ring";
        if (ring != null) {
            var box = ring.boundingBox();
            spin = "spin " + RigidBodyHandle.of(ring).getAngularVelocity(new Vector3d()).y
                    + ", box x " + (int) (box.minX() - origin.getX()) + " to " + (int) (box.maxX() - origin.getX())
                    + " z " + (int) (box.minZ() - origin.getZ()) + " to " + (int) (box.maxZ() - origin.getZ()) + " from the middle";
        }
        return ships.size() + " ships (" + ships.stream().map(ship -> String.valueOf(ship.getName())).toList() + "), " + spin + ", docking " + RingScene.docking(space) + ", " + loaded + " of " + all
                + " chunks loaded, all sub-levels " + SubLevelContainer.getContainer(space).getAllSubLevels().size();
    }

    /** Forces (or lets go) the chunks within {@code radius} chunks of {@code origin}. */
    private static void forceAround(ServerLevel space, BlockPos origin, int radius, boolean force) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                space.setChunkForced((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz, force);
            }
        }
    }

    /**
     * Polls each tick: the tick the ring is first in the level's list again is kept in {@code backAt[0]}; when the first clamp holds a vessel,
     * that came {@link RingScene#SETTLE_TICKS} ticks after the ring was back (a tick less is allowed for the order the two look in), as a
     * new ship's does, and not at the scene's first look at it. Then {@code then} runs.
     */
    private static void watchFirstDock(GameTestHelper helper, ServerLevel space, long[] backAt, Runnable then) {
        long now = space.getGameTime();
        if (backAt[0] < 0 && RingScene.ships(space).stream().anyMatch(ship -> RingScene.NAME.equals(ship.getName()))) {
            backAt[0] = now;
        }
        if (backAt[0] >= 0 && dockedClamps(space) > 0) {
            helper.assertTrue(now - backAt[0] >= RingScene.SETTLE_TICKS - 1,
                    "a clamp docked " + (now - backAt[0]) + " ticks after the ring was back, not " + RingScene.SETTLE_TICKS + " or more: it did not settle first");
            then.run();
        } else {
            helper.runAfterDelay(1, () -> watchFirstDock(helper, space, backAt, then));
        }
    }

    /** How many clamps of the ring hold a vessel now. */
    private static int dockedClamps(ServerLevel space) {
        int docked = 0;
        for (ServerSubLevel ship : RingScene.ships(space)) {
            if (!RingScene.NAME.equals(ship.getName())) {
                continue;
            }
            for (BlockPos block : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(block) instanceof DockingClampBlockEntity clamp && clamp.isDocked()) {
                    docked++;
                }
            }
        }
        return docked;
    }

    /** Runs {@code then} {@code ticks} after the ring has docked its vessels and been set turning (it docks one clamp every few ticks). */
    private static void afterDocking(GameTestHelper helper, ServerLevel space, int ticks, Runnable then) {
        if (RingScene.docking(space)) {
            helper.runAfterDelay(2, () -> afterDocking(helper, space, ticks, then));
        } else {
            helper.runAfterDelay(ticks, then);
        }
    }

    private static void read(GameTestHelper helper, ServerLevel space) {
        read(helper, space, RingScene.Size.RING);
    }

    /** How many blocks the wall of a ring of {@code size} has (without its clamps). */
    private static int wallCells(RingScene.Size size) {
        int edge = size.radius() + RingScene.THICK + 1;
        int cells = 0;
        for (int x = -edge; x <= edge; x++) {
            for (int y = -RingScene.HALF; y <= RingScene.HALF; y++) {
                for (int z = -edge; z <= edge; z++) {
                    if (RingScene.wall(size, x, y, z)) {
                        cells++;
                    }
                }
            }
        }
        return cells;
    }

    private static void read(GameTestHelper helper, ServerLevel space, RingScene.Size size) {
        try {
            List<ServerSubLevel> ships = RingScene.ships(space);
            String names = ships.stream().map(ship -> String.valueOf(ship.getName())).toList().toString();
            helper.assertTrue(ships.size() == 1 && RingScene.NAME.equals(ships.get(0).getName()),
                    "the scene left " + ships.size() + " ships, not the ring alone: " + names);
            ServerSubLevel ring = ships.get(0);
            List<DockingClampBlockEntity> clamps = new ArrayList<>();
            for (BlockPos block : Ships.blocksOf(space, ring)) {
                if (space.getBlockEntity(block) instanceof DockingClampBlockEntity clamp) {
                    clamps.add(clamp);
                }
            }
            helper.assertTrue(clamps.size() == 4, "the ring has " + clamps.size() + " clamps, not 4");
            for (DockingClampBlockEntity clamp : clamps) {
                helper.assertTrue(clamp.isDocked(), "a clamp holds no vessel: " + clamp.status() + " at " + clamp.getBlockPos());
            }
            int blocks = StationAssembly.blocksOf(space, ring).size();
            int wall = wallCells(size) + RingScene.SIDES.length;
            helper.assertTrue(blocks >= wall && blocks > 2_400, "the ring has " + blocks + " blocks, not the " + wall + " of its wall and clamps and the vessels it took in");
            double turn = RigidBodyHandle.of(ring).getAngularVelocity(new Vector3d()).y;
            helper.assertTrue(Math.abs(turn - size.spin()) < size.spin() * 0.15, "the ring turns at " + turn + " rad/s, not near " + size.spin());
            SweepTrace trace = ShipSweeper.trace(ring);
            long fast = trace == null ? 0 : trace.steps().stream().filter(step -> step.fast).count();
            helper.assertTrue(fast > 0, "the sweep kept no fast step of the ring: its floor goes " + size.floorSpeed() + " b/s");
            helper.succeed();
        } finally {
            SubLevelContainer container = SubLevelContainer.getContainer(space);
            for (ServerSubLevel ship : RingScene.ships(space)) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }
}
