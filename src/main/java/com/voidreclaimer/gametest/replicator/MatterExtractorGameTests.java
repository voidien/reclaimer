package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.ExtractorAssembly;
import com.voidreclaimer.blackhole.ExtractorCasing;
import com.voidreclaimer.blackhole.MatterExtractorBlock;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Matter Extractor's casing (black holes Phase 6 PR 5): it forms only on a whole 3 x 3 x 3 cube in front of it, and a broken one sets it down. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MatterExtractorGameTests {
    private MatterExtractorGameTests() {}

    private static MatterExtractorBlockEntity place(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlock(pos, ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState().setValue(MatterExtractorBlock.FACING, facing), 3);
        if (!(level.getBlockEntity(pos) instanceof MatterExtractorBlockEntity extractor)) {
            throw new IllegalStateException("no Matter Extractor at " + pos);
        }
        return extractor;
    }

    private static void build(ServerLevel level, List<BlockPos> cells) {
        cells.forEach(cell -> level.setBlock(cell, ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3));
    }

    /**
     * A cube of frame blocks behind the extractor, or one in front with a cell missing, does not form; the whole cube in front of it, the
     * extractor in the middle of its near face, does; setting it down leaves it unformed.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMatterExtractorFormsOnAWholeCasingInFrontOfIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(463_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorBlockEntity extractor = place(level, pos, Direction.NORTH);
            build(level, ExtractorCasing.casing(pos, Direction.SOUTH));
            helper.assertTrue(ExtractorAssembly.form(extractor) == ExtractorAssembly.Result.CASING_INCOMPLETE && !extractor.formed(),
                    "a casing behind the extractor formed it");
            ExtractorCasing.casing(pos, Direction.SOUTH).forEach(cell -> level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3));
            List<BlockPos> casing = ExtractorCasing.casing(pos, Direction.NORTH);
            helper.assertTrue(casing.size() == 26 && !casing.contains(pos), "the casing is " + casing.size() + " cells");
            build(level, casing.subList(1, casing.size()));
            helper.assertTrue(ExtractorAssembly.form(extractor) == ExtractorAssembly.Result.CASING_INCOMPLETE && !extractor.formed(),
                    "a casing with a cell missing formed it");
            build(level, casing);
            helper.assertTrue(ExtractorAssembly.form(extractor) == ExtractorAssembly.Result.FORMED && extractor.formed(),
                    "a whole casing in front of it did not form it");
            helper.assertTrue(ExtractorAssembly.setDown(extractor) == ExtractorAssembly.Result.SET_DOWN && !extractor.formed(),
                    "setting it down left it formed");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A formed extractor whose casing loses a block is set down within a second; its cube's middle counts as casing too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenCasingSetsTheMatterExtractorDown(GameTestHelper helper) {
        BlockPos pos = new BlockPos(463_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorBlockEntity extractor = place(level, pos, Direction.EAST);
            build(level, ExtractorCasing.casing(pos, Direction.EAST));
            helper.assertTrue(ExtractorAssembly.form(extractor) == ExtractorAssembly.Result.FORMED, "a whole casing did not form it");
            level.setBlock(ExtractorCasing.centre(pos, Direction.EAST), Blocks.AIR.defaultBlockState(), 3);
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(!extractor.formed(), "an extractor with its cube's middle gone is still formed after 25 ticks");
                level.removeBlock(pos, false);
                helper.succeed();
            });
        });
    }
}
