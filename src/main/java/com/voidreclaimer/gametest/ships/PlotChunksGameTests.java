package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.PlotChunksReadout;
import com.voidreclaimer.gametest.HeldDecks;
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
import org.joml.Quaterniond;

/** {@code debug plot chunks} on a real vessel: an L-shaped deck's empty corner chunk shows as having no Sable holder. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlotChunksGameTests {
    private PlotChunksGameTests() {}

    /** The L-shaped deck of {@code BayWorkGameTests.anLShapedVesselWithAnEmptyCornerChunkIsLetGoOnceRepaired}, read by the readout. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anLShapedDecksEmptyCornerChunkReadsAsHavingNoHolder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_536_008, 120, 8);
        BlockPos min = pos.offset(-3, -2, -3);
        BlockPos max = pos.offset(23, 4, 23);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            RepairBayGameTests.clear(space, min, max);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                for (int i = 1; i <= 20; i++) {
                    space.setBlock(BayWorkGameTests.plot(deck, i, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    space.setBlock(BayWorkGameTests.plot(deck, 0, i), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                helper.runAfterDelay(1, () -> {
                    List<String> lines = PlotChunksReadout.lines(space, deck.ship());
                    deck.remove(space);
                    RepairBayGameTests.clear(space, min, max);
                    String all = String.join(" | ", lines);
                    helper.assertTrue(lines.size() >= 3 && lines.get(0).contains("with none") && !lines.get(0).contains(", 0 with none"),
                            "the readout counts no chunk of the box without a holder: " + all);
                    helper.assertTrue(lines.stream().skip(2).anyMatch(row -> row.contains(".")), "the map shows no chunk without a holder: " + all);
                    helper.assertTrue(lines.stream().skip(2).anyMatch(row -> row.contains("#")), "the map shows no held, loaded chunk: " + all);
                    helper.succeed();
                });
            });
        });
    }
}
