package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A place's listeners are forgotten when its chunk unloads ({@link ListeningComputers#forget}), and only that chunk's, in that dimension. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ListenUnloadGameTests {
    private ListenUnloadGameTests() {}

    /** A far chunk is loaded, two places in it heard, then let go: both lists empty once it unloads; the test's own place and the same place in the Overworld keep theirs. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPlacesListenersAreForgottenWhenItsChunkUnloads(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel overworld = space.getServer().overworld();
        BlockPos far = new BlockPos(1_539_008, 80, 8);
        BlockPos farToo = far.offset(4, 0, 4);
        BlockPos near = helper.absolutePos(new BlockPos(1, 2, 1));
        ChunkPos chunk = new ChunkPos(far);
        space.setChunkForced(chunk.x, chunk.z, true);
        space.getChunk(chunk.x, chunk.z);
        var there = new CCPeripheralGameTests.TestComputer("left");
        var thereToo = new CCPeripheralGameTests.TestComputer("right");
        var here = new CCPeripheralGameTests.TestComputer("top");
        var otherWorld = new CCPeripheralGameTests.TestComputer("bottom");
        ListeningComputers.listen(space, far, there);
        ListeningComputers.listen(space, farToo, thereToo);
        ListeningComputers.listen(space, near, here);
        ListeningComputers.listen(overworld, far, otherWorld);
        helper.assertTrue(ListeningComputers.count(space, far) == 1 && ListeningComputers.count(space, farToo) == 1, "the far places were not heard");
        space.setChunkForced(chunk.x, chunk.z, false);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(ListeningComputers.count(space, far) == 0 && ListeningComputers.count(space, farToo) == 0,
                        "the far chunk's listeners are still on the list (" + ListeningComputers.count(space, far) + ", "
                                + ListeningComputers.count(space, farToo) + "); its chunk loaded: " + space.hasChunk(chunk.x, chunk.z)))
                .thenExecute(() -> {
                    int nearLeft = ListeningComputers.count(space, near);
                    int otherLeft = ListeningComputers.count(overworld, far);
                    ListeningComputers.stop(space, near, here);
                    ListeningComputers.stop(overworld, far, otherWorld);
                    helper.assertTrue(nearLeft == 1, "a listener in a loaded chunk was forgotten too: " + nearLeft);
                    helper.assertTrue(otherLeft == 1, "the same place in the Overworld lost its listener: " + otherLeft);
                })
                .thenSucceed();
    }
}
