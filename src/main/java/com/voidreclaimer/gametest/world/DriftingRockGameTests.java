package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.api.event.AsteroidDriftEvent;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Drifting asteroids, plan PR 1 (build order step 8): a small rock as the generator left it lifts whole into a ship and drifts off. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DriftingRockGameTests {
    private DriftingRockGameTests() {}

    /**
     * A small rock may lift only while it is as the generator left it: a block built beside it, one mined out, or one of another kind
     * keeps it still; a snow layer settled on it does not. Lifted, every block of it, and the snow on it, leaves the world for one ship
     * named as a drifting rock, which goes at the push it was given and turns at its tumble.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSmallRockLiftsWholeAndDriftsOff(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(345_600, 230, 11_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 10, () -> {
            AsteroidBody body = new AsteroidBody(Vec3.atCenterOf(pos), 4, 3.5, 3.8, DustKinds.SILICATE, 99L, AsteroidBody.Size.SMALL);
            List<BlockPos> blocks = DriftingRocks.blocksOf(body);
            BlockState rock = AsteroidChunkGenerator.blockFor(body.kind());
            blocks.forEach(at -> space.setBlock(at, rock, 3));
            helper.assertTrue(blocks.size() > 100, "the test rock has " + blocks.size() + " blocks");
            helper.assertTrue(DriftingRocks.untouched(space, body, blocks), "a rock as placed is not untouched");

            BlockPos top = blocks.stream().max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            BlockPos beside = top.above();
            space.setBlock(beside, Blocks.OAK_PLANKS.defaultBlockState(), 3);
            helper.assertFalse(DriftingRocks.untouched(space, body, blocks), "a rock with a block built on it may lift");
            space.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);

            space.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
            helper.assertFalse(DriftingRocks.untouched(space, body, blocks), "a rock with a block mined out may lift");
            space.setBlock(top, Blocks.OAK_PLANKS.defaultBlockState(), 3);
            helper.assertFalse(DriftingRocks.untouched(space, body, blocks), "a rock with a block of another kind in it may lift");
            space.setBlock(top, rock, 3);
            helper.assertTrue(DriftingRocks.untouched(space, body, blocks), "the rock put back is not untouched");
            // As every real rock high in deep space has after rain: a snow layer on its top (the drift why of 2026-11-19).
            space.setBlock(beside, Blocks.SNOW.defaultBlockState(), 3);
            helper.assertTrue(DriftingRocks.untouched(space, body, blocks), "a rock with snow settled on it is not untouched");

            ServerSubLevel ship = DriftingRocks.lift(space, blocks, new DriftingRocks.Motion(new Vector3d(0.8, 0, 0), new Vector3d(0, 0.1, 0)));
            helper.assertTrue(ship != null, "Sable made no ship of the rock");
            helper.assertTrue(DriftingRocks.NAME.equals(ship.getName()), "the lifted rock is named " + ship.getName());
            helper.assertTrue(DriftingRocks.drifting(space).contains(ship), "the lifted rock is not among the drifting ones");
            long left = blocks.stream().filter(at -> !space.getBlockState(at).isAir()).count();
            helper.assertTrue(left == 0, left + " blocks of the rock stayed in the world");
            helper.assertTrue(space.getBlockState(beside).isAir(), "the snow on the rock stayed in the world as " + space.getBlockState(beside));
            long snow = com.voidreclaimer.station.StationAssembly.blocksOf(space, ship).stream().filter(at -> space.getBlockState(at).is(Blocks.SNOW)).count();
            helper.assertTrue(snow == 1, "the drifting rock carries " + snow + " snow layers, not the one on it");
            int dropped = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(12)).size();
            helper.assertTrue(dropped == 0, "the lift dropped " + dropped + " items");
            Vector3dc start = new Vector3d(ship.logicalPose().position());
            helper.runAfterDelay(40, () -> {
                Vector3dc now = ship.logicalPose().position();
                double east = now.x() - start.x();
                double aside = Math.hypot(now.y() - start.y(), now.z() - start.z());
                Vector3d spin = RigidBodyHandle.of(ship).getAngularVelocity(new Vector3d());
                remove(space, ship);
                helper.assertTrue(east > 1.2 && east < 2.0 && aside < 0.3,
                        String.format(Locale.ROOT, "in 40 ticks at 0.8 a second the rock went %.3f east and %.3f aside", east, aside));
                helper.assertTrue(Math.abs(spin.y - 0.1) < 0.02 && Math.abs(spin.x) < 0.02 && Math.abs(spin.z) < 0.02,
                        String.format(Locale.ROOT, "the rock tumbles at %.3f, %.3f, %.3f, not 0.1 about up", spin.x, spin.y, spin.z));
                helper.succeed();
            });
        });
    }

    /**
     * The drift by itself, plan PR 2 ({@link DriftingRocks#look}): near a player, the chosen one of two untouched small rocks lifts and the
     * other stays; an addon's change to the push takes ({@code AsteroidDriftEvent}); and the rock lifted is never lifted again.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLookLiftsTheChosenRockNearAPlayerAndLeavesTheOther(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(344_400, 230, 11_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 20, () -> {
            AsteroidBody chosen = rock(space, pos.offset(-10, 0, 0), true, 0);
            AsteroidBody other = rock(space, pos.offset(10, 0, 0), false, 0);
            List<BlockPos> chosenBlocks = place(space, chosen);
            List<BlockPos> otherBlocks = place(space, other);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 14, pos.getZ() + 0.5);
            player.addTag(TestEventListeners.DRIFT_EAST);
            TestEventListeners.ASTEROID_DRIFTS.removeIf(event -> event.getPlayer() == player);
            List<ServerSubLevel> lifted = DriftingRocks.look(space, player, List.of(chosen, other), settings(12, Vec3.ZERO));
            List<AsteroidDriftEvent> told = TestEventListeners.ASTEROID_DRIFTS.stream().filter(event -> event.getPlayer() == player).toList();
            ServerSubLevel ship = lifted.isEmpty() ? null : lifted.get(0);
            if (lifted.size() != 1 || told.size() != 1) {
                lifted.forEach(each -> remove(space, each));
                TestPlayers.remove(player);
                helper.fail("a look lifted " + lifted.size() + " rocks and told addons of " + told.size() + ", not the one chosen");
            }
            long chosenLeft = chosenBlocks.stream().filter(at -> !space.getBlockState(at).isAir()).count();
            long otherLeft = otherBlocks.stream().filter(at -> !space.getBlockState(at).isAir()).count();
            AsteroidDriftEvent event = told.get(0);
            boolean toldRight = event.getMiddle().equals(chosen.center()) && event.getBlocks().size() == chosenBlocks.size() && event.getRadius() == chosen.radius();
            List<ServerSubLevel> again = DriftingRocks.look(space, player, List.of(chosen, other), settings(12, Vec3.ZERO));
            Vector3dc start = new Vector3d(ship.logicalPose().position());
            helper.runAfterDelay(20, () -> {
                double east = ship.logicalPose().position().x() - start.x();
                remove(space, ship);
                again.forEach(each -> remove(space, each));
                TestPlayers.remove(player);
                helper.assertTrue(chosenLeft == 0, chosenLeft + " blocks of the chosen rock stayed in the world");
                helper.assertTrue(otherLeft == otherBlocks.size(), "the rock not chosen lost " + (otherBlocks.size() - otherLeft) + " blocks");
                helper.assertTrue(toldRight, "addons were told of another rock: " + event.getMiddle() + ", " + event.getBlocks().size() + " blocks");
                helper.assertTrue(again.isEmpty(), "a second look lifted " + again.size() + " more");
                helper.assertTrue(east > 1.5 && east < 2.5,
                        String.format(Locale.ROOT, "in 20 ticks at the 2 blocks a second an addon set, the rock went %.3f east", east));
                helper.succeed();
            });
        });
    }

    /**
     * A chosen, untouched rock near a player stays where it is while the player already has its most drifting rocks round it, while it lies
     * too near the spawn, and when an addon cancels; a cancelled one is not asked again at once.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLookLiftsNothingPastTheMostNearTheSpawnOrWhenAnAddonSaysNo(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(344_800, 230, 11_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 10, () -> {
            AsteroidBody chosen = rock(space, pos, true, 1);
            List<BlockPos> blocks = place(space, chosen);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 14, pos.getZ() + 0.5);
            TestEventListeners.ASTEROID_DRIFTS.removeIf(event -> event.getPlayer() == player);
            int full = DriftingRocks.look(space, player, List.of(chosen), settings(0, Vec3.ZERO)).size();
            int nearSpawn = DriftingRocks.look(space, player, List.of(chosen), settings(12, chosen.center().add(500, 0, 0))).size();
            player.addTag(TestEventListeners.NO_DRIFT);
            int cancelled = DriftingRocks.look(space, player, List.of(chosen), settings(12, Vec3.ZERO)).size();
            long told = TestEventListeners.ASTEROID_DRIFTS.stream().filter(event -> event.getPlayer() == player).count();
            player.removeTag(TestEventListeners.NO_DRIFT);
            List<ServerSubLevel> soon = DriftingRocks.look(space, player, List.of(chosen), settings(12, Vec3.ZERO));
            soon.forEach(each -> remove(space, each));
            TestPlayers.remove(player);
            long left = blocks.stream().filter(at -> !space.getBlockState(at).isAir()).count();
            helper.assertTrue(full == 0, "a rock lifted near a player with its most drifting rocks round it");
            helper.assertTrue(nearSpawn == 0, "a rock 500 blocks from the spawn lifted");
            helper.assertTrue(cancelled == 0 && told == 1, "an addon's no: " + cancelled + " lifted, told " + told + " times");
            helper.assertTrue(soon.isEmpty(), "a rock an addon said no to was lifted at the next look");
            helper.assertTrue(left == blocks.size(), "the rock lost " + (blocks.size() - left) + " blocks");
            helper.succeed();
        });
    }

    /**
     * A test rock about {@code at}: one the default share chooses, or one it doesn't, by the {@code nth} such seed from 1, so tests running
     * side by side never share one (a rock waits by its seed); a wait an earlier run left for it is forgotten.
     */
    private static AsteroidBody rock(ServerLevel space, BlockPos at, boolean chosen, int nth) {
        long seed = 0L;
        for (int found = -1; found < nth; ) {
            seed++;
            if (DriftingRocks.chosen(seed, 0.25) == chosen) {
                found++;
            }
        }
        DriftingRocks.forget(space, seed);
        return new AsteroidBody(Vec3.atCenterOf(at), 4, 3.5, 3.8, DustKinds.SILICATE, seed, AsteroidBody.Size.SMALL);
    }

    private static List<BlockPos> place(ServerLevel space, AsteroidBody body) {
        List<BlockPos> blocks = DriftingRocks.blocksOf(body);
        BlockState rock = AsteroidChunkGenerator.blockFor(body.kind());
        blocks.forEach(at -> space.setBlock(at, rock, 3));
        return blocks;
    }

    /** The page's numbers, with {@code mostNear} and the spawn as given, and a push of half a block a second with no tumble. */
    private static DriftingRocks.Settings settings(int mostNear, Vec3 spawn) {
        return new DriftingRocks.Settings(0.25, mostNear, 1_000.0, 96.0, 0.5, 0.5, 0.0, spawn);
    }

    public static void remove(ServerLevel space, ServerSubLevel ship) {
        if (!ship.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }
}
