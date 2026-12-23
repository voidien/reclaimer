package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.SpotForReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug spotfor <size> <pos>} ({@link SpotForReadout}, row n1217q-idea-spotfor): the spot a recall picks for each body size. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpotForReadoutGameTests {
    private static final BlockPos SPOT = new BlockPos(467_000, 80, 6_000);

    private SpotForReadoutGameTests() {}

    /**
     * Under a ceiling two blocks up, a drone gets the spot above and a Mech (a bare id) the one north, both fitting; with the ceiling a
     * block higher and walls on every side, the Mech gets the spot above and the line of a bigger size (the test pack's barge, 3.6 tall)
     * says no spot fits it and names the two-block spot above it falls back to.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSpotReadoutNamesEachSizesSpot(GameTestHelper helper) {
        BlockPos pos = SPOT;
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Runnable clear = () -> BlockPos.betweenClosed(pos.offset(-2, -4, -2), pos.offset(2, 4, 2))
                    .forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            clear.run();
            try {
                CommandSourceStack stack = space.getServer().createCommandSourceStack().withLevel(space).withPermission(Commands.LEVEL_GAMEMASTERS);
                String at = " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
                space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                space.setBlock(pos.above(2), Blocks.STONE.defaultBlockState(), 3);
                List<String> drone = TestCommands.run(stack, "void_reclaimer debug spotfor void_reclaimer:drone" + at);
                helper.assertTrue(drone.size() == 2 && drone.get(0).startsWith("Spots beside minecraft:stone at " + pos.toShortString()),
                        "a header and one line for the drone: " + drone);
                helper.assertTrue(drone.get(1).endsWith(": " + pos.above().toShortString() + ", above, 1.0 blocks off"), "the drone's spot: " + drone);
                List<String> mech = TestCommands.run(stack, "void_reclaimer debug spotfor mech" + at);
                helper.assertTrue(mech.size() == 2 && mech.get(1).startsWith("  void_reclaimer:mech (scale 1.00, 0.60 x 1.80)")
                        && mech.get(1).endsWith(": " + pos.north().toShortString() + ", north, 1.0 blocks off"), "the Mech's spot: " + mech);
                space.setBlock(pos.above(2), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos.above(3), Blocks.STONE.defaultBlockState(), 3);
                for (BlockPos wall : new BlockPos[] {pos.north(), pos.south(), pos.east(), pos.west(), pos.below(3), pos.below(2)}) {
                    space.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                }
                List<String> under = TestCommands.run(stack, "void_reclaimer debug spotfor mech" + at);
                helper.assertTrue(under.size() == 2 && under.get(1).endsWith("): " + pos.above().toShortString() + ", above, 1.0 blocks off"),
                        "the Mech's spot under a ceiling three blocks up: " + under);
                List<String> walled = TestCommands.run(stack, "void_reclaimer debug spotfor void_reclaimer_test:barge" + at);
                helper.assertTrue(walled.size() == 2 && walled.get(1).endsWith(": none fits it; the two-block spot " + pos.above().toShortString()
                        + ", above, 1.0 blocks off"), "the walled-in barge's line: " + walled);
                helper.succeed();
            } finally {
                clear.run();
            }
        });
    }
}
