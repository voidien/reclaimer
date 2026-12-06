package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.debug.NameReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug name <pos>} ({@link NameReadout}, row n1205d-idea-debug-name-command): every place a block's name comes from, side by side. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NameReadoutGameTests {
    private static final BlockPos SPOT = new BlockPos(788_000, 80, 0);

    private NameReadoutGameTests() {}

    /**
     * A renamed chest (a Nameable, whose drop carries the name) and a renamed bell (whose name stays an unconsumed component, its drop
     * plain) each read their name and where it sits; a plain stone says it has no block entity.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theNameReadoutSaysWhereABlocksNameSits(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SPOT, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos chest = SPOT.offset(2, 0, 0);
            BlockPos bell = SPOT.offset(4, 0, 0);
            BlockPos stone = SPOT.offset(6, 0, 0);
            try {
                for (BlockPos pos : List.of(chest, bell, stone)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
                level.setBlock(bell, Blocks.BELL.defaultBlockState(), 3);
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                helper.assertTrue(BlockNames.rename(level.getBlockEntity(chest), "Ore chest", null), "the chest took its name");
                helper.assertTrue(BlockNames.rename(level.getBlockEntity(bell), "Dinner bell", null), "the bell took its name");

                List<String> chestLines = NameReadout.lines(level, chest);
                helper.assertTrue(chestLines.get(0).endsWith("named \"Ore chest\""), "the chest's name line: " + chestLines);
                helper.assertTrue(chestLines.contains("  Nameable custom name: \"Ore chest\""), "the chest's Nameable line: " + chestLines);
                helper.assertTrue(chestLines.contains("  NamedBlock: not one"), "the chest is no NamedBlock: " + chestLines);
                helper.assertTrue(chestLines.get(chestLines.size() - 1).contains("minecraft:chest \"Ore chest\""), "the chest's drop: " + chestLines);

                List<String> bellLines = NameReadout.lines(level, bell);
                helper.assertTrue(bellLines.get(0).endsWith("named \"Dinner bell\""), "the bell's name line: " + bellLines);
                helper.assertTrue(bellLines.contains("  unconsumed minecraft:custom_name: \"Dinner bell\""), "the bell's component line: " + bellLines);
                helper.assertTrue(bellLines.contains("  Nameable custom name: not one"), "the bell is no Nameable: " + bellLines);

                List<String> stoneLines = NameReadout.lines(level, stone);
                helper.assertTrue(stoneLines.size() == 1 && stoneLines.get(0).endsWith("no block entity, so no name of its own"),
                        "the stone's line: " + stoneLines);
                helper.succeed();
            } finally {
                for (BlockPos pos : List.of(chest, bell, stone)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }
}
