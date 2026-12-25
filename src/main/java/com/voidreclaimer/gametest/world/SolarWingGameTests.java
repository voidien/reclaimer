package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.SolarPanelRules;
import com.voidreclaimer.machine.SolarWingBlock;
import com.voidreclaimer.machine.SolarWingBlockEntity;
import com.voidreclaimer.machine.SolarWingRules;
import com.voidreclaimer.machine.Sunlight;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Folded Solar Wing: it needs its room, makes eight panels' power once it is out and none before, and folds when a sheet goes. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SolarWingGameTests {
    private static final BlockPos AREA = new BlockPos(1_884_000, 80, 0);
    private static final int MIDDLE = SolarWingRules.LENGTH / 2;

    private SolarWingGameTests() {}

    private static void clear(ServerLevel level) {
        BlockPos.betweenClosed(AREA.offset(-1, -1, -1), AREA.offset(SolarWingRules.LENGTH + 1, 1, 2)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
    }

    private static SolarWingBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.SOLAR_WING.get().defaultBlockState().setValue(SolarWingBlock.FACING, Direction.EAST), 3);
        return (SolarWingBlockEntity) level.getBlockEntity(pos);
    }

    private static long sheets(ServerLevel level, BlockPos root) {
        return java.util.stream.IntStream.rangeClosed(1, SolarWingRules.LENGTH).filter(out -> level.getBlockState(root.east(out)).is(ModBlocks.SOLAR_WING_SHEET.get())).count();
    }

    private static String key(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof TranslatableContents text ? text.getKey() : said.getString();
    }

    /** A stone in its way keeps it folded and is named; clear, it unfolds with the wing beside it, makes nothing on its way and eight panels' power after; a sheet broken folds it alone. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWingMakesEightPanelsPowerOnceItIsOut(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, AREA.east(4), 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level);
            SolarWingBlockEntity wing = place(level, AREA);
            SolarWingBlockEntity beside = place(level, AREA.south());
            BlockPos stone = AREA.east(3);
            level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            helper.assertTrue(wing.blocked() != null && wing.blocked().out() == 3, "a stone 3 blocks out blocks it at " + wing.blocked());
            helper.assertTrue(key(wing.move(true)).endsWith("blocked") && !wing.isOpen() && sheets(level, AREA) == 0, "it unfolded into a stone");
            helper.assertTrue(beside.isOpen(), "the wing beside it, with room, did not unfold");
            beside.move(false);
            helper.assertTrue(sheets(level, AREA.south()) == 0, "a folded wing left " + sheets(level, AREA.south()) + " sheets");
            level.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(key(wing.move(true)).endsWith("opens") && sheets(level, AREA) == SolarWingRules.LENGTH && sheets(level, AREA.south()) == SolarWingRules.LENGTH,
                    "with room it has " + sheets(level, AREA) + " sheets and the one beside it " + sheets(level, AREA.south()));
            wing.refresh();
            helper.assertTrue(wing.generation() == 0 && wing.storedEnergy() == 0, "it makes " + wing.generation() + " FE before it is out");
            helper.runAfterDelay(SolarWingRules.TICKS + 25, () -> {
                int want = 0;
                for (int out = 1; out <= SolarWingRules.LENGTH; out++) {
                    want += SolarPanelRules.gain(Sunlight.at(level, AREA.east(out)), Config.SOLAR_PANEL_FE_PER_TICK.get());
                }
                helper.assertTrue(want > 0 && wing.generation() == want, "out, it makes " + wing.generation() + " FE a tick, eight panels there " + want);
                helper.assertTrue(wing.storedEnergy() > 0 && wing.energyCapacity() == 8 * Config.SOLAR_PANEL_BUFFER.get(), "it holds " + wing.storedEnergy() + " of " + wing.energyCapacity());
                level.setBlock(AREA.east(MIDDLE), Blocks.AIR.defaultBlockState(), 3);
                helper.runAfterDelay(25, () -> {
                    helper.assertTrue(!wing.isOpen() && sheets(level, AREA) == 0 && wing.generation() == 0, "a wing with a sheet gone stays out, with " + sheets(level, AREA));
                    helper.assertTrue(beside.isOpen(), "it folded the wing beside it too");
                    level.setBlock(AREA.south(), Blocks.AIR.defaultBlockState(), 3);
                    helper.runAfterDelay(SolarWingRules.LENGTH * 2 + 5, () -> {
                        helper.assertTrue(sheets(level, AREA.south()) == 0, "sheets with no root stay: " + sheets(level, AREA.south()));
                        clear(level);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A signal at one wing unfolds the row, and its going folds it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void redstoneMovesARowOfWings(GameTestHelper helper) {
        BlockPos at = AREA.above(20);
        TestAreas.inLoadedArea(helper, at.east(4), 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SolarWingBlockEntity wing = place(level, at);
            SolarWingBlockEntity beside = place(level, at.south());
            level.setBlock(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.assertTrue(wing.isOpen() && beside.isOpen(), "a signal at one opened " + wing.isOpen() + " and " + beside.isOpen());
            level.setBlock(at.west(), Blocks.AIR.defaultBlockState(), 3);
            boolean folded = !wing.isOpen() && !beside.isOpen();
            for (int out = 0; out <= SolarWingRules.LENGTH; out++) {
                level.setBlock(at.east(out), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(at.south().east(out), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            helper.assertTrue(folded, "the wings stay out with the signal gone");
            helper.succeed();
        });
    }
}
