package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ReadoutReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug readout <pos>} ({@link ReadoutReadout}, row n1205d-idea-debug-readout-command): a block's readout kind and both its line sets. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReadoutReadoutGameTests {
    private static final BlockPos SPOT = new BlockPos(789_000, 80, 0);

    private ReadoutReadoutGameTests() {}

    /**
     * A Gravity Generator reads as its mapped, titled kind: its Display Link lines start with its title and its Control row lines leave
     * the title out. A stone has no entry and reads nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theReadoutReadoutNamesTheKindAndBothLineSets(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SPOT, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos generator = SPOT.offset(2, 0, 0);
            BlockPos stone = SPOT.offset(4, 0, 0);
            try {
                level.setBlock(generator, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(generator, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);

                List<String> lines = ReadoutReadout.lines(level, generator);
                helper.assertTrue(lines.get(0).endsWith("read by void_reclaimer:gravity_generator, titled (a Control row leaves out its first line)"),
                        "the kind line: " + lines);
                int display = lines.indexOf("  Display Link lines: 6");
                int row = lines.indexOf("  Control row lines: 5");
                helper.assertTrue(display == 1 && row == 8, "six Display Link lines, then five row lines: " + lines);
                helper.assertTrue(lines.get(2).equals("    GRAVITY GENERATOR"), "the Display Link's first line is the title: " + lines);
                helper.assertTrue(!lines.subList(row, lines.size()).contains("    GRAVITY GENERATOR"), "the row lines leave the title out: " + lines);

                List<String> stoneLines = ReadoutReadout.lines(level, stone);
                helper.assertTrue(stoneLines.get(0).endsWith("no readout entry (reads as device when it stores energy or fluid)")
                        && stoneLines.contains("  Display Link lines: none") && stoneLines.contains("  Control row lines: none"),
                        "the stone's lines: " + stoneLines);
                helper.succeed();
            } finally {
                level.setBlock(generator, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }
}
