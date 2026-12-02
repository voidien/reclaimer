package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.RandomTickReadout;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug randomtick [pos]} read from a real level (rows n1201e-random-tick-debug, n1201c-debug-randomtick): farmland a few blocks from
 * a test player random ticks, and the readout names the player; the same farmland 1,000 blocks away, in a chunk as forced, does not, for want
 * of a player near (a plain forced ticket does not force random ticks), and names the nearest; stone beside the player does not random tick
 * at all; an unloaded chunk is said so.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RandomTickReadoutGameTests {
    private RandomTickReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugRandomTickSaysABlockNearAPlayerTicksAndOneFarFromEveryPlayerDoesNot(GameTestHelper helper) {
        BlockPos near = new BlockPos(699_000, 80, 0);
        BlockPos far = new BlockPos(700_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, near, 1, () -> NaniteGameTests.inLoadedArea(helper, far, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos stone = near.east();
            for (BlockPos at : List.of(near, far)) {
                level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(at, Blocks.FARMLAND.defaultBlockState(), 3);
            }
            level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, near.getX() + 3.5, near.getY() + 2, near.getZ() + 0.5);
            String name = player.getGameProfile().getName();
            helper.runAfterDelay(2, () -> {
                RandomTickReadout.Facts nearRead = RandomTickReadout.read(level, near);
                List<String> nearLines = RandomTickReadout.lines(nearRead);
                RandomTickReadout.Facts stoneRead = RandomTickReadout.read(level, stone);
                RandomTickReadout.Facts farRead = RandomTickReadout.read(level, far);
                List<String> farLines = RandomTickReadout.lines(farRead);
                RandomTickReadout.Facts goneRead = RandomTickReadout.read(level, new BlockPos(20_000_000, 80, 20_000_000));
                // Clean up first, so a failed check leaves nothing for the next run.
                TestPlayers.remove(player);
                for (BlockPos at : List.of(near, far, stone, near.below(), far.below())) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }

                helper.assertTrue(RandomTickReadout.ticks(nearRead) && nearRead.playerNear() && nearRead.blockTicks(),
                        "farmland a few blocks from a player does not read as random ticking: " + nearLines);
                helper.assertTrue(nearLines.get(1).startsWith("  random ticks now: yes, about once every "), "the near verdict line: " + nearLines);
                helper.assertTrue(nearRead.near().contains(name + " "), "the near player is not named: " + nearRead.near());
                helper.assertTrue(nearRead.forcing().isEmpty() && !nearRead.forced(), "a plain forced chunk read as forcing ticks: " + nearLines);
                helper.assertTrue(nearRead.keepers().contains("forced (level 31, at this chunk)"), "the forced ticket is not named as keeping it ticking: " + nearLines);

                helper.assertTrue(!RandomTickReadout.ticks(stoneRead) && !stoneRead.blockTicks()
                        && RandomTickReadout.whyNot(stoneRead).equals(List.of("the block does not random tick (neither its state nor its fluid)")),
                        "stone beside the player: " + RandomTickReadout.lines(stoneRead));

                helper.assertTrue(farRead.loaded() && farRead.ticking() && farRead.blockTicking(), "the far chunk is not loaded and ticking: " + farLines);
                helper.assertTrue(!RandomTickReadout.ticks(farRead) && !farRead.playerNear()
                        && RandomTickReadout.whyNot(farRead).equals(List.of("no player within 128 blocks across of the chunk's middle, and no ticket forces its ticks")),
                        "farmland 1,000 blocks from every player: " + farLines);
                helper.assertTrue(farRead.near().startsWith("none within 128 blocks across") && farRead.near().contains("(nearest: " + name + ", "),
                        "the far readout does not name the nearest player: " + farRead.near());

                helper.assertTrue(!goneRead.loaded() && RandomTickReadout.lines(goneRead).get(1).equals("  random ticks now: no: its chunk is not loaded"),
                        "a block in no loaded chunk: " + RandomTickReadout.lines(goneRead));
                helper.succeed();
            });
        }));
    }
}
