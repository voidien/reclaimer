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
            helper.assertTrue(blocks > 2_400, "the ring has " + blocks + " blocks, not more than 2400");
            double turn = RigidBodyHandle.of(ring).getAngularVelocity(new Vector3d()).y;
            helper.assertTrue(Math.abs(turn - RingScene.SPIN) < RingScene.SPIN * 0.15, "the ring turns at " + turn + " rad/s, not near " + RingScene.SPIN);
            SweepTrace trace = ShipSweeper.trace(ring);
            long fast = trace == null ? 0 : trace.steps().stream().filter(step -> step.fast).count();
            helper.assertTrue(fast > 0, "the sweep kept no fast step of the ring: its floor goes " + RingScene.floorSpeed() + " b/s");
            helper.succeed();
        } finally {
            SubLevelContainer container = SubLevelContainer.getContainer(space);
            for (ServerSubLevel ship : RingScene.ships(space)) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }
}
