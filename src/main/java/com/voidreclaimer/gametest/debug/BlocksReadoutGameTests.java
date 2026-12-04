package com.voidreclaimer.gametest.debug;

import com.simibubi.create.AllBlocks;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.BlocksReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug blocks <from> <to>} read from a real level: a plain block, a block with state, and a kinetic block with its speed. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlocksReadoutGameTests {
    private BlocksReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugBlocksListsEveryBlockOfABoxWithItsStateAndAKineticBlocksSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(691_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos from = pos.offset(-2, -2, -2);
            BlockPos to = pos.offset(2, 2, 2);
            BlockPos.betweenClosed(from, to).forEach(cell -> level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3));
            helper.assertTrue(BlocksReadout.lines(from, to, 125, BlocksReadout.read(level, from, to)).get(0).startsWith("No block but air in "), "an emptied box is not empty");

            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(pos.east(), Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.X), 3);
            level.setBlock(pos.above(), AllBlocks.SHAFT.getDefaultState(), 3);
            // Outside the box: not listed.
            level.setBlock(pos.offset(3, 0, 0), Blocks.STONE.defaultBlockState(), 3);
            List<String> lines = BlocksReadout.lines(from, to, 125, BlocksReadout.read(level, from, to));
            String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            helper.assertTrue(lines.size() == 4 && lines.get(0).startsWith("3 blocks in "), "three blocks set in the box: " + lines);
            helper.assertTrue(lines.get(1).equals(at + " minecraft:stone"), "the plain block: " + lines.get(1));
            helper.assertTrue(lines.get(2).startsWith(pos.getX() + " " + (pos.getY() + 1) + " " + pos.getZ() + " create:shaft [") && lines.get(2).endsWith(" speed 0.0"),
                    "the shaft with its state and its speed: " + lines.get(2));
            helper.assertTrue(lines.get(3).equals((pos.getX() + 1) + " " + pos.getY() + " " + pos.getZ() + " minecraft:oak_log [axis=x]"), "the log with its axis: " + lines.get(3));

            BlockPos.betweenClosed(from, to.east()).forEach(cell -> level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3));
            helper.succeed();
        });
    }
}
