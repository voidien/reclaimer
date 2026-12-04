package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.SectionReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * {@code debug section [pos]} read from a real level (row n1201d-debug-section-count): a block set in a section the test emptied raises its
 * count of changes and ends its only-air, a block set again to the state it has counts nothing, and a block in a ship's plot names the ship.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SectionReadoutGameTests {
    private SectionReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugSectionCountsABlockChangeAndSaysWhenItHoldsOnlyAir(GameTestHelper helper) {
        BlockPos pos = new BlockPos(693_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SectionPos section = SectionPos.of(pos);
            for (BlockPos at : BlockPos.betweenClosed(section.origin(), section.origin().offset(15, 15, 15))) {
                if (!level.getBlockState(at).isAir()) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            SectionReadout.Read empty = read(helper, level, pos);
            helper.assertTrue(empty.onlyAir() && empty.kept() == 0 && empty.counted() == 0, "an emptied section does not read as only air: " + empty);
            helper.assertTrue(empty.where().equals("in the world"), "a block of the world reads as: " + empty.where());

            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            SectionReadout.Read stone = read(helper, level, pos);
            helper.assertTrue(stone.changes() == empty.changes() + 1, "a stone set did not count one change: " + empty.changes() + " then " + stone.changes());
            helper.assertTrue(!stone.onlyAir() && stone.kept() == 1 && stone.counted() == 1, "a section with one stone reads: " + stone);
            List<String> lines = SectionReadout.lines(level, pos);
            helper.assertTrue(lines.size() == 4 && lines.get(0).startsWith("Section " + section.x() + " " + section.y() + " " + section.z() + " (blocks ")
                    && lines.get(0).endsWith(", in the world"), "the head line: " + lines);
            helper.assertTrue(lines.get(1).startsWith("  changes: " + stone.changes() + " ") && lines.get(2).equals("  only air: no, 1 block not air"),
                    "the count lines: " + lines);

            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            SectionReadout.Read again = read(helper, level, pos);
            helper.assertTrue(again.changes() == stone.changes(), "a stone set again to stone counted a change: " + stone.changes() + " then " + again.changes());
            helper.assertTrue(again.object() == stone.object(), "the section was another object between two reads");

            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            SectionReadout.Read cleared = read(helper, level, pos);
            helper.assertTrue(cleared.changes() == stone.changes() + 1 && cleared.onlyAir(), "the stone taken away: " + cleared);

            List<String> far = SectionReadout.lines(level, new BlockPos(20_000_000, 80, 20_000_000));
            helper.assertTrue(far.size() == 1 && far.get(0).endsWith(": its chunk is not loaded, nothing to read"), "a section in no loaded chunk: " + far);
            List<String> high = SectionReadout.lines(level, new BlockPos(693_000, level.getMaxBuildHeight() + 20, 0));
            helper.assertTrue(high.size() == 1 && high.get(0).contains(": outside the level's height (sections "), "a section over the level's height: " + high);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugSectionNamesTheShipWhosePlotHoldsTheBlockAndCountsItsChanges(GameTestHelper helper) {
        BlockPos pos = new BlockPos(694_000, 230, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                BlockPos onDeck = BlockPos.containing(deck.top().add(0.0, 0.5, 0.0));
                SectionReadout.Read before = read(helper, space, onDeck);
                String name = "in the plot of ship \"Held deck " + pos.getX() + "\" (" + deck.ship().getUniqueId().toString().substring(0, 8) + ")";
                helper.assertTrue(before.where().equals(name), "a block of the deck's plot reads as: " + before.where() + ", not " + name);
                helper.assertTrue(!SectionReadout.lines(space, onDeck).get(0).endsWith(", in the world"), "the plot's section read as the world's");

                space.setBlock(onDeck, Blocks.STONE.defaultBlockState(), 3);
                SectionReadout.Read after = read(helper, space, onDeck);
                helper.assertTrue(after.changes() == before.changes() + 1, "a stone set on the deck did not count one change: " + before.changes() + " then " + after.changes());
                helper.assertTrue(after.counted() == before.counted() + 1 && after.kept() == after.counted(), "the stone on the deck: " + before + " then " + after);
                deck.remove(space);
                helper.succeed();
            });
        });
    }

    private static SectionReadout.Read read(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        SectionReadout.Read read = SectionReadout.read(level, pos);
        helper.assertTrue(read != null, "no section read at " + pos.toShortString());
        return read;
    }
}
