package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.dust.DustKinds;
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 10, () -> {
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

    static void remove(ServerLevel space, ServerSubLevel ship) {
        if (!ship.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }
}
