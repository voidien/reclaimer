package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.DockingCollarBlockEntity;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Docking Collars: the Docking Clamp's work in a ring, with a way through ({@code DockingCollarBlockEntity}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockingCollarGameTests {
    private DockingCollarGameTests() {}

    private static String said(DockingCollarBlockEntity collar) {
        return " (" + collar.status() + ")";
    }

    /** Two collars dock into one closed tube; asked at the shuttle's own collar it is let go, whole and with what it carried. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void twoCollarsMakeOneClosedTube(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.UP);
            helper.startSequence()
                    // Asked at the shuttle's, the station's does the holding: the shuttle joins the station and not the other way round.
                    .thenExecuteAfter(5, () -> {
                        Status asked = rig.collar(rig.shuttle).dock();
                        helper.assertTrue(asked == Status.DOCKED, "not docked: " + asked);
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(!rig.flies(rig.shuttle) && rig.diamonds(rig.station) == 5, "the shuttle is not aboard the station with its load");
                        String wrong = rig.wrongWithTheWay(rig.docked(true));
                        helper.assertTrue(wrong.isEmpty(), wrong);
                        DockingCollarBlockEntity own = rig.docked(false);
                        helper.assertTrue(own.isHeld() && own.release() == Status.RELEASED, "the shuttle's own collar did not let it go" + said(own));
                    })
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(rig.collar(rig.shuttle).isWhole() && rig.collar(rig.station).isWhole(), "a collar is not whole once let go");
                        helper.assertTrue(rig.diamonds(rig.shuttle) == 5 && rig.diamonds(rig.station) == 0, "the shuttle's load stayed behind");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /**
     * A shuttle that comes in beside, low and a little rolled, its collar on its side as it was built, is set down opening to opening. One further
     * out than that is not docked askew.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCollarBringsAnotherInOpeningToOpening(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_100, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.WEST, Direction.SOUTH);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.bring(new Vec3(1.7, 0, 0), -90, 0);
                    })
                    .thenExecuteAfter(1, () -> {
                        Status far = rig.collar(rig.station).dock();
                        helper.assertTrue(far == Status.MISALIGNED && rig.flies(rig.shuttle), "1.7 blocks beside it: " + far);
                        rig.bring(new Vec3(0.6, -0.55, 0.1), -90, 4);
                    })
                    .thenExecuteAfter(1, () -> helper.assertTrue(rig.collar(rig.station).dock() == Status.DOCKED, "not docked"))
                    .thenExecuteAfter(5, () -> {
                        String wrong = rig.wrongWithTheWay(rig.docked(true));
                        helper.assertTrue(wrong.isEmpty(), wrong);
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** A hull with no collar at the face docks at any block of the ring; a signal at any block of it holds and lets go. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPoweredCollarTakesAHullAtItsRing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_200, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.DOWN);
            BlockPos[] signal = new BlockPos[1];
            helper.startSequence()
                    // Tail first: the chest is before the ring's top.
                    .thenExecuteAfter(5, () -> {
                        rig.bring(new Vec3(0, 1, 2), 180, 0);
                        signal[0] = rig.collar(rig.station).opening().above(2);
                        rig.space.setBlockAndUpdate(signal[0], Blocks.REDSTONE_BLOCK.defaultBlockState());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!rig.flies(rig.shuttle) && rig.docked(true).letsGoWithPower(), "power at the ring's top does not dock the hull there"))
                    .thenExecuteAfter(5, () -> {
                        helper.assertTrue(rig.space.getBlockState(rig.docked(true).front().above()).is(Blocks.CHEST), "the chest is not where it touched");
                        rig.space.setBlockAndUpdate(signal[0], Blocks.AIR.defaultBlockState());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.flies(rig.shuttle), "with the power cut it is still held"))
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** With a piece of the ring out it docks nothing; one lost while it holds changes nothing, and with its box gone it lets go. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBrokenCollarDocksNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_300, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.DOWN);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        DockingCollarBlockEntity collar = rig.collar(rig.station);
                        BlockPos top = collar.opening().above();
                        var piece = rig.space.getBlockState(top);
                        rig.space.setBlockAndUpdate(top, Blocks.AIR.defaultBlockState());
                        Status broken = collar.dock();
                        helper.assertTrue(broken == Status.FAILED && rig.flies(rig.shuttle), "with a piece out: " + broken);
                        rig.space.setBlockAndUpdate(top, piece);
                        helper.assertTrue(collar.dock() == Status.DOCKED, "mended it does not dock" + said(collar));
                    })
                    .thenExecuteAfter(5, () -> {
                        DockingCollarBlockEntity collar = rig.docked(true);
                        rig.space.setBlockAndUpdate(collar.opening().above(), Blocks.AIR.defaultBlockState());
                        helper.assertTrue(collar.isDocked() && !rig.flies(rig.shuttle), "a piece of the ring gone let the shuttle go");
                        rig.space.setBlockAndUpdate(collar.getBlockPos(), Blocks.AIR.defaultBlockState());
                    })
                    .thenExecuteAfter(5, () -> helper.assertTrue(rig.flies(rig.shuttle) && rig.diamonds(rig.shuttle) == 5, "with the box gone the shuttle is not free with its load"))
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /**
     * A signal at the shuttle's own collar docks it to a station's with none, and lets it go once cut. Let go by hand under that signal it stays free,
     * though both collars look again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSignalAtTheShuttlesOwnCollarHoldsAndLetsGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_885_600, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.DOWN);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> signal(rig, rig.collar(rig.shuttle), true))
                    .thenWaitUntil(() -> helper.assertTrue(!rig.flies(rig.shuttle) && rig.docked(true).letsGoWithPower(), "its own signal does not dock the shuttle"))
                    .thenExecuteAfter(15, () -> {
                        helper.assertTrue(!rig.flies(rig.shuttle), "the station's collar has no signal and let the shuttle go");
                        signal(rig, rig.docked(false), false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.flies(rig.shuttle), "with its signal cut the shuttle is still held"))
                    .thenExecuteAfter(5, () -> signal(rig, rig.collar(rig.shuttle), true))
                    .thenWaitUntil(() -> helper.assertTrue(!rig.flies(rig.shuttle), "its signal does not dock the shuttle again"))
                    .thenExecuteAfter(5, () -> {
                        DockingCollarBlockEntity holder = rig.docked(true);
                        helper.assertTrue(holder.release() == Status.RELEASED, "not let go" + said(holder));
                    })
                    .thenExecuteAfter(15, () -> helper.assertTrue(rig.flies(rig.shuttle), "let go by hand, the shuttle was docked again by its own signal"))
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /** A redstone block on the top of {@code collar}'s ring, or none there. */
    private static void signal(CollarRig rig, DockingCollarBlockEntity collar, boolean on) {
        rig.space.setBlockAndUpdate(collar.opening().above(2), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
    }

    private static final BlockPos RESTART_SPOT = new BlockPos(1_885_400, 200, 3_000);
    private static final BlockPos CRASH_SPOT = new BlockPos(1_885_500, 200, 3_000);

    private static void dockBefore(GameTestHelper helper, BlockPos pos, Consumer<CollarRig> then) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.UP);
            helper.startSequence().thenWaitUntil(() -> PlotTicks.assertAboard(helper, rig.ship(rig.station), "the station"))
                    // Past the write that putting the two together made, so the docking's own comes at once.
                    .thenExecuteAfter(com.voidreclaimer.link.ShipWrites.GAP + 5, () -> {
                        rig.space.getServer().saveEverything(true, true, true);
                        rig.bring(Vec3.ZERO, 0, 0);
                    })
                    .thenExecuteAfter(1, () -> helper.assertTrue(rig.collar(rig.station).dock() == Status.DOCKED, "not docked" + said(rig.collars(rig.station).getFirst())))
                    .thenExecuteAfter(20, () -> {
                        helper.assertTrue(!rig.flies(rig.shuttle), "the shuttle still flies");
                        then.accept(rig);
                    });
        });
    }

    /** After a restart the shuttle is docked, there once, the way through closed round, the collar turned as it was, and is let go whole. */
    private static void stillDocked(GameTestHelper helper, BlockPos pos, boolean unloads) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            CollarRig rig = CollarRig.found(helper, pos);
            String[] was = new String[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(rig.flies(rig.station) && PlotTicks.aboard(rig.ship(rig.station)), "the station is not back"))
                    .thenExecuteAfter(60, () -> {
                        helper.assertTrue(!rig.flies(rig.shuttle) && rig.diamonds(rig.station) == 5, "back, the shuttle flies: " + rig.flies(rig.shuttle)
                                + ", diamonds aboard the station: " + rig.diamonds(rig.station));
                        helper.assertTrue(rig.docked(true).unloads() == unloads, "back, the collar is turned round to unload: " + !unloads);
                        was[0] = rig.wrongWithTheWay(rig.docked(true));
                        rig.docked(false).release();
                    })
                    .thenExecuteAfter(5, () -> {
                        int load = rig.flies(rig.shuttle) ? rig.diamonds(rig.shuttle) : -1;
                        boolean whole = load >= 0 && rig.collar(rig.shuttle).isWhole() && rig.collar(rig.station).isWhole();
                        rig.remove();
                        helper.assertTrue(was[0].isEmpty(), was[0]);
                        helper.assertTrue(load == 5 && whole, "let go after the restart it holds " + load + " of 5 diamonds, both collars whole: " + whole);
                    })
                    .thenSucceed();
        });
    }

    /** A shuttle docked at a collar when the server stops is docked when it is back, and the collar still turned round to unload it. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipAtACollarOutlivesARestartBeforeRestart(GameTestHelper helper) {
        dockBefore(helper, RESTART_SPOT, rig -> {
            rig.docked(true).setUnloads(true);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipAtACollarOutlivesARestartAfterRestart(GameTestHelper helper) {
        stillDocked(helper, RESTART_SPOT, true);
    }

    /** A crash just after a shuttle docked at a collar, before the level's next save: it is there once, docked. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipJustDockedAtACollarOutlivesACrashBeforeRestart(GameTestHelper helper) {
        dockBefore(helper, CRASH_SPOT, rig -> RestartTests.crash());
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShipJustDockedAtACollarOutlivesACrashAfterRestart(GameTestHelper helper) {
        stillDocked(helper, CRASH_SPOT, false);
    }
}
