package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A ship that has another docked to it docks to a station itself ({@code DockingClampBlockEntity}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockChainGameTests {
    private DockChainGameTests() {}

    /** The freighter's own clamp still holds the shuttle once the freighter is part of the station, and lets it go from there. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDockedShipsOwnClampStillLetsItsShuttleGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter"))
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station"))
                    .thenExecuteAfter(5, () -> {
                        var clamp = rig.clamp(rig.station, false);
                        BlockPos chest = rig.the(rig.station, Blocks.CHEST);
                        helper.assertTrue(clamp.isDocked() && clamp.holds(chest), "aboard the station the freighter's clamp holds " + clamp.dockedBlocks() + ", and the chest is at " + chest);
                        helper.assertTrue(clamp.release() == Status.RELEASED, "the shuttle was not let go: " + clamp.status());
                        helper.assertTrue(rig.all(rig.shuttle, Blocks.CHEST).size() == 1 && rig.all(rig.station, Blocks.CHEST).isEmpty()
                                && rig.all(rig.station, Blocks.BARREL).size() == 1, "the shuttle did not take its own blocks, and only those");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** Let go by the station with the shuttle still aboard, the freighter keeps it, and its own clamp lets it go after. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipLetGoKeepsTheShuttleItsOwnClampHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_100, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter"))
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station"))
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go"))
                    .thenExecuteAfter(5, () -> {
                        var clamp = rig.clamp(rig.freighter, false);
                        BlockPos chest = rig.the(rig.freighter, Blocks.CHEST);
                        helper.assertTrue(clamp.isDocked() && clamp.holds(chest), "let go, the freighter's clamp holds " + clamp.dockedBlocks() + ", and the chest is at " + chest);
                        helper.assertTrue(clamp.release() == Status.RELEASED, "the shuttle was not let go: " + clamp.status());
                        helper.assertTrue(rig.all(rig.shuttle, Blocks.CHEST).size() == 1 && rig.all(rig.freighter, Blocks.CHEST).isEmpty(), "the shuttle did not take its chest");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** A shuttle that docks to the freighter while the freighter is docked itself is none of the station's, and leaves with the freighter. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShuttleThatDocksToADockedShipLeavesWithIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_200, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station"))
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, false).dock() == Status.DOCKED, "the shuttle did not dock to the docked freighter"))
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go"))
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(rig.all(rig.station, Blocks.CHEST).isEmpty(), "the shuttle stayed behind on the station");
                        var clamp = rig.clamp(rig.freighter, false);
                        BlockPos chest = rig.the(rig.freighter, Blocks.CHEST);
                        helper.assertTrue(clamp.isDocked() && clamp.holds(chest), "let go, the freighter's clamp holds " + clamp.dockedBlocks() + ", and the chest is at " + chest);
                        helper.assertTrue(clamp.release() == Status.RELEASED, "the shuttle was not let go: " + clamp.status());
                        helper.assertTrue(rig.all(rig.shuttle, Blocks.CHEST).size() == 1 && rig.all(rig.freighter, Blocks.CHEST).isEmpty()
                                && rig.all(rig.freighter, Blocks.BARREL).size() == 1, "the shuttle did not take its own blocks, and only those");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /**
     * The freighter docks while its shuttle's piston is a block out: the piston sets its blocks down there, not where the freighter's clamp knew
     * them, and they still leave with the shuttle. The cell the piston's pole left is nobody's, and a station's block there stays.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void whatADockedShuttlesPistonPushedLeavesWithItOnceItsFreighterDocked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_500, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.pistonOnTheShuttle();
                        helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter");
                    })
                    // In one tick: the station's block stands where the pole hung, and the ships are not to bump into it.
                    .thenExecuteAfter(5, () -> {
                        rig.push(rig.freighter);
                        var clamp = rig.clamp(rig.station, true);
                        rig.space.setBlockAndUpdate(clamp.getBlockPos().south(7), Blocks.GLOWSTONE.defaultBlockState());
                        helper.assertTrue(clamp.dock() == Status.DOCKED, "the freighter did not dock to the station: " + clamp.status());
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(rig.all(rig.station, Blocks.GOLD_BLOCK).size() == 1, "the piston did not set its gold block down");
                        helper.assertTrue(rig.clamp(rig.station, false).release() == Status.RELEASED, "the shuttle was not let go");
                        helper.assertTrue(rig.all(rig.shuttle, Blocks.GOLD_BLOCK).size() == 1 && rig.all(rig.station, Blocks.GOLD_BLOCK).isEmpty(),
                                "the shuttle's gold block stayed with the station");
                        helper.assertTrue(rig.all(rig.station, Blocks.GLOWSTONE).size() == 1 && rig.all(rig.shuttle, Blocks.GLOWSTONE).isEmpty(),
                                "the shuttle took a block of the station's");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** The same when the station lets the freighter go with the shuttle's piston a block out. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void whatADockedShuttlesPistonPushedLeavesWithItOnceItsFreighterIsLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_600, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.pistonOnTheShuttle();
                        helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter");
                    })
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station"))
                    .thenExecuteAfter(5, () -> {
                        rig.push(rig.station);
                        helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go");
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(rig.all(rig.station, Blocks.GOLD_BLOCK).isEmpty(), "the shuttle's gold block stayed with the station");
                        helper.assertTrue(rig.clamp(rig.freighter, false).release() == Status.RELEASED, "the shuttle was not let go");
                        helper.assertTrue(rig.all(rig.shuttle, Blocks.GOLD_BLOCK).size() == 1 && rig.all(rig.freighter, Blocks.GOLD_BLOCK).isEmpty(),
                                "the shuttle's gold block stayed with the freighter");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /**
     * A docked shuttle's piston runs to its end and stops by itself, as a cargo door opened at a station does, and stands open longer than the
     * clamp's look at its cells takes; or it is closed again after that. Either way the shuttle leaves with the block it pushed.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDoorOpenedWhileDockedLeavesWithItsShip(GameTestHelper helper) {
        doorWhileDocked(helper, new BlockPos(1_791_700, 200, 3_000), false);
    }

    /** The same with the door closed again before the shuttle goes. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDoorOpenedAndClosedWhileDockedLeavesWithItsShip(GameTestHelper helper) {
        doorWhileDocked(helper, new BlockPos(1_791_800, 200, 3_000), true);
    }

    private static void doorWhileDocked(GameTestHelper helper, BlockPos pos, boolean closed) {
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.pistonOnTheShuttle();
                        helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter");
                    })
                    .thenExecuteAfter(5, () -> {
                        rig.push(rig.freighter);
                        rig.stopPushing(rig.freighter);
                    })
                    // Past the clamp's look at its cells, once a second.
                    .thenExecuteAfter(25, () -> {
                        if (closed) {
                            rig.pullIn(rig.freighter);
                        }
                    })
                    .thenExecuteAfter(25, () -> {
                        helper.assertTrue(rig.clamp(rig.freighter, false).release() == Status.RELEASED, "the shuttle was not let go");
                        helper.assertTrue(rig.all(rig.shuttle, Blocks.GOLD_BLOCK).size() == 1 && rig.all(rig.freighter, Blocks.GOLD_BLOCK).isEmpty(),
                                "the shuttle's gold block stayed with the freighter");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** A gantry's carriage is part of what it moves, so no machine at a cell of its own says so: on its way as its ship goes, it leaves too. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGantryOnItsWayLeavesWithItsShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_900, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            var carriage = com.simibubi.create.AllBlocks.GANTRY_CARRIAGE.get();
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.gantryOnTheShuttle();
                        helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter");
                    })
                    .thenIdle(5)
                    .thenWaitUntil(() -> helper.assertTrue(rig.space.getGameTime() % 20 == 0, "not yet the tick the clamp looks at its cells in"))
                    // In one tick: with no shaft to ride on, the carriage would stop at its next. The clamp's look is that of its own tick.
                    .thenExecute(() -> {
                        rig.rideUp(rig.freighter);
                        var clamp = rig.clamp(rig.freighter, false);
                        com.voidreclaimer.station.DockingClampBlockEntity.serverTick(rig.space, clamp.getBlockPos(), clamp.getBlockState(), clamp);
                        helper.assertTrue(clamp.release() == Status.RELEASED, "the shuttle was not let go");
                        helper.assertTrue(rig.all(rig.shuttle, carriage).size() == 1 && rig.all(rig.freighter, carriage).isEmpty(),
                                "the shuttle's carriage stayed with the freighter");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** Let go by the freighter while that is docked, the shuttle's place is the station's again: what is built there stays as the freighter goes. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void whatIsBuiltWhereTheShuttleWasStaysWithTheStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_400, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.freighter, false).dock() == Status.DOCKED, "the shuttle did not dock to the freighter"))
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station"))
                    // All in one tick, before the station's clamp looks at its cells again.
                    .thenExecuteAfter(5, () -> {
                        BlockPos chest = rig.the(rig.station, Blocks.CHEST);
                        helper.assertTrue(rig.clamp(rig.station, false).release() == Status.RELEASED, "the shuttle was not let go");
                        rig.space.setBlockAndUpdate(chest, Blocks.GLOWSTONE.defaultBlockState());
                        helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go");
                        helper.assertTrue(rig.all(rig.station, Blocks.GLOWSTONE).size() == 1 && rig.all(rig.freighter, Blocks.GLOWSTONE).isEmpty(),
                                "the freighter took a block built on the station");
                        helper.assertTrue(rig.all(rig.freighter, Blocks.BARREL).size() == 1 && rig.all(rig.shuttle, Blocks.CHEST).size() == 1, "a ship lost its load");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /**
     * A clamp of an older save can name cells that are another ship's by now. It forgets them as its ship docks and at its next look, and letting
     * go before either it takes nothing from that ship.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aClampNeverTakesTheBlocksOfAShipItDoesNotHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_791_300, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            DockRig rig = new DockRig(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        BlockPos chest = asOfAnOldSave(rig);
                        helper.assertTrue(rig.clamp(rig.freighter, false).release() != Status.RELEASED, "the freighter's clamp let go of a ship it does not hold");
                        helper.assertTrue(rig.the(rig.shuttle, Blocks.CHEST).equals(chest), "letting go, the freighter's clamp took the shuttle's chest");
                        asOfAnOldSave(rig);
                        helper.assertTrue(rig.clamp(rig.station, true).dock() == Status.DOCKED, "the freighter did not dock to the station");
                        helper.assertTrue(rig.the(rig.shuttle, Blocks.CHEST).equals(chest) && rig.all(rig.station, Blocks.CHEST).isEmpty(), "docking, the freighter took the shuttle's chest");
                        helper.assertTrue(!rig.clamp(rig.station, false).isDocked(), "docked, its clamp still names " + rig.clamp(rig.station, false).dockedBlocks());
                        helper.assertTrue(rig.clamp(rig.station, true).release() == Status.RELEASED, "the freighter was not let go");
                        asOfAnOldSave(rig);
                    })
                    .thenExecuteAfter(25, () -> helper.assertTrue(!rig.clamp(rig.freighter, false).isDocked(),
                            "after its look, its clamp still names " + rig.clamp(rig.freighter, false).dockedBlocks()))
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** Has the freighter's clamp name the cell of the shuttle's chest, which it does not hold: where that is. */
    private static BlockPos asOfAnOldSave(DockRig rig) {
        BlockPos chest = rig.the(rig.shuttle, Blocks.CHEST);
        var clamp = rig.clamp(rig.freighter, false);
        CompoundTag old = clamp.saveWithoutMetadata(rig.space.registryAccess());
        old.putLongArray("docked", new long[] {chest.asLong()});
        clamp.loadWithComponents(old, rig.space.registryAccess());
        return chest;
    }
}
