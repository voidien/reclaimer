package com.voidreclaimer.gametest.machines;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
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
 * 32 and does nothing, which is why the card says "geared up". The geared rig is the structure {@code launch_power}, which the Ponder scene
 * {@code launch_power} shows (row t1126d-launch-power-scene), so the scene says what this runs.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LaunchPowerGameTests {
    private LaunchPowerGameTests() {}

    /** A controller facing south, as the launch complex's does: what turns it comes from its back, the north. */
    private static LaunchControllerBlockEntity controller(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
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

    /** The rig {@code launch_power}: a Mk II, a Large Cogwheel on its shaft, a small cog on the diagonal and the controller on the small cog's line: it turns at 64 and winds up. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSolarTrackerMk2GearedUpTwoToOneRunsALaunchController(GameTestHelper helper) {
        BlockPos area = new BlockPos(236_000, 80, 0);
        BlockPos mk2 = area.offset(3, 2, 0);
        BlockPos at = area.offset(4, 3, 2);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "launch_power");
            LaunchControllerBlockEntity controller = (LaunchControllerBlockEntity) level.getBlockEntity(at);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        float tracker = ((KineticBlockEntity) level.getBlockEntity(mk2)).getSpeed();
                        helper.assertTrue(tracker == Config.SOLAR_TRACKER_MK2_RPM.get(), "the Mk II should turn at " + Config.SOLAR_TRACKER_MK2_RPM.get() + ", it turns at " + tracker);
                        // The Large Cogwheel meshed diagonally with a small one turns it twice as fast and the other way, as the scene says.
                        helper.assertTrue(controller.getSpeed() == -2f * tracker,
                                "the controller should turn at twice the Mk II's " + tracker + " the other way, it turns at " + controller.getSpeed());
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(Math.abs(controller.getSpeed()) >= Config.MASS_DRIVER_MIN_RPM.get(),
                                "the controller turns at " + controller.getSpeed() + ", under its minimum of " + Config.MASS_DRIVER_MIN_RPM.get());
                        helper.assertTrue(!controller.isOverStressed(), "the controller overstresses a Mk II at " + controller.getSpeed() + " RPM");
                        helper.assertTrue(progress(controller) > 0f, "the controller winds up no launch at " + controller.getSpeed() + " RPM");
                    })
                    .thenExecute(() -> clear(level, mk2, mk2.below(), area.offset(3, 2, 1), area.offset(4, 3, 1), at))
                    .thenSucceed();
        });
    }

    /** With no gear-up the same tracker turns the controller at its own 32 RPM, under the minimum: nothing is wound up. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSolarTrackerMk2WithNoGearUpLeavesALaunchControllerTooSlow(GameTestHelper helper) {
        BlockPos area = new BlockPos(236_500, 80, 0);
        BlockPos mk2 = area.offset(3, 2, 0);
        BlockPos at = area.offset(3, 2, 1);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // The same rig with the gear-up taken out: the controller takes the Large Cogwheel's place, against the tracker's own shaft.
            Rigs.place(level, area, "launch_power");
            clear(level, area.offset(4, 3, 1), area.offset(4, 3, 2));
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
