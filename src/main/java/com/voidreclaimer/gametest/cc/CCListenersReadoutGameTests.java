package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug listeners <pos>} ({@link ListeningComputers#debugLines}): who listens to a block, and what is kept for its place. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCListenersReadoutGameTests {
    private CCListenersReadoutGameTests() {}

    /**
     * Three computers on one block: one beside it, one on a wired modem (attached by its peripheral's name) and one cut off and not yet
     * found gone; and an event kept at another place for the first computer to listen there, as a docked Helm's end is.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void debugListenersNamesEachComputerAndTheEventsKeptForAPlace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos heard = new BlockPos(615_000, 80, 0);
        BlockPos waiting = new BlockPos(615_000, 80, 4);
        var beside = new CCPeripheralGameTests.TestComputer("right");
        var wired = new CCPeripheralGameTests.TestComputer("vr_helm_0");
        var gone = new CCPeripheralGameTests.TestComputer("left");
        try {
            ListeningComputers.listen(space, heard, beside);
            ListeningComputers.listen(space, heard, wired);
            ListeningComputers.listen(space, heard, gone);
            gone.attached = false;
            List<String> lines = ListeningComputers.debugLines(space, heard);
            helper.assertTrue(lines.get(0).startsWith("3 computers listen to 615000, 80, 0"), "the head line: " + lines);
            helper.assertTrue(lines.contains("  computer #-1, attached as right") && lines.contains("  computer #-1, attached as vr_helm_0"),
                    "the computers beside and on a wired modem are not named by what they are attached as: " + lines);
            helper.assertTrue(lines.contains("  computer #-1: cut off, dropped at the next event"), "the cut-off computer is not told so: " + lines);
            helper.assertTrue(lines.contains("0 events kept for the first computer to listen here"), "an event is kept where computers listen: " + lines);
            helper.assertTrue(ListeningComputers.count(space, heard) == 3, "the readout dropped a computer: " + ListeningComputers.count(space, heard));

            ListeningComputers.hold(space, waiting, 200, "vr_autopilot_done", "approachDock", "docked");
            List<String> kept = ListeningComputers.debugLines(space, waiting);
            helper.assertTrue(kept.get(0).startsWith("0 computers listen"), "the kept place's head line: " + kept);
            helper.assertTrue(kept.contains("1 event kept for the first computer to listen here") && kept.contains("  vr_autopilot_done: 200 ticks left"),
                    "the kept event and its time are not told: " + kept);
        } finally {
            gone.attached = true;
            ListeningComputers.stop(space, heard, beside);
            ListeningComputers.stop(space, heard, wired);
            ListeningComputers.stop(space, heard, gone);
            // Taken by a listener, so nothing is kept at the place after the test.
            var taker = new CCPeripheralGameTests.TestComputer("top");
            ListeningComputers.listen(space, waiting, taker);
            ListeningComputers.stop(space, waiting, taker);
        }
        helper.succeed();
    }
}
