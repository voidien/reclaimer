package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug shipwrites}: what waits to be written, and then that it was, for what and how long it took. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipWritesReadoutGameTests {
    private static final String NAME = "vr_test_1840000";

    private ShipWritesReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 1200, batch = "ship_writes_readout")
    public static void aNewShipIsListedAsWaitingAndThenAsWritten(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_840_000, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            // GameTest runs write no chunk they are not told to, and a write is whole only with the chunks the ship was made from.
            ChunkPos.rangeClosed(new ChunkPos(pos), 2).forEach(chunk -> GameTestFilter.keepSaving(chunk.toLong()));
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, pos, List.of(pos), new BoundingBox3i(pos, pos));
            ship.setName(NAME);
            List<String> before = lines(helper);
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(row(lines(helper)) != null, "never written: " + lines(helper))).thenExecute(() -> {
                String written = row(lines(helper));
                List<String> after = lines(helper);
                SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.assertTrue(before.stream().anyMatch(line -> line.startsWith("Waiting in void_reclaimer:deep_space: made ") && line.contains(NAME)), "made, it does not wait: " + before);
                helper.assertTrue(written.matches("\\d+\\.\\d s ago, \\d+\\.\\d ms: .*"), "it was written: " + written);
                helper.assertTrue(after.get(0).startsWith("Last ship write ") && after.stream().noneMatch(line -> line.startsWith("Waiting") && line.contains(NAME)), "written, it still waits: " + after);
            }).thenSucceed();
        });
    }

    private static List<String> lines(GameTestHelper helper) {
        return TestCommands.run(helper.getLevel().getServer(), "void_reclaimer debug shipwrites");
    }

    /**
     * The whole write the ship is on the disk with, or null: the first with nothing left out since the one that names it. A write takes what every
     * test before this one left waiting too, and a chunk of theirs that can't be written yet makes it "NOT all written": the ship is on the disk
     * by then, so the next write, five seconds on, is whole and names it no more (a red run of 2026-12-24).
     */
    private static String row(List<String> lines) {
        List<String> writes = lines.stream().filter(line -> line.contains(" s ago, ") && line.contains(" ms")).toList();
        boolean named = false;
        for (int i = writes.size() - 1; i >= 0; i--) {
            named |= writes.get(i).contains("made ") && writes.get(i).contains(NAME);
            if (named && !writes.get(i).contains("NOT all written")) {
                return writes.get(i);
            }
        }
        return null;
    }
}
