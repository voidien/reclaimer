package com.voidreclaimer.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.machine.MassDriverMath;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What powers a Launch Controller (the owner's answer of 2026-11-26 on t1126b-mk2-controller-test, relayed by the Omen). The hint card "What one
 * satellite needs" says its shaft wants 64 RPM or more at 2,048 SU, which one Solar Tracker Mk II (32 RPM, 2,048 SU) gives geared up two to one:
 * it was written from the numbers (32 SU per RPM against the controller's 64 RPM minimum), not from a run. These two rigs run it on real Create
 * kinetics and a real tracker: a Large Cogwheel on the tracker's shaft meshed diagonally with a small one doubles the speed (and turns it the
 * other way), the controller on the small cog's line turns at 64 RPM without overstress and winds up; with no gear-up it turns at the tracker's
 * 32 and does nothing, which is why the card says "geared up".
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LaunchPowerGameTests {
    private LaunchPowerGameTests() {}

    /** The tracker's output line runs along z; its tracker, shaft part and controller all stand on this one line or one block off it. */
    private static void tracker(ServerLevel level, BlockPos at) {
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(at, ModBlocks.SOLAR_TRACKER_MK2.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z), 3);
    }

    private static LaunchControllerBlockEntity controller(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
        return (LaunchControllerBlockEntity) level.getBlockEntity(at);
    }

    private static void clear(ServerLevel level, BlockPos... at) {
        for (BlockPos pos : at) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private static float progress(LaunchControllerBlockEntity controller) {
        return MassDriverMath.progressPerTick(controller.getSpeed(), Config.MASS_DRIVER_MIN_RPM.get(), Config.MASS_DRIVER_FAST_RPM.get(),
                Config.MASS_DRIVER_SLOW_TICKS.get(), Config.MASS_DRIVER_FAST_TICKS.get());
    }

    /** A Mk II, a Large Cogwheel on its shaft, a small cog on the diagonal and the controller on the small cog's line: it turns at 64 and winds up. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSolarTrackerMk2GearedUpTwoToOneRunsALaunchController(GameTestHelper helper) {
        BlockPos area = new BlockPos(236_000, 80, 0);
        BlockPos mk2 = area.offset(3, 2, 4);
        BlockPos large = area.offset(3, 2, 3);
        BlockPos small = area.offset(4, 3, 3);
        BlockPos at = area.offset(4, 3, 2);
        NaniteGameTests.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            tracker(level, mk2);
            level.setBlock(large, AllBlocks.LARGE_COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z), 3);
            level.setBlock(small, AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z), 3);
            LaunchControllerBlockEntity controller = controller(level, at);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        float tracker = ((KineticBlockEntity) level.getBlockEntity(mk2)).getSpeed();
                        helper.assertTrue(tracker == Config.SOLAR_TRACKER_MK2_RPM.get(), "the Mk II should turn at " + Config.SOLAR_TRACKER_MK2_RPM.get() + ", it turns at " + tracker);
                        helper.assertTrue(Math.abs(controller.getSpeed()) == 2f * tracker,
                                "the controller should turn at twice the Mk II's " + tracker + ", it turns at " + controller.getSpeed());
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(Math.abs(controller.getSpeed()) >= Config.MASS_DRIVER_MIN_RPM.get(),
                                "the controller turns at " + controller.getSpeed() + ", under its minimum of " + Config.MASS_DRIVER_MIN_RPM.get());
                        helper.assertTrue(!controller.isOverStressed(), "the controller overstresses a Mk II at " + controller.getSpeed() + " RPM");
                        helper.assertTrue(progress(controller) > 0f, "the controller winds up no launch at " + controller.getSpeed() + " RPM");
                    })
                    .thenExecute(() -> clear(level, mk2, mk2.below(), large, small, at))
                    .thenSucceed();
        });
    }

    /** With no gear-up the same tracker turns the controller at its own 32 RPM, under the minimum: nothing is wound up. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSolarTrackerMk2WithNoGearUpLeavesALaunchControllerTooSlow(GameTestHelper helper) {
        BlockPos area = new BlockPos(236_500, 80, 0);
        BlockPos mk2 = area.offset(3, 2, 4);
        BlockPos at = area.offset(3, 2, 3);
        NaniteGameTests.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            tracker(level, mk2);
            LaunchControllerBlockEntity controller = controller(level, at);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        float tracker = ((KineticBlockEntity) level.getBlockEntity(mk2)).getSpeed();
                        helper.assertTrue(tracker == Config.SOLAR_TRACKER_MK2_RPM.get(), "the Mk II should turn at " + Config.SOLAR_TRACKER_MK2_RPM.get() + ", it turns at " + tracker);
                        helper.assertTrue(controller.getSpeed() == tracker, "the controller should turn with the Mk II at " + tracker + ", it turns at " + controller.getSpeed());
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(Math.abs(controller.getSpeed()) < Config.MASS_DRIVER_MIN_RPM.get(),
                                "the test needs the Mk II under the minimum: " + controller.getSpeed() + " against " + Config.MASS_DRIVER_MIN_RPM.get());
                        helper.assertTrue(progress(controller) == 0f, "a controller at " + controller.getSpeed() + " RPM winds up a launch");
                    })
                    .thenExecute(() -> clear(level, mk2, mk2.below(), at))
                    .thenSucceed();
        });
    }
}
