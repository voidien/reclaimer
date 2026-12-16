package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.AskBlockNamePayload;
import com.voidreclaimer.network.BlockNamePayload;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The name of the block looked at, asked for by a goggle tooltip (names-look-sync): {@link AskBlockNamePayload} is answered with a {@link
 * BlockNamePayload} for a block in reach in a loaded chunk, and with nothing for one out of reach or not loaded, which it never loads. At
 * most one answer per player in {@link AskBlockNamePayload#ANSWER_TICKS} ticks, the last place asked answered as the window ends.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockNameAskGameTests {
    private static final BlockPos NAMED_SPOT = new BlockPos(1_217_000, 80, 0);
    private static final BlockPos BURST_SPOT = new BlockPos(1_218_000, 80, 0);
    /** A place no test loads: the player floats there, and a test player loads no chunks. */
    private static final BlockPos UNLOADED_SPOT = new BlockPos(1_219_000, 80, 913_000);

    private BlockNameAskGameTests() {}

    /**
     * A renamed chest in reach is answered its name, an unnamed one in reach none; a renamed chest out of reach, in the same loaded
     * chunk, is answered nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRenamedBlockInReachAnswersItsNameAndOneOutOfReachNothing(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, NAMED_SPOT, 7, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos named = NAMED_SPOT.east();
            BlockPos plain = NAMED_SPOT.west();
            BlockPos far = NAMED_SPOT.south(7);
            for (BlockPos pos : List.of(named, plain, far)) {
                space.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            }
            helper.assertTrue(BlockNames.rename(space.getBlockEntity(named), "Ore locker", null), "the near chest was not renamed");
            helper.assertTrue(BlockNames.rename(space.getBlockEntity(far), "Far locker", null), "the far chest was not renamed");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, NAMED_SPOT.getX() + 0.5, NAMED_SPOT.getY(), NAMED_SPOT.getZ() - 1.5);
            try {
                helper.assertTrue(player.canInteractWithBlock(named, AskBlockNamePayload.SLACK)
                        && !player.canInteractWithBlock(far, AskBlockNamePayload.SLACK + 2), "the test's places are not in and out of reach");
                TestPlayers.Recorder got = TestPlayers.record(player, BlockNamePayload.TYPE);
                AskBlockNamePayload.ask(player, named);
                helper.assertTrue(got.all(BlockNamePayload.class).equals(List.of(new BlockNamePayload(named, Optional.of("Ore locker")))),
                        "the renamed chest in reach was answered " + got);
                got.clear();
                helper.assertTrue(AskBlockNamePayload.read(player, plain).equals(Optional.of(new BlockNamePayload(plain, Optional.empty()))),
                        "the plain chest in reach was not answered none");
                helper.assertTrue(AskBlockNamePayload.read(player, far).isEmpty(), "the chest out of reach was answered");
                helper.assertTrue(AskBlockNamePayload.read(player, NAMED_SPOT.above()).isEmpty(), "a place with no block entity was answered");
            } finally {
                TestPlayers.remove(player);
                for (BlockPos pos : List.of(named, plain, far)) {
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    /** A place in reach whose chunk is not loaded is answered nothing, and asking does not load it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlaceNotLoadedAnswersNothingAndLoadsNothing(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int chunkX = UNLOADED_SPOT.getX() >> 4;
        int chunkZ = UNLOADED_SPOT.getZ() >> 4;
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, UNLOADED_SPOT.getX() + 0.5, UNLOADED_SPOT.getY(), UNLOADED_SPOT.getZ() - 1.5);
        try {
            helper.assertFalse(space.getChunkSource().hasChunk(chunkX, chunkZ), "the far place's chunk was loaded before the ask");
            helper.assertTrue(player.canInteractWithBlock(UNLOADED_SPOT, AskBlockNamePayload.SLACK), "the far place is out of the player's reach");
            TestPlayers.Recorder got = TestPlayers.record(player, BlockNamePayload.TYPE);
            AskBlockNamePayload.ask(player, UNLOADED_SPOT);
            helper.assertTrue(got.count(BlockNamePayload.class) == 0, "a place not loaded was answered " + got);
            helper.assertFalse(space.getChunkSource().hasChunk(chunkX, chunkZ), "the ask loaded the place's chunk");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * Two asks in one tick get one answer, for the first; four more the next tick get none at once, and one as the window ends, for the
     * last of them. A player who logs out is let go.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBurstOfAsksIsLimitedToOneAnswerAWindow(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, BURST_SPOT, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            List<BlockPos> chests = List.of(BURST_SPOT.east(), BURST_SPOT.west(), BURST_SPOT.above(), BURST_SPOT.below(), BURST_SPOT.east().above(),
                    BURST_SPOT.west().above());
            for (int i = 0; i < chests.size(); i++) {
                space.setBlock(chests.get(i), Blocks.CHEST.defaultBlockState(), 3);
                BlockNames.rename(space.getBlockEntity(chests.get(i)), "Locker " + i, null);
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, BURST_SPOT.getX() + 0.5, BURST_SPOT.getY(), BURST_SPOT.getZ() - 1.5);
            Runnable done = () -> {
                if (player.getServer().getPlayerList().getPlayer(player.getUUID()) == player) {
                    TestPlayers.remove(player);
                }
                chests.forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
            };
            TestPlayers.Recorder got = TestPlayers.record(player, BlockNamePayload.TYPE);
            BlockNamePayload first = new BlockNamePayload(chests.get(0), Optional.of("Locker 0"));
            try {
                AskBlockNamePayload.ask(player, chests.get(0));
                AskBlockNamePayload.ask(player, chests.get(1));
                helper.assertTrue(got.all(BlockNamePayload.class).equals(List.of(first)), "two asks in one tick were answered " + got);
            } catch (RuntimeException | Error failed) {
                done.run();
                throw failed;
            }
            helper.runAfterDelay(1, () -> {
                try {
                    chests.subList(2, chests.size()).forEach(pos -> AskBlockNamePayload.ask(player, pos));
                    helper.assertTrue(got.all(BlockNamePayload.class).equals(List.of(first)), "asks inside the window were answered at once: " + got);
                } catch (RuntimeException | Error failed) {
                    done.run();
                    throw failed;
                }
                helper.runAfterDelay(AskBlockNamePayload.ANSWER_TICKS + 1, () -> {
                    try {
                        int last = chests.size() - 1;
                        helper.assertTrue(got.all(BlockNamePayload.class).equals(List.of(first, new BlockNamePayload(chests.get(last), Optional.of("Locker " + last)))),
                                "the window's end did not answer the last place alone: " + got);
                        helper.assertTrue(AskBlockNamePayload.held(player.getUUID()), "the limit forgot an open window");
                        TestPlayers.remove(player);
                        helper.assertFalse(AskBlockNamePayload.held(player.getUUID()), "the limit still holds a player who logged out");
                    } finally {
                        done.run();
                    }
                    helper.succeed();
                });
            });
        });
    }
}
