package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.SolarTrackerBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rig {@code payload_line}: the belt line of the 2026-11-23 playtest, the structure the Ponder scene {@code payload_line} is built on, so
 * what the scene says about its power is read from the game (the replay of 2026-11-26, findings 70 and 71; rows n1126d-head-tracker-short
 * and n1126d-belt-runs-one-way). The machine row stands at y 3, z 2 and the belt under it at y 1: three Solar Trackers at x 0 to 2 turn the
 * first eight machines (x 3 to 10: six Deployers and two Presses, 640 SU at 16 RPM), a Spout at x 11 turns no shaft, and a tracker of its
 * own stands in front of each later section. The belt's tracker is in front of its start (y 1, z 0, turning about z) and a pair of small
 * cogwheels (z 1) turns its direction round.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PayloadLineGameTests {
    private PayloadLineGameTests() {}

    /** Every x of the machine row that turns, in sections: the head, then the two after a Spout. */
    private static final int[] ROW = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 13, 14, 15, 17, 18};

    private static KineticBlockEntity row(ServerLevel level, BlockPos area, int x) {
        return (KineticBlockEntity) level.getBlockEntity(area.offset(x, 3, 2));
    }

    private static BeltBlockEntity belt(ServerLevel level, BlockPos area) {
        return ((BeltBlockEntity) level.getBlockEntity(area.offset(0, 1, 2))).getControllerBE();
    }

    private static void settled(GameTestHelper helper, ServerLevel level, BlockPos area) {
        for (int x : ROW) {
            KineticBlockEntity machine = row(level, area, x);
            helper.assertTrue(machine != null, "no machine at row x " + x + ": " + level.getBlockState(area.offset(x, 3, 2)));
            helper.assertTrue(machine.getSpeed() == 16f && !machine.isOverStressed(),
                    "the machine at row x " + x + " (" + level.getBlockState(area.offset(x, 3, 2)).getBlock().getName().getString() + ") turns at " + machine.getSpeed()
                            + ", overstressed: " + machine.isOverStressed());
        }
    }

    /**
     * Three trackers at the head turn the first eight machines, and the other two sections run on one each; the head's machines ask 640 SU
     * and a tracker gives 256 (the scene's text); the belt, on its own tracker through the cogwheel pair, runs east, and an item put on it
     * goes the way of the belt's end.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void threeTrackersRunTheHeadAndTheBeltsCogPairRunsItEast(GameTestHelper helper) {
        BlockPos area = new BlockPos(238_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, area.offset(10, 2, 2), 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "payload_line");
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        settled(helper, level, area);
                        helper.assertTrue(belt(level, area).getSpeed() == -16f && belt(level, area).getDirectionAwareBeltMovementSpeed() > 0f,
                                "the belt should run toward its end at -16 RPM, it turns at " + belt(level, area).getSpeed() + " and moves "
                                        + belt(level, area).getDirectionAwareBeltMovementSpeed());
                    })
                    .thenExecute(() -> {
                        float asked = 0f;
                        for (int x = 3; x <= 10; x++) {
                            KineticBlockEntity machine = row(level, area, x);
                            asked += machine.calculateStressApplied() * Math.abs(machine.getSpeed());
                        }
                        helper.assertTrue(asked == 640f, "the first eight machines ask " + asked + " SU at 16 RPM, the scene says 640");
                        for (int x : new int[] {0, 1, 2, 12, 17}) {
                            var tracker = (SolarTrackerBlockEntity) level.getBlockEntity(area.offset(x, 3, 2));
                            float gives = tracker.calculateAddedStressCapacity() * tracker.getGeneratedSpeed();
                            helper.assertTrue(gives == 256f, "the tracker at row x " + x + " gives " + gives + " SU, the scene says 256");
                        }
                        // An item on the belt goes toward the belt's end, where the funnel stands.
                        var item = new TransportedItemStack(new ItemStack(Items.IRON_NUGGET));
                        item.beltPosition = 0.2f;
                        item.prevBeltPosition = 0.2f;
                        belt(level, area).getInventory().addItem(item);
                    })
                    .thenWaitUntil(() -> {
                        var items = belt(level, area).getInventory().getTransportedItems();
                        helper.assertTrue(!items.isEmpty() && items.get(0).beltPosition > 1.5f,
                                "the item on the belt should have moved east, it is at " + (items.isEmpty() ? "nowhere" : String.valueOf(items.get(0).beltPosition)));
                    })
                    .thenSucceed();
        });
    }

    /** Two trackers at the head are too few for it too (512 SU against 640): the machines stop, and {@code debug blocks} says overstressed. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void twoTrackersAreTooFewForTheHead(GameTestHelper helper) {
        BlockPos area = new BlockPos(238_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, area.offset(10, 2, 2), 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "payload_line");
            helper.startSequence()
                    .thenWaitUntil(() -> settled(helper, level, area))
                    .thenExecute(() -> level.setBlock(area.offset(2, 3, 2), AllBlocks.SHAFT.getDefaultState()
                            .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X), 3))
                    .thenWaitUntil(() -> {
                        KineticBlockEntity first = row(level, area, 3);
                        helper.assertTrue(first.isOverStressed(), "two trackers should not carry 640 SU, but the first machine turns at " + first.getSpeed()
                                + " and is not overstressed");
                        // debug blocks says so in place of the speed the stopped machine still saves (row n1127f-blocks-says-overstressed).
                        BlockPos at = first.getBlockPos();
                        String line = com.voidreclaimer.debug.BlocksReadout.line(com.voidreclaimer.debug.BlocksReadout.read(level, at, at).get(0));
                        helper.assertTrue(line.endsWith(" overstressed, 640 of 512 SU") && !line.contains(" speed "), "debug blocks on the stopped machine: " + line);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A tracker turns one way: on the belt's shaft, in place of the cogwheel pair and its own tracker, it runs the belt back toward the start,
     * the other way from the item above.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aTrackerStraightOnTheBeltRunsItBackward(GameTestHelper helper) {
        BlockPos area = new BlockPos(238_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, area.offset(10, 2, 2), 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "payload_line");
            helper.startSequence()
                    .thenWaitUntil(() -> settled(helper, level, area))
                    .thenExecute(() -> {
                        level.setBlock(area.offset(1, 1, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(area.offset(1, 1, 1), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(area.offset(0, 1, 1), ModBlocks.SOLAR_TRACKER.get().defaultBlockState()
                                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z), 3);
                    })
                    .thenWaitUntil(() -> {
                        BeltBlockEntity belt = belt(level, area);
                        helper.assertTrue(belt.getSpeed() == 16f && belt.getDirectionAwareBeltMovementSpeed() < 0f,
                                "a tracker on the belt's shaft should run it backward, the belt turns at " + belt.getSpeed() + " and moves "
                                        + belt.getDirectionAwareBeltMovementSpeed());
                    })
                    .thenSucceed();
        });
    }
}
