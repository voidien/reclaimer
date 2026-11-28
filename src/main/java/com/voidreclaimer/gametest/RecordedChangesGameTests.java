package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.RecordedChanges;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * NeoForge's record of an item use's block changes ({@code Level.capturedBlockSnapshots}) holds nothing once no use is recording: what
 * a Create Aeronautics disassembly leaves there (docking a vessel with a Helm left its top, 2026-11-28) is told with the next placing as
 * that placing's own blocks. {@link RecordedChanges} takes it away, at our calls and at the end of every tick.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecordedChangesGameTests {
    private RecordedChangesGameTests() {}

    /**
     * Run through {@code isolated}, work that leaves a change recorded with no use under way leaves nothing; inside a use (recording on)
     * the change stays, for that use to tell.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "recorded_changes")
    public static void workRunIsolatedLeavesNoRecordedChangeOutsideAUseAndKeepsItInside(GameTestHelper helper) {
        BlockPos spot = new BlockPos(179_500, 80, 0);
        NaniteGameTests.inLoadedArea(helper, spot, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.capturedBlockSnapshots.clear();
            level.setBlock(spot, Blocks.STONE.defaultBlockState(), 3);
            // As a disassembly does it: the recording turned on, a block changed, the recording turned off and nothing told.
            RecordedChanges.isolated(level, () -> {
                level.captureBlockSnapshots = true;
                level.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
                level.captureBlockSnapshots = false;
            });
            int outside = level.capturedBlockSnapshots.size();
            // Inside a use: the use's own recording.
            level.setBlock(spot, Blocks.STONE.defaultBlockState(), 3);
            level.captureBlockSnapshots = true;
            RecordedChanges.isolated(level, () -> level.setBlock(spot, Blocks.AIR.defaultBlockState(), 3));
            boolean stillRecording = level.captureBlockSnapshots;
            level.captureBlockSnapshots = false;
            int inside = level.capturedBlockSnapshots.size();
            level.capturedBlockSnapshots.clear();
            helper.assertTrue(outside == 0, "work run isolated with no use under way left " + outside + " block changes recorded");
            helper.assertTrue(inside == 1 && stillRecording, "inside a use the change was not kept for the use: " + inside + " recorded, recording " + stillRecording);
            helper.succeed();
        });
    }

    /** A change left recorded while no use is recording, by anyone, is gone by the end of the tick. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "recorded_changes")
    public static void aChangeLeftRecordedWithNoUseIsGoneByTheTicksEnd(GameTestHelper helper) {
        BlockPos spot = new BlockPos(179_520, 80, 0);
        NaniteGameTests.inLoadedArea(helper, spot, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(spot, Blocks.STONE.defaultBlockState(), 3);
            level.captureBlockSnapshots = true;
            level.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
            level.captureBlockSnapshots = false;
            helper.assertTrue(!level.capturedBlockSnapshots.isEmpty(), "the change was not recorded, so the test shows nothing");
            helper.runAfterDelay(1, () -> {
                int left = level.capturedBlockSnapshots.size();
                level.capturedBlockSnapshots.clear();
                helper.assertTrue(left == 0, "a change left recorded with no use under way is still there a tick later: " + left);
                helper.succeed();
            });
        });
    }
}
