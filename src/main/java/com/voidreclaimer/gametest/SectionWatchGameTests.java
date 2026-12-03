package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.SectionWatch;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug section watch} on a real level (row n1201g-section-watch): a watch armed on one section sees the two blocks set in it that
 * changed, and neither a block set in the section above it (same chunk) nor a block set again to the state it had.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SectionWatchGameTests {
    private SectionWatchGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSectionWatchSeesTheSetsInItsSectionAndNoOther(GameTestHelper helper) {
        BlockPos pos = new BlockPos(719_008, 80, 8);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos origin = SectionPos.of(pos).origin();
            BlockPos first = origin.offset(3, 2, 3);
            BlockPos second = origin.offset(5, 2, 5);
            BlockPos above = origin.offset(3, 18, 3);
            for (BlockPos at : List.of(first, second, above)) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            helper.assertTrue(SectionWatch.arm(level, pos, 100, null) == null, "the watch was not armed on a loaded section");
            try {
                level.setBlock(first, Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(second, Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.setBlock(above, Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(first, Blocks.STONE.defaultBlockState(), 3);
                List<SectionWatch.Seen> ring = SectionWatch.ring();
                helper.assertTrue(ring.size() == 2, "the ring holds " + ring.size() + " sets, not 2: " + ring);
                helper.assertTrue(ring.get(0).pos().equals(first) && ring.get(0).old().isAir() && ring.get(0).now().is(Blocks.STONE),
                        "the first set seen: " + ring.get(0));
                helper.assertTrue(ring.get(1).pos().equals(second) && ring.get(1).now().is(Blocks.COBBLESTONE), "the second set seen: " + ring.get(1));
                List<String> lines = SectionWatch.stop();
                helper.assertTrue(lines.size() >= 2 && lines.get(1).startsWith("  2 sets that changed a block, at 2 distinct positions"),
                        "the summary: " + lines);
                helper.assertTrue(SectionWatch.watched == null && SectionWatch.ring().isEmpty(), "a stopped watch is still armed");
            } finally {
                SectionWatch.stop();
                for (BlockPos at : List.of(first, second, above)) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            String far = SectionWatch.arm(level, new BlockPos(20_000_000, 80, 20_000_000), 100, null);
            helper.assertTrue(far != null && far.endsWith(": its chunk is not loaded, nothing to watch") && SectionWatch.watched == null,
                    "a watch on an unloaded section: " + far);
            helper.succeed();
        });
    }
}
